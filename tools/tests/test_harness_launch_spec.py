import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from tools import project
from tools.harness import launch_spec
from tools.harness.launch_spec import Spec
from tools.project import Target

FABRIC = Target("fabric", "26.3", "26.3", 25, legacy=False)
LEGACY = Target("forge", "1.8.9", "1.8.9", 8, legacy=True)
PREPARE_RUN = str(Path("/repo/modern/fabric/versions/26.3/run"))


def spec(**changes) -> Spec:
    values = {
        "java": "/jdk/bin/java",
        "jvm_args": ("-Dfabric.development=true", "-Djava.class.path=a.jar:b.jar", "-Dalbedo.harness=/tmp/prepare", "-Xmx512m"),
        "class_path": ("a.jar", "b.jar"),
        "main": "net.fabricmc.devlaunchinjector.Main",
        "args": ("--width", "1600", f"--gameDir={PREPARE_RUN}"),
        "cwd": Path(PREPARE_RUN),
        "environment": {"PATH": "/usr/bin", "MOD_CLASSES": "albedo%%/x", "WAYLAND_DISPLAY": "wayland-9", "PWD": "/repo/modern"},
    }
    return Spec(**(values | changes))


class SpecTest(unittest.TestCase):
    def test_the_file_of_a_target_is_named_after_its_project_path(self):
        folder = Path("specs")
        self.assertEqual(folder / "_fabric_26.3.json", launch_spec.spec_file(folder, FABRIC))
        self.assertEqual(folder / "_1.8.9.json", launch_spec.spec_file(folder, LEGACY))

    def test_a_record_reads_back(self):
        with tempfile.TemporaryDirectory() as temp:
            file = Path(temp) / "spec.json"
            record = {"java": "j", "jvm_args": ["-Da"], "class_path": ["c"], "main": "M", "args": ["x y"], "cwd": "/w", "environment": {"A": "1"}}
            file.write_text(json.dumps(record), encoding="utf-8")
            self.assertEqual(Spec("j", ("-Da",), ("c",), "M", ("x y",), Path("/w"), {"A": "1"}), launch_spec.read(file))

    def test_the_environment_adds_only_what_the_run_task_added_and_no_display(self):
        self.assertEqual({"MOD_CLASSES": "albedo%%/x"}, launch_spec.added_environment(spec(), {"PATH": "/usr/bin"}))

    def test_an_argument_file_line_escapes_backslashes_and_quotes(self):
        self.assertEqual(r'"C:\\Users\\a \"b\""', launch_spec.argument_file_line(r'C:\Users\a "b"'))


PRESS = f"-Dmenu.press={Path(launch_spec.__file__).with_name('press.py')}"


class LaunchTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.harness = Path(temp.name) / "fabric-26.3-shots"
        self.run_dir = project.MODERN / "fabric" / "versions" / "26.3" / "runs" / "shots"
        patcher = mock.patch.dict("os.environ", {"PATH": "/usr/bin"}, clear=True)
        patcher.start()
        self.addCleanup(patcher.stop)

    def test_a_modern_game_reads_its_arguments_from_a_file_and_sets_its_own(self):
        launch = launch_spec.launch(spec(), FABRIC, self.harness, self.run_dir, "3G", 4)
        argument_file = self.harness / "launch.args"
        self.assertEqual(
            ("/jdk/bin/java", PRESS, f"-Dalbedo.harness={self.harness}", "-Xmx3G", "-XX:ActiveProcessorCount=4", f"@{argument_file}"),
            launch.command,
        )
        self.assertEqual(
            [
                '"-Dfabric.development=true"',
                '"-cp"',
                f'"a.jar{os.pathsep}b.jar"',
                '"net.fabricmc.devlaunchinjector.Main"',
                '"--width"',
                '"1600"',
                launch_spec.argument_file_line(f"--gameDir={self.run_dir}"),
            ],
            argument_file.read_text(encoding="utf-8").splitlines(),
        )
        self.assertEqual((self.run_dir, self.harness / "game.log"), (launch.cwd, launch.log))
        self.assertEqual((("MOD_CLASSES", "albedo%%/x"),), launch.environment)

    def test_a_java_8_game_gets_its_class_path_in_the_environment(self):
        launch = launch_spec.launch(spec(args=()), LEGACY, self.harness, self.run_dir, "2G", 2)
        self.assertEqual(
            (
                "/jdk/bin/java",
                PRESS,
                f"-Dalbedo.harness={self.harness}",
                "-Xmx2G",
                "-XX:ActiveProcessorCount=2",
                "-Dfabric.development=true",
                "net.fabricmc.devlaunchinjector.Main",
            ),
            launch.command,
        )
        self.assertEqual(f"a.jar{os.pathsep}b.jar", dict(launch.environment)["CLASSPATH"])
        self.assertFalse((self.harness / "launch.args").exists())
