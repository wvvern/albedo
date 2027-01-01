import unittest

from mod_tools.report import ToolError

from tools.config import CONFIG, expects_repaint, old_custom_name, wither_of_1_12
from tools.harness import optifine


class AlbedoToolsTest(unittest.TestCase):
    def test_albedo_rules_and_repaint(self) -> None:
        self.assertEqual(wither_of_1_12("WitherBoss #EC00B8"), "Wither #7B00EC")
        self.assertEqual(old_custom_name('CustomName:{"text":"hi"}'), 'CustomName:\'{"text":"hi"}\'')
        self.assertFalse(expects_repaint(["scene-modern", "mod-list"]))
        self.assertTrue(expects_repaint(["scene-modern", "shots"]))

    def test_optifine_shader_pack_requires_optifine(self) -> None:
        with self.assertRaises(ToolError):
            optifine.parse(["--variants", "none", "--shader-pack", "pack.zip"], CONFIG)
