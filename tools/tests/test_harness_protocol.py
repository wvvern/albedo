import unittest

from tools.harness import protocol


class ProtocolTest(unittest.TestCase):
    def test_names_harness_matches_whole_folder_name(self):
        folder = "/tmp/albedo-harness-1000/fabric-1.21.1"
        self.assertTrue(protocol.names_harness(f"java -Dalbedo.harness={folder} Main", folder))
        self.assertTrue(protocol.names_harness(f'java "-Pharness={folder}"', folder))
        self.assertFalse(protocol.names_harness(f"java -Dalbedo.harness={folder}1 Main", folder))
        self.assertFalse(protocol.names_harness("java -Dalbedo.harness=/tmp/albedo-harness-1000/forge-1.8.9", folder))

    def test_hook_ran_requires_nonzero_count_and_whole_word(self):
        line = "hooks: tint=0 sodiumTint=12 fullbright=1"
        self.assertFalse(protocol.hook_ran(line, "tint"))
        self.assertTrue(protocol.hook_ran(line, "sodiumTint"))
        self.assertTrue(protocol.hook_ran(line, "fullbright"))

    def test_images_of_matches_screenshots_and_frames(self):
        present = ("01-vanilla.png", "trail-0.png", "trail-1.png")
        self.assertEqual((["01-vanilla.png"], True), protocol.images_of("screenshot 01-vanilla", present))
        self.assertEqual(([], False), protocol.images_of("screenshot 02-missing", present))
        self.assertEqual((["trail-0.png", "trail-1.png"], True), protocol.images_of("frames 2 trail", present))
        self.assertEqual((["trail-0.png", "trail-1.png"], False), protocol.images_of("frames 3 trail", present))
        self.assertEqual(([], False), protocol.images_of("frames 2 c03-far", ("c03-far-prismatic-00.png", "c03-far-prismatic-01.png")))
        self.assertEqual(([], True), protocol.images_of("wait 10", present))
