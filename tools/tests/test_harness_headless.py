import os
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from tools.harness import headless, launch_spec, protocol
from tools.harness.headless import Display
from tools.report import ToolError

PLAYER = {
    "HOME": "/home/player",
    "PATH": "/usr/bin",
    "WAYLAND_DISPLAY": "wayland-1",
    "DISPLAY": ":0",
    "HYPRLAND_INSTANCE_SIGNATURE": "abc",
    "XDG_SESSION_TYPE": "wayland",
}
DISPLAY = Display(":3", "wayland-4")


class EnvironmentTest(unittest.TestCase):
    def test_the_compositor_has_no_display_of_the_player_and_only_the_headless_backend(self):
        display_file = Path("/tmp/sway.display")
        environment = headless.compositor_environment(PLAYER, display_file)
        self.assertNotIn("WAYLAND_DISPLAY", environment)
        self.assertNotIn("DISPLAY", environment)
        self.assertNotIn("HYPRLAND_INSTANCE_SIGNATURE", environment)
        self.assertEqual("headless", environment["WLR_BACKENDS"])
        self.assertEqual(str(display_file), environment[headless.FILE_VARIABLE])
        self.assertEqual("/home/player", environment["HOME"])

    def test_the_game_gets_only_the_headless_x_display(self):
        environment = headless.game_environment(PLAYER, DISPLAY, ())
        self.assertEqual(":3", environment["DISPLAY"])
        self.assertEqual("x11", environment["XDG_SESSION_TYPE"])
        self.assertNotIn("WAYLAND_DISPLAY", environment)
        self.assertNotIn("HYPRLAND_INSTANCE_SIGNATURE", environment)
        self.assertEqual("/usr/bin", environment["PATH"])

    def test_sdl_gets_x11_also_when_the_player_asks_for_wayland(self):
        environment = headless.game_environment(PLAYER | {"SDL_VIDEODRIVER": "wayland", "SDL_VIDEO_DRIVER": "wayland"}, DISPLAY, ())
        self.assertEqual("x11", environment["SDL_VIDEODRIVER"])
        self.assertEqual("x11", environment["SDL_VIDEO_DRIVER"])

    def test_the_variables_of_a_launch_come_last_but_never_name_a_display(self):
        additions = (("CLASSPATH", "a.jar:b.jar"), ("WAYLAND_DISPLAY", "wayland-1"), ("DISPLAY", ":0"))
        environment = headless.game_environment(PLAYER, DISPLAY, additions)
        self.assertEqual("a.jar:b.jar", environment["CLASSPATH"])
        self.assertEqual((":3", None), (environment["DISPLAY"], environment.get("WAYLAND_DISPLAY")))

    def test_the_player_environment_is_not_changed(self):
        before = dict(PLAYER)
        headless.game_environment(PLAYER, DISPLAY, ())
        self.assertEqual(before, PLAYER)


class DisplayFileTest(unittest.TestCase):
    def test_the_file_has_the_x_display_then_the_wayland_display(self):
        self.assertEqual(DISPLAY, headless.parse_display_file(":3\nwayland-4\n"))

    def test_a_file_that_sway_has_not_finished_is_no_display(self):
        for text in ("", ":3\n", "\n\n", ":3\n\n"):
            self.assertIsNone(headless.parse_display_file(text))

    def test_an_x_display_without_a_colon_is_no_display(self):
        self.assertIsNone(headless.parse_display_file("3\nwayland-4\n"))


class ConfigTest(unittest.TestCase):
    def test_windows_float_with_no_border_on_an_output_larger_than_the_run(self):
        text = headless.config_text()
        self.assertIn("for_window [all] floating enable", text)
        self.assertIn("default_floating_border none", text)
        self.assertIn("xwayland force", text)
        width, height = headless.OUTPUT_SIZE
        self.assertGreaterEqual(width, protocol.WINDOW_SIZE[0])
        self.assertGreaterEqual(height, protocol.WINDOW_SIZE[1])

    def test_sway_writes_its_displays_to_the_file_of_the_variable(self):
        self.assertIn(f'> "${headless.FILE_VARIABLE}"', headless.config_text())


@unittest.skipIf(os.name == "nt", "the headless display is the one of Linux")
class ArgumentsTest(unittest.TestCase):
    def test_the_game_command_line_splits_into_its_arguments_also_with_a_space_in_a_path(self):
        line = " ".join(
            launch_spec.quote(argument) for argument in ["/jdk/bin/java", "-Dalbedo.harness=/tmp/albedo harness/x", "@/tmp/a b/launch.args"]
        )
        self.assertEqual(["/jdk/bin/java", "-Dalbedo.harness=/tmp/albedo harness/x", "@/tmp/a b/launch.args"], headless.arguments_of(line))

    def test_the_production_command_line_keeps_its_empty_braces(self):
        self.assertEqual(["/jdk/bin/java", "--userProperties", "{}"], headless.arguments_of('"/jdk/bin/java" --userProperties {}'))


@unittest.skipIf(os.name == "nt", "the harness folder of Windows is in the temp folder of the user")
class PrivateRootTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.top = Path(temp.name) / "albedo-harness-1000"
        patch = mock.patch.object(headless, "HARNESS_ROOT", self.top / "albedo")
        patch.start()
        self.addCleanup(patch.stop)

    def test_makes_the_folder_of_the_user_private(self):
        headless.private_root()
        self.assertTrue((self.top / "albedo").is_dir())
        self.assertEqual(self.top.stat().st_mode & 0o777, 0o700)

    def test_refuses_a_folder_that_others_can_open(self):
        self.top.mkdir(mode=0o755)
        self.top.chmod(0o755)
        with self.assertRaises(ToolError):
            headless.private_root()

    def test_refuses_a_link(self):
        target = self.top.with_name("elsewhere")
        target.mkdir(mode=0o700)
        self.top.symlink_to(target)
        with self.assertRaises(ToolError):
            headless.private_root()


class LinuxDisplaysTest(unittest.TestCase):
    def test_each_game_has_its_own_sway_and_a_stop_ends_only_that_one(self):
        # CI installs no psutil, which only the harness needs; the stop of this test does not use it.
        modules = mock.patch.dict(sys.modules, {"psutil": mock.MagicMock()})
        modules.start()
        self.addCleanup(modules.stop)
        from tools.harness.linux import Linux

        games = [mock.Mock(pid=11), mock.Mock(pid=12)]
        sways = [mock.Mock(name="sway-11"), mock.Mock(name="sway-12")]
        with (
            mock.patch.object(headless, "check"),
            mock.patch.object(headless, "start_hidden", side_effect=list(zip(games, sways, strict=True))),
            mock.patch.object(headless, "stop") as stop,
            mock.patch("tools.harness.processes.kill_java"),
            mock.patch("os.killpg", create=True),
        ):
            system = Linux()
            first, second = (system.start(mock.Mock(), Path("h")) for _ in range(2))
            system.stop(first, Path("h"))
        self.assertEqual((first, second), (11, 12))
        stop.assert_called_once_with(sways[0])
        self.assertEqual(list(system.displays), [12])

    def test_the_sway_of_a_game_that_ended_stops_at_once(self):
        modules = mock.patch.dict(sys.modules, {"psutil": mock.MagicMock()})
        modules.start()
        self.addCleanup(modules.stop)
        from tools.harness.linux import Linux

        game, sway = mock.Mock(pid=11), mock.Mock(name="sway-11")
        game.poll.side_effect = [None, 0, 0]
        with (
            mock.patch.object(headless, "check"),
            mock.patch.object(headless, "start_hidden", return_value=(game, sway)),
            mock.patch.object(headless, "stop") as stop,
        ):
            system = Linux()
            pid = system.start(mock.Mock(), Path("h"))
            self.assertEqual([True, False, False], [system.alive(pid) for _ in range(3)])
        stop.assert_called_once_with(sway)
