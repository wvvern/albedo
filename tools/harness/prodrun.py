"""Production legacy Forge client setup for OptiFine compatibility runs."""

import json
import os
import re
import shutil
import zipfile
from dataclasses import dataclass
from pathlib import Path

from tools import gradle, project
from tools.harness import protocol, rundir
from tools.harness.launch import Launch
from tools.report import ToolError

MINECRAFT = "1.8.9"
WORK = project.LEGACY / "build" / "optifine"
GAME_OPTIONS = rundir.QUIET_OPTIONS | {"guiScale": "0", "fancyGraphics": "true", "ao": "2"}
QUAKE_OPTIFINE_OPTIONS = {
    "ofFastRender": "true",
    "ofCustomColors": "true",
    "ofConnectedTextures": "2",
    "ofNaturalTextures": "true",
    "ofClearWater": "true",
    "ofBetterGrass": "2",
    "ofDynamicLights": "3",
}
DUMP_CLASSES = (
    "-Dlegacy.debugClassLoading=true",
    "-Dlegacy.debugClassLoadingSave=true",
    "-Dmixin.debug.verbose=true",
)
JAVA_FOLDERS = (
    Path.home() / ".jdks",
    Path.home() / ".gradle" / "jdks",
    Path("/usr/lib/jvm"),
    Path.home() / ".local" / "share" / "mise" / "installs" / "java",
)
JAVA_8_FOLDER = (
    "jdk8",
    "jdk-8",
    "jre8",
    "jre-8",
    "jdk1.8",
    "jdk-1.8",
    "jre1.8",
    "jre-1.8",
    "java-8-",
    "temurin-8.",
    "temurin-8-",
    "zulu-8.",
    "corretto-8.",
)
JAVA_8_VERSION = re.compile(r"(?<![\d.])1\.8(?!\d)")
# Gradle resolves these libraries under alternate Maven coordinates from Forge's version.json.
LIBRARY_ALIASES = {
    ("org.ow2.asm", "asm-all"): ("org.ow2.asm", "asm-debug-all"),
}


@dataclass(frozen=True)
class Installation:
    minecraft: Path
    gradle_caches: Path
    mc: str = MINECRAFT

    @classmethod
    def of_this_user(cls, mc: str = MINECRAFT) -> "Installation":
        return cls(Path.home() / ".minecraft", gradle.CACHES, mc)

    def _find_library(self, group: str, artifact: str, version: str) -> Path | None:
        file = f"{artifact}-{version}.jar"
        installed = self.minecraft / "libraries" / Path(*group.split(".")) / artifact / version / file
        if installed.is_file():
            return installed
        return next((self.gradle_caches / "modules-2" / "files-2.1" / group / artifact / version).rglob(file), None)

    def library(self, coordinate: str) -> Path:
        group, artifact, version = coordinate.split(":")[:3]
        found = self._find_library(group, artifact, version)
        if found is not None:
            return found
        alias = LIBRARY_ALIASES.get((group, artifact))
        if alias is None and group == "org.scala-lang" and artifact.endswith("_2.11"):
            alias = ("org.scala-lang.modules", artifact)
        if alias is not None:
            found = self._find_library(alias[0], alias[1], version)
            if found is not None:
                return found
        raise ToolError(f"library not found: {coordinate}")

    def forge_jar(self) -> Path:
        installed = (self.minecraft / "libraries" / "net" / "minecraftforge" / "forge").rglob(f"forge-{self.mc}-*.jar")
        newest = max(installed, key=lambda jar: jar.name, default=None)
        if newest is not None:
            return newest
        cached = (self.gradle_caches / "modules-2" / "files-2.1" / "net.minecraftforge" / "forge").rglob(f"forge-{self.mc}-*-universal.jar")
        newest = max(cached, key=lambda jar: jar.name, default=None)
        if newest is None:
            raise ToolError(f"Forge {self.mc} is not installed in {self.minecraft} or {self.gradle_caches}")
        return newest

    def vanilla_json(self) -> Path:
        installed = self.minecraft / "versions" / self.mc / f"{self.mc}.json"
        if installed.is_file():
            return installed
        cached = self.gradle_caches / "essential-loom" / self.mc / "minecraft-info.json"
        if cached.is_file():
            return cached
        raise ToolError(f"Minecraft {self.mc} metadata not found in {self.minecraft} or {self.gradle_caches}")

    def vanilla_jar(self) -> Path:
        installed = self.minecraft / "versions" / self.mc / f"{self.mc}.jar"
        if installed.is_file():
            return installed
        cached = self.gradle_caches / "essential-loom" / self.mc / "minecraft-client.jar"
        if cached.is_file():
            return cached
        return installed

    def class_path(self, forge_jar: Path) -> str:
        with zipfile.ZipFile(forge_jar) as archive:
            forge = json.loads(archive.read("version.json"))
        vanilla = json.loads(self.vanilla_json().read_text(encoding="utf-8"))
        jars: dict[str, Path] = {}
        for library in forge["libraries"] + vanilla["libraries"]:
            if library.get("clientreq") is False:
                continue
            name = library["name"]
            key = ":".join(name.split(":")[:2])
            allowed = "rules" not in library or any(rule["action"] == "allow" and "os" not in rule for rule in library["rules"])
            if key not in jars and allowed and "natives" not in library and not name.startswith("net.minecraftforge:forge:"):
                jars[key] = self.library(name)
        return os.pathsep.join(str(jar) for jar in [*jars.values(), forge_jar, self.vanilla_jar()])

    def assets(self) -> tuple[Path, str]:
        vanilla = json.loads(self.vanilla_json().read_text(encoding="utf-8"))
        asset_id = vanilla.get("assetIndex", {}).get("id") or ".".join(self.mc.split(".")[:2])
        loom = self.gradle_caches / "essential-loom" / "assets"
        if (loom / "indexes" / f"{self.mc}-{asset_id}.json").is_file():
            return loom, f"{self.mc}-{asset_id}"
        return self.minecraft / "assets", asset_id

    def natives(self) -> Path:
        return self.gradle_caches / "essential-loom" / self.mc / "natives"


def java_8_folder(name: str) -> bool:
    return JAVA_8_VERSION.search(name) is not None or name.lower().startswith(JAVA_8_FOLDER)


def find_java_8() -> Path:
    for root in JAVA_FOLDERS:
        for folder in sorted(root.glob("*")):
            java = folder / "bin" / "java"
            if java.is_file() and java_8_folder(folder.name):
                return java
    raise ToolError("no Java 8 found; use --java <path to java>")


def variant_options(variant: str) -> tuple[dict[str, str], dict[str, str]]:
    if not variant.startswith("quake"):
        return GAME_OPTIONS, {}
    game = GAME_OPTIONS | {"fancyGraphics": "true" if variant == "quake-fancy" else "false", "ao": "2" if variant == "quake-ao" else "0"}
    return game, QUAKE_OPTIFINE_OPTIONS


def prepare_game_dir(
    game: Path,
    release: Path,
    variant: str,
    mods: Path | None,
    option_lines: tuple[str, ...],
    mc: str = MINECRAFT,
    shader_pack: Path | None = None,
) -> None:
    mod_dir = game / "mods"
    mod_dir.mkdir(parents=True, exist_ok=True)
    for jar in mod_dir.glob("*.jar"):
        jar.unlink()
    shutil.copy2(release, mod_dir)
    if variant != "none":
        optifine = min(WORK.glob(f"*OptiFine*{mc}*.jar"), default=None)
        if optifine is None:
            raise ToolError(f"put an OptiFine {mc} jar in {WORK}")
        shutil.copy2(optifine, mod_dir)
    for jar in mods.glob("*.jar") if mods else []:
        shutil.copy2(jar, mod_dir)
    game_options, optifine_options = variant_options(variant)
    if shader_pack and optifine_options:
        # OptiFine disables Fast Render whenever shaders are enabled.
        optifine_options = optifine_options | {"ofFastRender": "false"}
    options_file = game / "options.txt"
    rundir.write_options(options_file, rundir.read_options(options_file) | game_options | rundir.parse_option_lines(list(option_lines)))
    (game / "optionsof.txt").unlink(missing_ok=True)
    if optifine_options:
        rundir.write_options(game / "optionsof.txt", optifine_options)
    rundir.write_optifine_shaders(game, shader_pack)
    rundir.reset_mod_state(game)


def production_client(java: Path, installation: Installation, forge_jar: Path, game: Path, harness: Path, dump_classes: bool) -> Launch:
    assets, asset_index = installation.assets()
    width, height = protocol.WINDOW_SIZE
    command = (
        str(java),
        "-Xmx2G",
        f"-Djava.library.path={installation.natives()}",
        f"{protocol.JVM_PROPERTY}{harness}",
        *(DUMP_CLASSES if dump_classes else ()),
        "net.minecraft.launchwrapper.Launch",
        "--username",
        "Dev",
        "--version",
        installation.mc,
        "--gameDir",
        str(game),
        "--assetsDir",
        str(assets),
        "--assetIndex",
        asset_index,
        "--uuid",
        "0",
        "--accessToken",
        "0",
        "--userProperties",
        "{}",
        "--userType",
        "legacy",
        "--tweakClass",
        "net.minecraftforge.fml.common.launcher.FMLTweaker",
        "--width",
        str(width),
        "--height",
        str(height),
    )
    # Pass classpath via CLASSPATH because Java 8 does not support @argfiles.
    environment = (("CLASSPATH", installation.class_path(forge_jar)),)
    return Launch(command, game, harness / "game.log", environment)
