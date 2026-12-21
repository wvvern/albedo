import re
import unittest
from pathlib import Path
from unittest import mock

from tools import project
from tools.harness import devrun, protocol, rundir, verdict
from tools.harness.devrun import RunOptions
from tools.harness.verdict import Loader
from tools.project import Target
from tools.tests.fixtures import FABRIC_26_3 as FABRIC
from tools.tests.fixtures import FORGE_1_20_1 as FORGE
from tools.tests.fixtures import LEGACY_1_8_9 as LEGACY
from tools.tests.fixtures import NEOFORGE_26_3 as NEOFORGE
from tools.tests.fixtures import temp_dir

HARNESS = Path("harness")


class OptionsTest(unittest.TestCase):
    def test_the_scene_of_the_build_runs_first_and_the_suite_last(self):
        options = RunOptions(suite="chroma", extra=("pastel",))
        self.assertEqual(["scene-modern", "pastel", "chroma"], options.suites(FABRIC))
        self.assertEqual(["scene-legacy", "pastel", "chroma"], options.suites(LEGACY))

    def test_each_suite_with_its_own_folder_gets_a_game_folder_and_a_harness_name(self):
        options = RunOptions(suite="chroma", own_folder=True)
        self.assertEqual(FABRIC.project_dir / "runs" / "chroma", options.run_dir(FABRIC))
        self.assertEqual("fabric-26.3-chroma", options.harness_name(FABRIC))
        self.assertEqual((FABRIC.run_dir, "fabric-26.3"), (RunOptions().run_dir(FABRIC), RunOptions().harness_name(FABRIC)))

    def test_only_a_game_with_a_choice_of_backend_gets_one(self):
        options = RunOptions(backend="vulkan")
        self.assertEqual("vulkan", options.forced_backend(FABRIC))
        self.assertEqual("", options.forced_backend(FORGE))
        self.assertEqual("", options.forced_backend(LEGACY))

    def test_iris_is_one_mod_of_a_list_on_a_modern_target(self):
        self.assertTrue(RunOptions(compat="sodium, iris").iris(FABRIC))
        self.assertFalse(RunOptions(compat="sodium").iris(FABRIC))
        self.assertFalse(RunOptions(compat="iris").iris(LEGACY))
        self.assertEqual("oculus", RunOptions(compat="embeddium, oculus").shader_mod(FORGE))
        self.assertIsNone(RunOptions(compat="oculus").shader_mod(LEGACY))


class LaunchTest(unittest.TestCase):
    def test_the_gradle_properties_of_a_plain_run(self):
        properties = devrun.gradle_properties(FABRIC, HARNESS, RunOptions())
        self.assertEqual({"harness": "harness", "harness_window": "1600x900"}, {name: value for name, value in properties.items() if value})

    def test_the_run_task_scripts_default_to_the_window_size_of_the_harness(self):
        window = f"{protocol.WINDOW_SIZE[0]}x{protocol.WINDOW_SIZE[1]}"
        for script in (project.MODERN / "gradle" / "platform.gradle", project.LEGACY / "version.gradle.kts"):
            defaults = re.findall(r"findProperty\(['\"]harness_window['\"]\) \?: ['\"](\w+)['\"]", script.read_text(encoding="utf-8"))
            self.assertEqual([window], defaults, script.name)

    def test_quilt_runs_the_release_jar_and_quilt_dev_the_classes(self):
        quilt = devrun.gradle_properties(FABRIC, HARNESS, RunOptions(loader=Loader.QUILT))
        quilt_dev = devrun.gradle_properties(FABRIC, HARNESS, RunOptions(loader=Loader.QUILT_DEV))
        self.assertEqual((True, True), (quilt["quilt"], quilt["quiltJar"]))
        self.assertEqual((True, False), (quilt_dev["quilt"], quilt_dev["quiltJar"]))

    def test_a_game_without_a_choice_of_backend_gets_none(self):
        properties = devrun.gradle_properties(LEGACY, HARNESS, RunOptions(compat="sodium", backend="vulkan", vulkan_validation=True))
        self.assertEqual(("sodium", True, ""), (properties["compat"], properties["vulkanValidation"], properties["backend"]))


class ExpectationsTest(unittest.TestCase):
    def test_a_renderer_mod_changes_the_hooks(self):
        self.assertEqual(verdict.MODERN_HOOKS, devrun.expectations(FABRIC, RunOptions()).hooks)
        self.assertIn("particleTint", devrun.expectations(FABRIC, RunOptions(suite="bits")).hooks)
        self.assertTrue(devrun.expectations(FABRIC, RunOptions(suite="shots")).repaints)
        self.assertFalse(devrun.expectations(FABRIC, RunOptions(suite="mod-list")).repaints)
        self.assertTrue(devrun.expectations(FABRIC, RunOptions(suite="teams")).repaints)
        expected = devrun.expectations(FABRIC, RunOptions(compat="sodium", backend="vulkan", loader=Loader.QUILT))
        self.assertEqual(
            (verdict.RENDERER_MOD_HOOKS, "vulkan", Loader.QUILT, True, False),
            (expected.hooks, expected.backend, expected.loader, expected.renderer_mod, expected.shader_pack),
        )

    def test_a_shader_pack_counts_only_with_iris(self):
        pack = Path("pack.zip")
        self.assertTrue(devrun.expectations(FABRIC, RunOptions(compat="iris", shader_pack=pack)).shader_pack)
        self.assertTrue(devrun.expectations(FORGE, RunOptions(compat="oculus", shader_pack=pack)).shader_pack)
        self.assertFalse(devrun.expectations(LEGACY, RunOptions(compat="iris", shader_pack=pack)).shader_pack)
        self.assertFalse(devrun.expectations(LEGACY, RunOptions(compat="oculus", shader_pack=pack)).shader_pack)


class RunDirTest(unittest.TestCase):
    def test_the_config_of_each_loader(self):
        self.assertEqual({}, devrun.loader_config(FABRIC, renderer_mod=False))
        self.assertEqual({}, devrun.loader_config(LEGACY, renderer_mod=False))
        self.assertEqual({"fml.toml": ("earlyWindowControl", "false")}, devrun.loader_config(FORGE, renderer_mod=True))
        self.assertEqual(("enableB3DValidationLayer", "true"), devrun.loader_config(NEOFORGE, renderer_mod=False)["neoforge-client.toml"])
        self.assertEqual(("enableB3DValidationLayer", "false"), devrun.loader_config(NEOFORGE, renderer_mod=True)["neoforge-client.toml"])

    def test_the_game_folder_of_a_run(self):
        run_dir = temp_dir(self)
        (run_dir / "mods").mkdir()
        (run_dir / "mods" / "albedo-fabric-0.6.2+26.3.jar").write_bytes(b"jar")
        (run_dir / "mods" / "sodium.jar").write_bytes(b"jar")
        rundir.mod_config(run_dir).parent.mkdir(parents=True)
        rundir.mod_config(run_dir).write_text("{}")
        with mock.patch.object(Target, "run_dir", run_dir):
            devrun.prepare_run_dir(NEOFORGE, RunOptions(gui_scale=2, option_lines=("useVbo:false", "narrator:1"), compat="iris"))
        options = rundir.read_options(run_dir / "options.txt")
        self.assertEqual(("2", "false", "1", "0.0"), (options["guiScale"], options["useVbo"], options["narrator"], options["soundCategory_master"]))
        self.assertEqual(["sodium.jar"], [jar.name for jar in (run_dir / "mods").iterdir()])
        self.assertEqual("earlyWindowControl = false\n", (run_dir / "config" / "fml.toml").read_text())
        self.assertEqual("enableB3DValidationLayer = false\n", (run_dir / "config" / "neoforge-client.toml").read_text())
        self.assertIn("enableShaders=false", (run_dir / "config" / "iris.properties").read_text())
        self.assertFalse(rundir.mod_config(run_dir).exists())

    def test_oculus_writes_oculus_properties(self):
        run_dir = temp_dir(self)
        pack = run_dir / "pack.zip"
        pack.write_bytes(b"zip")
        with mock.patch.object(Target, "run_dir", run_dir):
            devrun.prepare_run_dir(FORGE, RunOptions(compat="oculus", shader_pack=pack))
        self.assertIn("shaderPack=pack.zip", (run_dir / "config" / "oculus.properties").read_text())
