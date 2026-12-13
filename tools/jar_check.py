"""Static release jar validation: the source of each entry, references, mixin lists, licenses, class versions, and loader metadata."""

import argparse
import json
import re
import tomllib
import zipfile
from collections.abc import Callable, Iterable, Iterator
from dataclasses import dataclass
from fnmatch import fnmatchcase
from functools import cache, cached_property
from pathlib import Path, PurePosixPath
from typing import IO, Any

from tools import project
from tools.project import Target
from tools.report import Problem, ToolError

# Mixin 0.8 caps compatibilityLevel at JAVA_21 (matches mixinCompatibilityLevel in modern/gradle/node.gradle).
NEWEST_MIXIN_LEVEL = 21
CLASS_VERSION_OFFSET = 44
HARNESS_SOURCES = project.ROOT / "harness-sources.txt"
LICENSES = ("LICENSE",)
LEGACY_LICENSES = (*LICENSES, "META-INF/licenses/Mixin-LICENSE.txt", "META-INF/licenses/ASM-LICENSE.txt")
# The entries that the build makes, or takes from the shaded Mixin runtime of a legacy jar. Each other entry has a release source.
MADE = re.compile(r"META-INF/MANIFEST\.MF|LICENSE|META-INF/mods\.toml")
LEGACY_MADE = re.compile(
    r"META-INF/MANIFEST\.MF|LICENSE|META-INF/licenses/Mixin-LICENSE\.txt|mixins\.albedo\.refmap\.json"
    r"|META-INF/services/org\.spongepowered\.asm\.service\.\w+|org/spongepowered/(asm|tools/agent)/.+"
)
CLASS_SUFFIX = re.compile(r"(\$.*)?\.class$")
NAME_IN_MOD = re.compile(rb"dev([/.])albedo\1[\w$/.]+")


class Jar:
    def __init__(self, file: Path | IO[bytes]):
        self.zip = zipfile.ZipFile(file)
        self.names = frozenset(self.zip.namelist())

    def __enter__(self) -> "Jar":
        return self

    def __exit__(self, *_: object) -> None:
        self.zip.close()

    @cached_property
    def files(self) -> list[str]:
        return sorted(name for name in self.names if not name.endswith("/"))

    def text(self, name: str) -> str:
        return self.zip.read(name).decode("utf-8")

    def json(self, name: str) -> Any:
        return json.loads(self.text(name))

    def children(self, folder: str) -> set[str]:
        return {name[len(folder) :].split("/")[0] for name in self.names if name.startswith(folder) and name != folder}

    @cached_property
    def manifest(self) -> dict[str, str]:
        # Unfold RFC-style continuation lines starting with a single space.
        lines = self.text("META-INF/MANIFEST.MF").replace("\r\n", "\n").replace("\n ", "").splitlines()
        return {key: value.strip() for key, _, value in (line.partition(":") for line in lines) if value}


@dataclass(frozen=True)
class Subject:
    jar: Jar
    target: Target
    node_properties: dict[str, str]
    build: dict[str, str]
    sources: frozenset[str]

    @property
    def mixin_level(self) -> str:
        return f"JAVA_{min(self.target.java, NEWEST_MIXIN_LEVEL)}"


def mixin_config(subject: Subject, config: str, package: str) -> Iterator[str]:
    jar = subject.jar
    if config not in jar.names:
        yield f"the jar has no {config}"
        return
    content = jar.json(config)
    classes = {name.removesuffix(".class") for name in jar.children(package) if "$" not in name}
    if sorted(content.get("client", [])) != sorted(classes):
        yield f"the client list of {config} is not the list of the mixin classes in the jar"
    if content.get("compatibilityLevel") != subject.mixin_level:
        yield f"the compatibilityLevel of {config} is not {subject.mixin_level}"


def common_mixins(subject: Subject) -> Iterator[str]:
    yield from mixin_config(subject, "albedo.mixins.json", "dev/albedo/modern/mixin/")


def forge_mixins(subject: Subject) -> Iterator[str]:
    # Only Forge <1.19 has a separate Forge light-pipeline mixin config (modern/forge/build.gradle).
    config = "albedo.forge.mixins.json"
    if subject.target.loader == "forge" and not subject.target.at_least("1.19"):
        yield from mixin_config(subject, config, "dev/albedo/forge/mixin/")
        if config in subject.jar.names and config not in subject.jar.manifest.get("MixinConfigs", ""):
            yield f"the manifest does not name {config}"
    elif config in subject.jar.names:
        yield f"the jar has {config}, which only a Forge jar below 1.19 needs"


@cache
def release_sources(target: Target) -> frozenset[str]:
    """The files that the release build of a target compiles or packs, each with its path below src/<set>/<java or resources>."""
    adapters = (project.LEGACY, target.project_dir) if target.legacy else (project.MODERN / "common", project.MODERN / target.loader)
    core = project.ROOT / "core/src"
    source_sets = (core / "main", core / "release", *(adapter / "src/main" for adapter in adapters))
    files = {"/".join(file.relative_to(folder).parts[1:]) for folder in source_sets for file in folder.rglob("*") if file.is_file()}
    harness = [line for line in HARNESS_SOURCES.read_text(encoding="utf-8").splitlines() if line and not line.startswith("#")]
    return frozenset(file for file in files if not any(fnmatchcase(file, pattern) for pattern in harness))


def entries_without_source(subject: Subject) -> Iterator[str]:
    """Find whatever the release sources do not explain: harness and test files, old build output, nested jars, services."""
    made = LEGACY_MADE if subject.target.legacy else MADE
    found = [name for name in subject.jar.files if CLASS_SUFFIX.sub(".java", name) not in subject.sources and not made.fullmatch(name)]
    if found:
        yield f"the jar has {len(found)} entries with no release source, such as {found[0]}"


def names_of_missing_code(subject: Subject) -> Iterator[str]:
    """Find a name of a class or package of the mod that is not in the jar, or any name of the harness, also inside a string."""
    classes = {name.removesuffix(".class") for name in subject.jar.files if name.endswith(".class")}
    packages = {parent.as_posix() for name in classes for parent in PurePosixPath(name).parents}
    for name in subject.jar.files:
        if name.startswith("org/"):
            continue
        data = subject.jar.zip.read(name)
        if b"harness" in data.lower():
            yield f"{name} names the test harness"
            return
        for path in sorted({match.group().decode().replace(".", "/").rstrip("/") for match in NAME_IN_MOD.finditer(data)}):
            if path not in classes and path not in packages:
                yield f"{name} names {path}, which is not in the jar"


def licenses(subject: Subject) -> Iterator[str]:
    for name in LEGACY_LICENSES if subject.target.legacy else LICENSES:
        if name not in subject.jar.names:
            yield f"the jar has no {name}"


def class_versions(subject: Subject) -> Iterator[str]:
    wanted = subject.target.java + CLASS_VERSION_OFFSET
    for name in sorted(subject.jar.names):
        if name.startswith("dev/") and name.endswith(".class"):
            with subject.jar.zip.open(name) as stream:
                major = int.from_bytes(stream.read(8)[6:8], "big")
            if major != wanted:
                yield f"{name} has the class version {major}, not {wanted}"
                return


def dependency_ranges(mods_toml: dict[str, Any]) -> dict[str, str]:
    groups = mods_toml.get("dependencies", {}).values()
    return {dependency["modId"]: dependency["versionRange"] for group in groups for dependency in group}


def expect(file: str, what: str, actual: str | None, wanted: str) -> Iterator[str]:
    if actual != wanted:
        yield f"{file} has the {what} {actual}, not {wanted}"


def icon(subject: Subject, file: str, name: str | None) -> Iterator[str]:
    # The mod list of Forge 1.16.5 to 1.19.2 stops the game when the name of the icon has a folder.
    if name not in subject.jar.names or "/" in name:
        yield f"{file} has the icon {name}, which is not a file at the root of the jar"


def loader_metadata(subject: Subject) -> Iterator[str]:
    jar, loader, node = subject.jar, subject.target.loader, subject.node_properties
    if loader == "fabric":
        mod = jar.json("fabric.mod.json")
        depends = mod.get("depends", {})
        yield from expect("fabric.mod.json", "minecraft range", depends.get("minecraft"), node["minecraft_range_fabric"])
        yield from expect("fabric.mod.json", "fabricloader range", depends.get("fabricloader"), f">={subject.build['fabric_loader_min']}")
        yield from icon(subject, "fabric.mod.json", mod.get("icon"))
        return
    # NeoForge 1.20.4 still uses META-INF/mods.toml.
    file = "META-INF/neoforge.mods.toml" if "META-INF/neoforge.mods.toml" in jar.names else "META-INF/mods.toml"
    content = tomllib.loads(jar.text(file))
    mod, ranges = content["mods"][0], dependency_ranges(content)
    yield from expect(file, "minecraft range", ranges.get("minecraft"), node[f"minecraft_range_{loader}"])
    yield from expect(file, f"{loader} range", ranges.get(loader), node[f"{loader}_range"])
    yield from icon(subject, file, mod.get("iconFile", mod.get("logoFile")))


def legacy_metadata(subject: Subject) -> Iterator[str]:
    jar, minecraft = subject.jar, subject.target.minecraft
    mod = jar.json("mcmod.info")[0]
    yield from expect("mcmod.info", "mcversion", mod.get("mcversion"), minecraft)
    yield from icon(subject, "mcmod.info", mod.get("logoFile"))
    if not mod.get("version", "").endswith(f"+{minecraft}"):
        yield f"the version {mod.get('version')} of mcmod.info does not end with +{minecraft}"
    yield from expect("the manifest", "TweakClass", jar.manifest.get("TweakClass"), "org.spongepowered.asm.launch.MixinTweaker")
    yield from expect("the manifest", "MixinConfigs", jar.manifest.get("MixinConfigs"), "mixins.albedo.json")
    if "mixins.albedo.refmap.json" not in jar.names:
        yield "the jar has no mixins.albedo.refmap.json"


def legacy_mixins(subject: Subject) -> Iterator[str]:
    yield from mixin_config(subject, "mixins.albedo.json", "dev/albedo/legacy/mixin/")


Check = Callable[[Subject], Iterable[str]]
COMMON_CHECKS: tuple[Check, ...] = (entries_without_source, names_of_missing_code, licenses, class_versions)
MODERN_CHECKS: tuple[Check, ...] = (*COMMON_CHECKS, common_mixins, forge_mixins, loader_metadata)
LEGACY_CHECKS: tuple[Check, ...] = (*COMMON_CHECKS, legacy_metadata, legacy_mixins)


def examine(subject: Subject) -> list[str]:
    checks = LEGACY_CHECKS if subject.target.legacy else MODERN_CHECKS
    return [message for check in checks for message in check(subject)]


def examine_file(file: Path) -> list[str]:
    target = project.target_of_jar(file.name)
    try:
        jar = Jar(file)
    except (OSError, zipfile.BadZipFile):
        return ["cannot read the jar"]
    with jar:
        try:
            return examine(Subject(jar, target, target.properties(), project.build_properties(), release_sources(target)))
        except (KeyError, ValueError) as error:
            # Missing zip entry or metadata key (KeyError) or malformed JSON/TOML metadata (ValueError).
            return [f"a check cannot read the jar: {error}"]


def jar_files(arguments: list[Path]) -> list[Path]:
    files = []
    for argument in arguments:
        found = sorted(argument.glob("*.jar")) if argument.is_dir() else [argument]
        if not found:
            raise ToolError(f"no jars in {argument}")
        files += found
    return files


def main(arguments: list[str]) -> int:
    parser = argparse.ArgumentParser(prog="python -m tools check-jar", description=__doc__)
    parser.add_argument("jars", nargs="+", type=Path, help="release jars or directories containing release jars")
    failed = False
    for file in jar_files(parser.parse_args(arguments).jars):
        messages = examine_file(file)
        failed = failed or bool(messages)
        for message in messages:
            print(Problem(file.as_posix(), message))
        if not messages:
            print(f"{file.as_posix()}: the static check passed")
    return 1 if failed else 0
