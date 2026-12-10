import unittest
from pathlib import Path
from unittest import mock

from tools import build, gradle, project
from tools.project import Node
from tools.report import ToolError
from tools.tests.fixtures import FABRIC_26_3, NEOFORGE_26_3, temp_dir


class FlagsTest(unittest.TestCase):
    def test_each_property_that_is_set_is_a_flag(self):
        properties = {"harness": "/tmp/h", "compat": "", "backend": "vulkan", "vulkanValidation": False, "quilt": True}
        self.assertEqual(["-Pharness=/tmp/h", "-Pbackend=vulkan", "-Pquilt"], gradle.property_flags(properties))

    def test_a_harness_build_keeps_its_state_in_its_own_project_cache_folder(self):
        self.assertEqual(["--project-cache-dir", str(Path("modern") / ".gradle-harness")], gradle.harness_cache(Path("modern")))


class BuildTest(unittest.TestCase):
    def setUp(self):
        self.dir = temp_dir(self)
        self.out = self.dir / "dist"
        self.node = Node("26.3", False, (FABRIC_26_3, NEOFORGE_26_3))

    def test_copies_built_jars_and_removes_stale_versions(self):
        built_jar = self.dir / FABRIC_26_3.jar_name("1.2.0")
        built_jar.write_bytes(b"new")
        self.out.mkdir()
        stale = self.out / FABRIC_26_3.jar_name("1.1.0")
        stale.write_bytes(b"old")

        with (
            mock.patch.object(build, "wait_for_harness"),
            mock.patch.object(build, "say"),
            mock.patch.object(project, "nodes", return_value=(self.node,)),
            mock.patch.object(gradle, "run") as run_mock,
            mock.patch.object(project.Target, "jar", return_value=built_jar),
            mock.patch("builtins.print"),
        ):
            build.build({FABRIC_26_3}, "1.2.0", self.out, ["--offline"])

        run_mock.assert_called_once_with(FABRIC_26_3.build_dir, "-Pmod_version=1.2.0", "--offline", FABRIC_26_3.release_task, log=None)
        self.assertFalse(stale.exists())
        self.assertEqual(b"new", (self.out / built_jar.name).read_bytes())

    def test_harness_build_passes_harness_flags_and_aborts_copy_on_failure(self):
        with (
            mock.patch.object(build, "wait_for_harness"),
            mock.patch.object(build, "say"),
            mock.patch.object(project, "nodes", return_value=(self.node,)),
            mock.patch.object(gradle, "run", side_effect=ToolError("boom")) as run_mock,
            self.assertRaisesRegex(ToolError, "boom"),
        ):
            build.build({FABRIC_26_3}, "1.2.0", self.out, [], harness=True)

        run_mock.assert_called_once_with(
            FABRIC_26_3.build_dir,
            "-Pmod_version=1.2.0",
            "-PharnessJar",
            *gradle.harness_cache(FABRIC_26_3.build_dir),
            FABRIC_26_3.release_task,
            log=None,
        )
        self.assertFalse(self.out.exists())
