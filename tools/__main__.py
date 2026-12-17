"""CLI entry point: python -m tools <command> [arguments]."""

import errno
import importlib
import os
import sys

from tools.report import ToolError

COMMANDS = {
    "build": ("tools.build", "build release jars into build/libs"),
    "lint": ("tools.lint", "run repository checks beyond Checkstyle"),
    "check-jar": ("tools.jar_check", "validate built release jars"),
    "release-notes": ("tools.release_notes", "print the CHANGELOG.md section for a version"),
    "ci-matrix": ("tools.ci_matrix", "print CI build and upload matrices"),
    "harness": ("tools.harness.run", "run headless test suites on target clients"),
    "optifine": ("tools.harness.optifine", "run the 1.8.9 harness jar with OptiFine"),
}


def usage() -> str:
    width = max(len(name) for name in COMMANDS)
    lines = ["usage: python -m tools <command> [arguments]", "", "commands:"]
    lines += [f"  {name.ljust(width)}  {summary}" for name, (_, summary) in COMMANDS.items()]
    lines += ["", "Run `python -m tools <command> --help` for command arguments."]
    return "\n".join(lines)


def main(arguments: list[str]) -> int:
    if not arguments or arguments[0] in ("-h", "--help"):
        print(usage())
        return 0 if arguments else 2
    name, rest = arguments[0], arguments[1:]
    if name not in COMMANDS:
        print(f"error: no command {name}\n\n{usage()}", file=sys.stderr)
        return 2
    try:
        return importlib.import_module(COMMANDS[name][0]).main(rest) or 0
    except ToolError as error:
        print(f"error: {error}", file=sys.stderr)
        return 1


def reader_left(error: OSError) -> bool:
    return isinstance(error, BrokenPipeError) or (error.errno == errno.EINVAL and error.filename is None)


if __name__ == "__main__":
    sys.stdout.reconfigure(newline="\n")
    try:
        code = main(sys.argv[1:])
        sys.stdout.flush()
    except OSError as error:
        if not reader_left(error):
            raise
        os.dup2(os.open(os.devnull, os.O_WRONLY), sys.stdout.fileno())
        code = 1
    sys.exit(code)
