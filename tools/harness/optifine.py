"""Run the 1.8.9 harness jar in a production Forge client (with or without OptiFine) on a headless display.

OptiFine patches obfuscated classes, so it requires a production launch rather than the MCP dev client.

Prerequisites:
1. Install Minecraft 1.8.9 and Forge 1.8.9 via the launcher (~/.minecraft).
2. Place an OptiFine 1.8.9 jar (e.g. HD U M6 pre2) in legacy/build/optifine/.
3. Build the harness jar: python -m tools build forge-1.8.9 --harness

Variants run concurrently in legacy/build/optifine/game-<variant>, writing outputs to <out>/<variant>/:
  none         vanilla Forge without OptiFine
  default      OptiFine default settings
  quake        Fast Render, smooth lighting off, Custom Colors, fancy Connected/Natural Textures, Fast graphics
  quake-ao     quake with smooth lighting on
  quake-fancy  quake with Fancy graphics
"""

import argparse
import shutil
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path

from tools import project
from tools.harness import files, protocol, rundir, script, session
from tools.harness.devrun import RunOptions
from tools.harness.launch import Launch
from tools.harness.prodrun import MINECRAFT, WORK, Installation, find_java_8, prepare_game_dir, production_client
from tools.harness.session import System
from tools.project import Target
from tools.report import ToolError, say

VARIANTS = ("none", "default", "quake", "quake-ao", "quake-fancy")


@dataclass(frozen=True)
class OptiFineOptions:
    suite: str = RunOptions.suite
    out: Path = Path("build/compat-optifine")
    timeout: int = RunOptions.timeout
    mods: Path | None = None
    forge: Path | None = None
    dump_classes: bool = False
    option_lines: tuple[str, ...] = ()


def game_dir(variant: str, mods: Path | None) -> Path:
    return WORK / f"game-mods-{variant}" if mods else WORK / f"game-{variant}"


def run_variant(variant: str, target: Target, release: Path, options: OptiFineOptions, java: Path, system: System) -> bool:
    installation = Installation.of_this_user()
    game = game_dir(variant, options.mods)

    def launch_of(harness: Path) -> Launch:
        prepare_game_dir(game, release, variant, options.mods, options.option_lines)
        return production_client(java, installation, options.forge or installation.forge_jar(), game, harness, options.dump_classes)

    commands = script.compose(script.read_suites([script.scene_of(target), options.suite]), target)
    out = project.ROOT / options.out / variant
    finished = session.run(variant, f"optifine-{MINECRAFT}-{variant}", commands, launch_of, out, options.timeout, system)
    # Essential writes screenshots asynchronously on its own thread; copy any non-empty late files over.
    for late in (finished.harness / "screenshots").glob("*.png"):
        if late.stat().st_size > 0:
            shutil.copy2(late, out)
    harness_log = finished.harness / protocol.LOG
    for log in (finished.launch.log, harness_log):
        if log.is_file():
            shutil.copy2(log, out)
    errors = protocol.errors(files.read_lines(harness_log))
    for error in errors:
        say(variant, error)
    return not errors


def run_job(variant: str, target: Target, release: Path, options: OptiFineOptions, java: Path, system: System) -> bool:
    try:
        return run_variant(variant, target, release, options, java, system)
    except ToolError as error:
        say(variant, f"FAIL: {error}")
        return False


def parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="python -m tools optifine", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--variants", nargs="+", choices=VARIANTS, default=VARIANTS, metavar="VARIANT")
    parser.add_argument("--suite", default=OptiFineOptions.suite, help="suite in tools/harness/suites (default: %(default)s)")
    parser.add_argument("--out", type=Path, default=OptiFineOptions.out, help="output directory relative to repo root")
    parser.add_argument("--java", type=Path, help="path to Java 8 binary (auto-detected by default)")
    parser.add_argument("--mods", type=Path, help="directory of extra jars; use --variants none if it includes OptiFine")
    parser.add_argument("--forge", type=Path, help="override installed Forge 1.8.9 universal jar")
    parser.add_argument("--dump-classes", action="store_true", help="dump transformed classes to CLASSLOADER_TEMP")
    parser.add_argument("--timeout", type=int, default=OptiFineOptions.timeout, metavar="SECONDS")
    rundir.add_option_argument(parser, "useVbo:true")
    return parser


def options_of(parsed: argparse.Namespace) -> OptiFineOptions:
    return OptiFineOptions(
        suite=parsed.suite,
        out=parsed.out,
        timeout=parsed.timeout,
        mods=parsed.mods,
        forge=parsed.forge,
        dump_classes=parsed.dump_classes,
        option_lines=tuple(parsed.option),
    )


def main(arguments: list[str]) -> int:
    from tools.harness import linux

    parsed = parser().parse_args(arguments)
    options = options_of(parsed)
    system = linux.Linux()
    java = parsed.java or find_java_8()
    target = project.find_target(f"forge-{MINECRAFT}")
    release = target.jar(project.mod_version(), harness=True)
    if not release.is_file():
        raise ToolError(f"no {release.name}; run: python -m tools build {target.name} --harness")
    with ThreadPoolExecutor(max_workers=len(parsed.variants)) as pool:
        passed = list(pool.map(lambda variant: run_job(variant, target, release, options, java, system), parsed.variants))
    failed = [variant for variant, ok in zip(parsed.variants, passed, strict=True) if not ok]
    if failed:
        print(f"FAIL: {', '.join(failed)}")
    return 1 if failed else 0
