import json
import os
import unittest
import zipfile
from pathlib import Path
from unittest import mock

from tools.harness import optifine, prodrun, rundir
from tools.harness.prodrun import MINECRAFT, Installation
from tools.report import ToolError
from tools.tests.fixtures import temp_dir


def library(name: str, **fields: object) -> dict[str, object]:
    return {"name": name, **fields}


class InstallationTest(unittest.TestCase):
    def setUp(self):
        root = temp_dir(self)
        self.installation = Installation(root / "minecraft", root / "caches")

    def install(self, group: str, artifact: str, version: str) -> Path:
        jar = self.installation.minecraft / "libraries" / Path(*group.split(".")) / artifact / version / f"{artifact}-{version}.jar"
        jar.parent.mkdir(parents=True)
        jar.touch()
        return jar

    def cache(self, group: str, artifact: str, version: str) -> Path:
        folder = self.installation.gradle_caches / "modules-2" / "files-2.1" / group / artifact / version / "0123abcd"
        folder.mkdir(parents=True)
        jar = folder / f"{artifact}-{version}.jar"
        jar.touch()
        return jar

    def forge_jar(self, libraries: list[dict[str, object]]) -> Path:
        jar = self.install("net.minecraftforge", "forge", f"{MINECRAFT}-11.15.1.2318")
        with zipfile.ZipFile(jar, "w") as archive:
            archive.writestr("version.json", json.dumps({"libraries": libraries}))
        return jar

    def vanilla(self, libraries: list[dict[str, object]]) -> None:
        file = self.installation.minecraft / "versions" / MINECRAFT / f"{MINECRAFT}.json"
        file.parent.mkdir(parents=True)
        file.write_text(json.dumps({"libraries": libraries}), encoding="utf-8")

    def test_a_library_of_the_launcher_comes_before_the_gradle_cache(self):
        installed = self.install("org.ow2.asm", "asm", "5.0.3")
        self.cache("org.ow2.asm", "asm", "5.0.3")
        self.assertEqual(installed, self.installation.library("org.ow2.asm:asm:5.0.3"))

    def test_a_library_that_only_gradle_has_comes_from_its_cache(self):
        cached = self.cache("org.ow2.asm", "asm", "5.0.3")
        self.assertEqual(cached, self.installation.library("org.ow2.asm:asm:5.0.3"))

    def test_a_missing_library_is_an_error(self):
        with self.assertRaises(ToolError):
            self.installation.library("org.ow2.asm:asm:5.0.3")

    def test_the_newest_forge_jar_is_the_one(self):
        self.install("net.minecraftforge", "forge", f"{MINECRAFT}-11.15.1.1722")
        newest = self.install("net.minecraftforge", "forge", f"{MINECRAFT}-11.15.1.2318")
        self.assertEqual(newest, self.installation.forge_jar())

    def test_no_forge_jar_is_an_error(self):
        with self.assertRaises(ToolError):
            self.installation.forge_jar()

    def test_the_class_path_has_each_allowed_library_once_then_forge_and_the_game(self):
        launchwrapper = self.install("net.minecraft", "launchwrapper", "1.12")
        asm = self.cache("org.ow2.asm", "asm-all", "5.0.3")
        lwjgl = self.install("org.lwjgl.lwjgl", "lwjgl", "2.9.4")
        forge = self.forge_jar(
            [
                library("net.minecraftforge:forge:1.8.9-11.15.1.2318"),
                library("net.minecraft:launchwrapper:1.12"),
                library("org.ow2.asm:asm-all:5.0.3", rules=[{"action": "allow"}]),
                library("tv.twitch:twitch-platform:6.5", natives={"windows": "natives-windows"}),
                library("ca.weblite:java-objc-bridge:1.0.0", rules=[{"action": "allow", "os": {"name": "osx"}}]),
            ]
        )
        self.vanilla([library("net.minecraft:launchwrapper:1.11"), library("org.lwjgl.lwjgl:lwjgl:2.9.4")])
        game = self.installation.minecraft / "versions" / MINECRAFT / f"{MINECRAFT}.jar"
        expected = [launchwrapper, asm, lwjgl, forge, game]
        self.assertEqual(os.pathsep.join(map(str, expected)), self.installation.class_path(forge))

    def test_production_client_passes_command_tuple_and_classpath_env(self):
        forge = self.forge_jar([])
        self.vanilla([])
        launch = prodrun.production_client(Path("/jdk8/bin/java"), self.installation, forge, Path("/game dir"), Path("/harness"), dump_classes=True)
        self.assertEqual(str(Path("/jdk8/bin/java")), launch.command[0])
        self.assertIn(f"-Dalbedo.harness={Path('/harness')}", launch.command)
        self.assertIn("-Dlegacy.debugClassLoading=true", launch.command)
        self.assertIn(str(Path("/game dir")), launch.command)
        self.assertIn("CLASSPATH", dict(launch.environment))

    def test_a_java_8_folder_is_one_of_java_8_and_not_one_of_a_version_with_1_8_inside(self):
        for name in (
            "jdk1.8.0_412",
            "corretto-1.8.0_452",
            "java-1.8.0-openjdk",
            "java-8-openjdk",
            "temurin-8.0.452+9",
            "temurin-8-amd64-linux.2",
            "zulu-8.86.0.25",
        ):
            self.assertTrue(prodrun.java_8_folder(name), name)
        for name in ("zulu-11.80.21", "java-21-openjdk", "temurin-21.0.8+9", "jdk-11.0.18"):
            self.assertFalse(prodrun.java_8_folder(name), name)

    def test_library_aliases_resolve_asm_and_scala_modules(self):
        asm_debug = self.cache("org.ow2.asm", "asm-debug-all", "5.2")
        scala_xml = self.cache("org.scala-lang.modules", "scala-xml_2.11", "1.0.2")
        self.assertEqual(asm_debug, self.installation.library("org.ow2.asm:asm-all:5.2"))
        self.assertEqual(scala_xml, self.installation.library("org.scala-lang:scala-xml_2.11:1.0.2"))

    def test_clientreq_false_libraries_are_skipped(self):
        asm = self.cache("org.ow2.asm", "asm-all", "5.0.3")
        forge = self.forge_jar(
            [
                library("org.ow2.asm:asm-all:5.0.3", clientreq=True),
                library("org.jline:jline:3.5.1", clientreq=False),
            ]
        )
        self.vanilla([])
        entries = self.installation.class_path(forge).split(os.pathsep)
        self.assertIn(str(asm), entries)
        self.assertFalse(any("jline" in entry for entry in entries))

    def test_1_12_2_falls_back_to_gradle_and_essential_loom_caches(self):
        root = temp_dir(self)
        mc = "1.12.2"
        install = Installation(root / "empty-mc", root / "caches", mc)
        forge_dir = install.gradle_caches / "modules-2" / "files-2.1" / "net.minecraftforge" / "forge" / "1.12.2-14.23.5.2847" / "abcd"
        forge_dir.mkdir(parents=True)
        forge = forge_dir / "forge-1.12.2-14.23.5.2847-universal.jar"
        with zipfile.ZipFile(forge, "w") as archive:
            archive.writestr("version.json", json.dumps({"libraries": []}))
        loom_mc = install.gradle_caches / "essential-loom" / mc
        loom_mc.mkdir(parents=True)
        (loom_mc / "minecraft-info.json").write_text(json.dumps({"assetIndex": {"id": "1.12"}, "libraries": []}), encoding="utf-8")
        client_jar = loom_mc / "minecraft-client.jar"
        client_jar.touch()
        index_file = install.gradle_caches / "essential-loom" / "assets" / "indexes" / "1.12.2-1.12.json"
        index_file.parent.mkdir(parents=True)
        index_file.write_text("{}", encoding="utf-8")
        self.assertEqual(forge, install.forge_jar())
        self.assertEqual(client_jar, install.vanilla_jar())
        self.assertEqual((install.gradle_caches / "essential-loom" / "assets", "1.12.2-1.12"), install.assets())
        self.assertEqual(loom_mc / "natives", install.natives())
        launch = prodrun.production_client(Path("/jdk8/bin/java"), install, forge, Path("/game"), Path("/harness"), dump_classes=False)
        version_index = launch.command.index("--version")
        self.assertEqual("1.12.2", launch.command[version_index + 1])
        self.assertIn(str(client_jar), dict(launch.environment)["CLASSPATH"].split(os.pathsep))


class VariantTest(unittest.TestCase):
    def test_a_variant_without_quake_has_the_game_options_only(self):
        for variant in ("none", "default"):
            self.assertEqual((prodrun.GAME_OPTIONS, {}), prodrun.variant_options(variant))

    def test_the_quake_variants_set_graphics_and_smooth_lighting(self):
        cases = {"quake": ("false", "0"), "quake-ao": ("false", "2"), "quake-fancy": ("true", "0")}
        for variant, (fancy, ao) in cases.items():
            game, optifine_options = prodrun.variant_options(variant)
            self.assertEqual((fancy, ao), (game["fancyGraphics"], game["ao"]), variant)
            self.assertEqual(prodrun.QUAKE_OPTIFINE_OPTIONS, optifine_options)


class PrepareGameDirTest(unittest.TestCase):
    def test_shader_pack_writes_optionsshaders_and_disables_fast_render(self):
        root = temp_dir(self)
        work = root / "work"
        work.mkdir()
        (work / "OptiFine_1.12.2_HD_U_G5.jar").write_bytes(b"of")
        release = root / "albedo-forge-1.0+1.12.2.jar"
        release.write_bytes(b"mod")
        pack = root / "BSL.zip"
        pack.write_bytes(b"shader")
        game = root / "game"
        with mock.patch.object(prodrun, "WORK", work):
            prodrun.prepare_game_dir(game, release, "quake", None, (), mc="1.12.2", shader_pack=pack)
        self.assertTrue((game / "mods" / "OptiFine_1.12.2_HD_U_G5.jar").is_file())
        self.assertEqual("shaderPack=BSL.zip\n", (game / "optionsshaders.txt").read_text())
        self.assertTrue((game / "shaderpacks" / "BSL.zip").is_file())
        self.assertEqual("false", rundir.read_options(game / "optionsof.txt")["ofFastRender"])
        self.assertEqual("true", prodrun.QUAKE_OPTIFINE_OPTIONS["ofFastRender"])
        with mock.patch.object(prodrun, "WORK", work):
            prodrun.prepare_game_dir(game, release, "quake", None, (), mc="1.12.2", shader_pack=None)
        self.assertEqual("shaderPack=OFF\n", (game / "optionsshaders.txt").read_text())
        self.assertEqual("true", rundir.read_options(game / "optionsof.txt")["ofFastRender"])


class CliTest(unittest.TestCase):
    def test_game_dir_includes_minecraft_version(self):
        self.assertEqual(prodrun.WORK / "game-1.8.9-default", optifine.game_dir("default", None))
        self.assertEqual(prodrun.WORK / "game-1.12.2-default", optifine.game_dir("default", None, "1.12.2"))
        self.assertEqual(prodrun.WORK / "game-1.12.2-mods-none", optifine.game_dir("none", Path("/mods"), "1.12.2"))

    def test_mc_and_shader_pack_cli_validation(self):
        variants, options, _ = optifine.parse(["--mc", "1.12.2", "--variants", "default", "--shader-pack", "pack.zip"])
        self.assertEqual(["default"], variants)
        self.assertEqual("1.12.2", options.mc)
        self.assertEqual(Path("pack.zip").resolve(), options.shader_pack)
        with self.assertRaisesRegex(ToolError, "--shader-pack needs OptiFine"):
            optifine.parse(["--variants", "none", "--shader-pack", "pack.zip"])
        variants, options, _ = optifine.parse(["--variants", "none", "--mods", "/tmp/mods", "--shader-pack", "pack.zip"])
        self.assertEqual(["none"], variants)
        self.assertEqual(Path("/tmp/mods"), options.mods)
