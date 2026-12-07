import os
import unittest
from pathlib import Path

from tools import gradle
from tools.harness import headless, protocol
from tools.harness.headless import Display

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

    def test_the_variables_of_a_launch_come_last(self):
        environment = headless.game_environment(PLAYER, DISPLAY, (("CLASSPATH", "a.jar:b.jar"),))
        self.assertEqual("a.jar:b.jar", environment["CLASSPATH"])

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
    def test_the_gradle_command_line_splits_into_its_arguments_also_with_a_space_in_a_path(self):
        line = gradle.hidden_command_line(Path("/repo/modern"), ":fabric:26.3:runClient", {"harness": "/tmp/albedo harness/x", "quilt": False})
        self.assertEqual(
            ["/repo/modern/gradlew", "--no-daemon", gradle.ONE_NODE, ":fabric:26.3:runClient", "-Pharness=/tmp/albedo harness/x"],
            headless.arguments_of(line),
        )

    def test_the_production_command_line_keeps_its_empty_braces(self):
        self.assertEqual(["/jdk/bin/java", "--userProperties", "{}"], headless.arguments_of('"/jdk/bin/java" --userProperties {}'))
