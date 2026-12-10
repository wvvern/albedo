import unittest
from pathlib import Path

from tools import gradle


class FlagsTest(unittest.TestCase):
    def test_each_property_that_is_set_is_a_flag(self):
        properties = {"harness": r"C:\Temp\h", "compat": "", "backend": "vulkan", "vulkanValidation": False, "quilt": True}
        self.assertEqual([r"-Pharness=C:\Temp\h", "-Pbackend=vulkan", "-Pquilt"], gradle.property_flags(properties))

    def test_a_harness_build_keeps_its_state_in_its_own_project_cache_folder(self):
        self.assertEqual(["--project-cache-dir", str(Path("modern") / ".gradle-harness")], gradle.harness_cache(Path("modern")))


if __name__ == "__main__":
    unittest.main()
