"""Build, check, and test tools for Albedo. Run with: python -m tools <command>."""

import sys

if sys.version_info < (3, 12):  # noqa: UP036 (guard runs on older Pythons)
    sys.exit("the tools need Python 3.12 or newer")
