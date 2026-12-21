"""Run a legacy harness jar in a production Forge client (with or without OptiFine) on a headless display.

OptiFine patches obfuscated classes, so it requires a production launch rather than the MCP dev client.

Prerequisites:
1. Install Minecraft and Forge via the launcher (~/.minecraft) or warm the Gradle cache (essential-loom).
2. Place an OptiFine jar for the target version (e.g. HD U M6 pre2 for 1.8.9, HD U G5 for 1.12.2) in legacy/build/optifine/.
3. Build the harness jar: python -m tools build forge-1.8.9 --harness (or forge-1.12.2)

Variants run concurrently in legacy/build/optifine/game-<mc>-<variant>, writing outputs to <out>/<variant>/:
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
from tools.harness import files, protocol, rundir, script, session, verdict
from tools.harness.devrun import RunOptions
from tools.harness.launch import Launch
from tools.harness.prodrun import MINECRAFT, WORK, Installation, find_java_8, prepare_game_dir, production_client
from tools.harness.session import System
from tools.harness.verdict import Expectations
from tools.project import Target
from tools.report import ToolError, say

MINECRAFT_VERSIONS = ("1.8.9", "1.12.2")
VARIANTS = ("none", "default", "quake", "quake-ao", "quake-fancy")


@dataclass(frozen=True)
class OptiFineOptions:
    mc: str = MINECRAFT
    suite: str = RunOptions.suite
    out: Path = Path("build/compat-optifine")
    timeout: int = RunOptions.timeout
    mods: Path | None = None
    forge: Path | None = None
    shader_pack: Path | None = None
    dump_classes: bool = False
    option_lines: tuple[str, ...] = ()


def game_dir(variant: str, mods: Path | None, mc: str = MINECRAFT) -> Path:
    return WORK / f"game-{mc}-mods-{variant}" if mods else WORK / f"game-{mc}-{variant}"


def run_variant(variant: str, target: Target, release: Path, options: OptiFineOptions, java: Path, system: System) -> bool:
    installation = Installation.of_this_user(options.mc)
    game = game_dir(variant, options.mods, options.mc)

    def launch_of(harness: Path) -> Launch:
        prepare_game_dir(game, release, variant, options.mods, options.option_lines, options.mc, options.shader_pack)
        return production_client(java, installation, options.forge or installation.forge_jar(), game, harness, options.dump_classes)

    suites = [script.scene_of(target), options.suite]
    commands = script.compose(script.read_suites(suites), target)
    out = project.ROOT / options.out / variant
    finished = session.run(variant, f"optifine-{options.mc}-{variant}", commands, launch_of, out, options.timeout, system)
    # Essential writes screenshots asynchronously on its own thread; copy any non-empty late files over.
    for late in (finished.harness / "screenshots").glob("*.png"):
        if late.stat().st_size > 0:
            shutil.copy2(late, out)
    harness_log = finished.harness / protocol.LOG
    for log in (finished.launch.log, harness_log):
        if log.is_file():
            shutil.copy2(log, out)
    evidence = session.read_evidence(finished.harness, finished.launch.log, game, finished.hung)
    has_optifine = variant != "none" or options.mods is not None
    shader_expected = bool(options.shader_pack) and has_optifine
    failures = verdict.judge(
        evidence,
        Expectations(hooks=(), renderer_mod=has_optifine, shader_pack=shader_expected, repaints=verdict.expects_repaint(suites)),
    )
    result = "FAIL" if failures else "PASS"
    summary = [
        result,
        f"target: {target.name} ({variant})",
        f"commands: {', '.join(f'{suite}.txt' for suite in suites)}",
        f"screenshots: {len(finished.images)}",
    ]
    files.write_lines(out / "result.txt", summary + failures)
    for line in [*failures, result]:
        say(variant, line)
    return not failures


def run_job(variant: str, target: Target, release: Path, options: OptiFineOptions, java: Path, system: System) -> bool:
    try:
        return run_variant(variant, target, release, options, java, system)
    except ToolError as error:
        say(variant, f"FAIL: {error}")
        return False


def parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="python -m tools optifine", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--mc", choices=MINECRAFT_VERSIONS, default=OptiFineOptions.mc, help="legacy Minecraft version (default: %(default)s)")
    parser.add_argument("--variants", nargs="+", choices=VARIANTS, default=VARIANTS, metavar="VARIANT")
    parser.add_argument("--suite", default=OptiFineOptions.suite, help="suite in tools/harness/suites (default: %(default)s)")
    parser.add_argument("--out", type=Path, default=OptiFineOptions.out, help="output directory relative to repo root")
    parser.add_argument("--java", type=Path, help="path to Java 8 binary (auto-detected by default)")
    parser.add_argument("--mods", type=Path, help="directory of extra jars; use --variants none if it includes OptiFine")
    parser.add_argument("--forge", type=Path, help="override installed Forge universal jar")
    parser.add_argument("--shader-pack", type=Path, help="shader pack for OptiFine (shaders stay off without it)")
    parser.add_argument("--dump-classes", action="store_true", help="dump transformed classes to CLASSLOADER_TEMP")
    parser.add_argument("--timeout", type=int, default=OptiFineOptions.timeout, metavar="SECONDS")
    rundir.add_option_argument(parser, "useVbo:true")
    return parser


def options_of(parsed: argparse.Namespace) -> OptiFineOptions:
    return OptiFineOptions(
        mc=parsed.mc,
        suite=parsed.suite,
        out=parsed.out,
        timeout=parsed.timeout,
        mods=parsed.mods,
        forge=parsed.forge,
        shader_pack=parsed.shader_pack.resolve() if parsed.shader_pack else None,
        dump_classes=parsed.dump_classes,
        option_lines=tuple(parsed.option),
    )


def check(variants: list[str] | tuple[str, ...], options: OptiFineOptions) -> None:
    script.suite_file(options.suite)
    if options.shader_pack and list(variants) == ["none"] and options.mods is None:
        raise ToolError("--shader-pack needs OptiFine (use a variant other than none, or pass --mods)")


def parse(arguments: list[str]) -> tuple[list[str], OptiFineOptions, Path | None]:
    parsed = parser().parse_args(arguments)
    options = options_of(parsed)
    variants = list(parsed.variants)
    check(variants, options)
    return variants, options, parsed.java


def main(arguments: list[str]) -> int:
    from tools.harness import linux

    variants, options, java_override = parse(arguments)
    system = linux.Linux()
    java = java_override or find_java_8()
    target = project.find_target(f"forge-{options.mc}")
    release = target.jar(project.mod_version(), harness=True)
    if not release.is_file():
        raise ToolError(f"no {release.name}; run: python -m tools build {target.name} --harness")
    with ThreadPoolExecutor(max_workers=len(variants)) as pool:
        passed = list(pool.map(lambda variant: run_job(variant, target, release, options, java, system), variants))
    failed = [variant for variant, ok in zip(variants, passed, strict=True) if not ok]
    if failed:
        print(f"FAIL: {', '.join(failed)}")
    return 1 if failed else 0
