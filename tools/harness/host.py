"""The session.System of this operating system: the hidden desktop on Windows, a headless sway on Linux."""

import os
import sys

from tools.harness.session import System
from tools.report import ToolError


def system() -> System:
    # Imported here, so that a run loads only the calls of its own system.
    if os.name == "nt":
        from tools.harness.windows import Windows

        return Windows()
    if sys.platform.startswith("linux"):
        from tools.harness.linux import Linux

        return Linux()
    raise ToolError("the game harness runs only on Windows, with a hidden desktop, and on Linux, with a headless sway")
