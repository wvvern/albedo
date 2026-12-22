import unittest
from dataclasses import replace

from tools import project
from tools.harness import protocol, verdict
from tools.harness.verdict import Evidence, Expectations, Loader, judge
from tools.tests.fixtures import FABRIC_26_3, LEGACY_1_8_9

SIZE = protocol.WINDOW_SIZE
GOOD = Evidence(
    harness_log=[
        "> screenshot 01-vanilla",
        "> skycompare",
        "skycompare galaxy: same",
        "> hooks",
        "hooks: afterSolid=1807 tint=100562 fullbright=3 shadow=2 skyPass=900 mouseGrab=2",
        "> quit",
    ],
    game_log="[main] Albedo ready\n[main] Repainted 812 textures with profile 'quake-white'\n",
    taken_commands=["wait 60", "screenshot 01-vanilla", "skycompare", "frames 2 trail", "hooks", "quit"],
    image_sizes={"01-vanilla.png": SIZE, "trail-0.png": SIZE, "trail-1.png": SIZE},
    has_config=True,
)
EXPECTED = Expectations(hooks=verdict.MODERN_HOOKS)


def with_log(*lines: str) -> Evidence:
    return replace(GOOD, harness_log=[*GOOD.harness_log, *lines])


class JudgeTest(unittest.TestCase):
    def test_a_good_run_passes(self):
        self.assertEqual([], judge(GOOD, EXPECTED))

    def test_a_run_that_left_nothing_fails_for_each_missing_part(self):
        empty = Evidence(harness_log=[], game_log="", taken_commands=[], image_sizes={}, has_config=False)
        self.assertEqual(
            [
                "the run folder does not have config/albedo/config.json",
                "the game did not get to quit",
                "the game log does not have 'Albedo ready'",
                "the game log does not have 'Repainted N textures'",
                "the harness log does not have a hooks line",
            ],
            judge(empty, EXPECTED),
        )

    def test_an_error_line_and_a_failed_compare_fail(self):
        failures = judge(with_log("! unknown command: skyy", "skycompare dusk: DIFFERENT mean 4.1"), EXPECTED)
        self.assertEqual(["harness error: ! unknown command: skyy", "harness compare: skycompare dusk: DIFFERENT mean 4.1"], failures)

    def test_a_game_that_does_not_end_fails(self):
        self.assertEqual(["the game did not end after quit"], judge(replace(GOOD, hung=True), EXPECTED))

    def test_a_gl_error_fails_once(self):
        modern = "[Thread-5/INFO] OpenGL debug message: id=1281, message='GL_INVALID_VALUE error generated. Wrong handle.'\n"
        old = "########## GL ERROR ##########\n@ Post render\n1282: Invalid operation\n"
        cursor = "########## GL ERROR ##########\n@ Render\n65547: X11: Standard cursor shape unavailable\n"
        failures = judge(replace(GOOD, game_log=GOOD.game_log + modern + modern + old + cursor), EXPECTED)
        self.assertEqual(["GL error: GL_INVALID_VALUE error generated. Wrong handle.'", "GL error: 1282: Invalid operation"], failures)

    def test_a_hook_that_did_not_run_fails(self):
        log = [line.replace("tint=100562", "tint=0") for line in GOOD.harness_log]
        failures = judge(replace(GOOD, harness_log=log), EXPECTED)
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("the hook tint did not run: hooks:"), failures[0])

    def test_a_renderer_mod_needs_its_own_tint_hook(self):
        failures = judge(GOOD, replace(EXPECTED, hooks=verdict.RENDERER_MOD_HOOKS, renderer_mod=True))
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("the hook sodiumTint did not run"), failures[0])

    def test_a_death_message_fails_and_command_feedback_does_not(self):
        chat = (
            "[Client thread/INFO]: [CHAT] Player187 fell out of the world\n[CHAT] [Server: Teleported Player655 to 0.5, -60, 4.5]\n"
            "[CHAT] Dev has made the advancement [Acquire Hardware]\n[CHAT] Player484 has just earned the achievement [Taking Inventory]\n"
        )
        failures = judge(replace(GOOD, game_log=GOOD.game_log + chat), EXPECTED)
        self.assertEqual(["the player died: Player187 fell out of the world"], failures)

    def test_zero_repainted_textures_fails(self):
        zero = replace(GOOD, game_log="[main] Albedo ready\n[main] Repainted 0 textures in 4 ms\n")
        self.assertEqual(["the game log does not have 'Repainted N textures'"], judge(zero, EXPECTED))
        self.assertEqual([], judge(zero, replace(EXPECTED, repaints=False)))
        one = replace(GOOD, game_log="[main] Albedo ready\n[main] Repainted 1 textures in 4 ms\n")
        self.assertEqual([], judge(one, EXPECTED))
        self.assertFalse(verdict.expects_repaint(["scene-modern", "mod-list"]))
        self.assertFalse(verdict.expects_repaint(["scene-modern", "mod-list.txt"]))
        self.assertTrue(verdict.expects_repaint(["scene-modern", "teams"]))
        self.assertTrue(verdict.expects_repaint(["scene-modern", "shots"]))
        self.assertTrue(verdict.expects_repaint(["scene-modern", "mod-list", "shots"]))

    def test_each_reload_reason_fails_once_with_no_renderer_mod(self):
        reasons = (
            "3 textures could not be repainted",
            "resource packs exceed texture cache limit",
            "failed to upload repainted textures to GPU",
        )
        for reason in reasons:
            evidence = replace(GOOD, game_log=GOOD.game_log + f"x {reason}\ny {reason}\n")
            failures = judge(evidence, EXPECTED)
            self.assertEqual(1, len(failures), reason)
            self.assertTrue(failures[0].startswith("the game log has a reload reason:"), failures[0])
        # Signs changing transparency is an intentional reload, not a repaint failure.
        signs = replace(GOOD, game_log=GOOD.game_log + "Resources reload because 2 signs changed transparency\n")
        self.assertEqual([], judge(signs, EXPECTED))
        evidence = replace(GOOD, game_log=GOOD.game_log + "x failed to upload repainted textures to GPU\n")
        hooks = [line.replace("tint=100562", "sodiumTint=5") for line in GOOD.harness_log]
        with_mod = replace(EXPECTED, hooks=verdict.RENDERER_MOD_HOOKS, renderer_mod=True)
        self.assertEqual([], judge(replace(evidence, harness_log=hooks), with_mod))

    def test_missing_and_small_images_fail(self):
        sizes = {"trail-0.png": SIZE, "trail-1.png": (854, 480)}
        self.assertEqual(
            ["no image for: screenshot 01-vanilla", "trail-1.png is 854 x 480, expected 1600 x 900"],
            judge(replace(GOOD, image_sizes=sizes), EXPECTED),
        )
        self.assertEqual(
            ["not all images for: frames 2 trail"],
            judge(replace(GOOD, image_sizes={"01-vanilla.png": SIZE, "trail-0.png": SIZE}), EXPECTED),
        )
        self.assertEqual(["not all images for: frames 2 trail"], judge(replace(GOOD, image_sizes={"01-vanilla.png": SIZE}), EXPECTED))
        self.assertEqual(
            ["01-vanilla.png is not a PNG, expected 1600 x 900"],
            judge(replace(GOOD, image_sizes=GOOD.image_sizes | {"01-vanilla.png": None}), EXPECTED),
        )

    def test_a_command_with_no_result_fails(self):
        commands = [*GOOD.taken_commands, "skycompare", "framechanged"]
        self.assertEqual(
            [
                "2 skycompare commands gave only 1 results with 'same'",
                "1 framechanged commands gave only 0 results",
            ],
            judge(replace(GOOD, taken_commands=commands), EXPECTED),
        )

    def test_a_forced_backend_must_be_the_one_that_runs(self):
        expected = replace(EXPECTED, backend="vulkan")
        self.assertEqual(["the game log does not have 'Using graphics backend vulkan'"], judge(GOOD, expected))
        self.assertEqual([], judge(replace(GOOD, game_log=GOOD.game_log + "Using graphics backend Vulkan\n"), expected))

    def test_quilt_must_show_its_version_and_the_release_jar(self):
        self.assertEqual(
            ["the game log does not have the Quilt Loader version line", "the mod table of the game log does not have the release jar of Albedo"],
            judge(GOOD, replace(EXPECTED, loader=Loader.QUILT)),
        )
        for path in ("<mods>\\albedo-fabric-0.6.2+26.3.jar", "<mods>/albedo-fabric-0.6.2+26.3.jar"):
            game = GOOD.game_log + f"Loading Minecraft 26.3 with Quilt Loader 0.30.2\n| albedo | {path} |\n"
            self.assertEqual([], judge(replace(GOOD, game_log=game), replace(EXPECTED, loader=Loader.QUILT)), path)
        quilt_dev_game = replace(GOOD, game_log=GOOD.game_log + "with Quilt Loader 0.30.2\n")
        self.assertEqual([], judge(quilt_dev_game, replace(EXPECTED, loader=Loader.QUILT_DEV)))

    def test_a_shader_pack_that_did_not_load_fails(self):
        expected = replace(EXPECTED, shader_pack=True)
        self.assertEqual(["the shader pack did not load"], judge(GOOD, expected))
        self.assertEqual([], judge(replace(GOOD, game_log=GOOD.game_log + "Using shaderpack: pack.zip\n"), expected))
        iris_failed = replace(GOOD, game_log=GOOD.game_log + "Using shaderpack: pack.zip\nError, disabling shaders\n")
        self.assertEqual(["the shader pack did not load"], judge(iris_failed, expected))
        self.assertEqual([], judge(replace(GOOD, game_log=GOOD.game_log + "Loaded shaderpack: pack.zip\n"), expected))
        for error in ("Shaders can not be loaded", "No shaderpack loaded."):
            of_failed = replace(GOOD, game_log=GOOD.game_log + f"Loaded shaderpack: pack.zip\n{error}\n")
            self.assertEqual(["the shader pack did not load"], judge(of_failed, expected), error)

    def test_verdict_patterns_match_core_log_literals(self):
        albedo = (project.ROOT / "core" / "src" / "main" / "java" / "dev" / "albedo" / "core" / "Albedo.java").read_text(encoding="utf-8")
        refresh = (project.ROOT / "core" / "src" / "main" / "java" / "dev" / "albedo" / "core" / "RefreshResult.java").read_text(encoding="utf-8")
        self.assertIn('"Repainted " + transformed + " textures', albedo)
        self.assertIn('"Repainted " + repainted + " textures"', refresh)
        self.assertIsNotNone(verdict.REPAINTED.search("Repainted 12 textures with profile 'quake-white'"))
        self.assertIsNone(verdict.REPAINTED.search("Repainted 0 textures in 1 ms"))
        expected_failures = (
            "resource packs exceed texture cache limit",
            "textures could not be repainted",
            "failed to upload repainted textures to GPU",
        )
        for literal in expected_failures:
            self.assertIn(literal, albedo)
            self.assertIsNotNone(verdict.RELOAD_REASON.search(literal), literal)
        self.assertIn("signs changed transparency", albedo)
        self.assertIsNone(verdict.RELOAD_REASON.search("2 signs changed transparency"))


class RequiredHooksTest(unittest.TestCase):
    def test_the_hooks_of_each_kind_of_run(self):
        self.assertEqual(verdict.MODERN_HOOKS, verdict.required_hooks(FABRIC_26_3, renderer_mod=False))
        self.assertEqual(verdict.RENDERER_MOD_HOOKS, verdict.required_hooks(FABRIC_26_3, renderer_mod=True))
        self.assertEqual(verdict.LEGACY_HOOKS, verdict.required_hooks(LEGACY_1_8_9, renderer_mod=True))

    def test_the_hooks_of_a_suite_are_required_only_in_it(self):
        for target in (FABRIC_26_3, LEGACY_1_8_9):
            hooks = verdict.required_hooks(target, renderer_mod=False)
            self.assertEqual((*hooks, "headSlot"), verdict.required_hooks(target, renderer_mod=False, suites=["player-layers"]))
            self.assertEqual((*hooks, "nameTags"), verdict.required_hooks(target, renderer_mod=False, suites=["name-tags"]))
            self.assertEqual((*hooks, "skyScaled"), verdict.required_hooks(target, renderer_mod=False, suites=["sky-sharp"]))

    def test_a_dead_particle_hook_fails_the_suite_with_particles(self):
        for target, renderer_mod in ((FABRIC_26_3, False), (FABRIC_26_3, True), (LEGACY_1_8_9, False)):
            hooks = verdict.required_hooks(target, renderer_mod, ["scene-modern", "bits"])
            self.assertEqual((*verdict.required_hooks(target, renderer_mod, ["scene-modern", "shots"]), "particleTint"), hooks)
            self.assertTrue({"teamSkin", "teamArmor", "teamDye"} <= set(verdict.required_hooks(target, renderer_mod, ["teams"])))
        expected = replace(EXPECTED, hooks=verdict.required_hooks(FABRIC_26_3, renderer_mod=False, suites=["bits"]))
        failures = judge(GOOD, expected)
        self.assertEqual(1, len(failures), failures)
        self.assertTrue(failures[0].startswith("the hook particleTint did not run: hooks:"), failures[0])
