"""Run a legacy harness jar in a production Forge client (with or without OptiFine) on a headless display."""

import argparse
import shutil
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path

from mod_tools.config import ModConfig
from mod_tools.harness import files, protocol, rundir, script, session, verdict
from mod_tools.harness.devrun import RunOptions
from mod_tools.harness.launch import Launch
from mod_tools.harness.session import System
from mod_tools.harness.verdict import Expectations
from mod_tools.project import Project, Target
from mod_tools.report import ToolError, say

from tools.config import expects_repaint
from tools.harness.prodrun import MINECRAFT, Installation, find_java_8, prepare_game_dir, production_client

MINECRAFT_VERSIONS = ("1.8.9", "1.12.2")
VARIANTS = ("none", "default", "quake", "quake-ao", "quake-fancy")


@dataclass(frozen=True)
class OptiFineOptions:
    mc: str = MINECRAFT
    suite: str = "shots"
    out: Path = Path("build/compat-optifine")
    timeout: int = RunOptions.timeout
    mods: Path | None = None
    forge: Path | None = None
    shader_pack: Path | None = None
    dump_classes: bool = False
    option_lines: tuple[str, ...] = ()


def game_dir(work: Path, variant: str, mods: Path | None, mc: str = MINECRAFT) -> Path:
    return work / f"game-{mc}-mods-{variant}" if mods else work / f"game-{mc}-{variant}"


def run_variant(
    proj: Project,
    config: ModConfig,
    root: Path,
    work: Path,
    variant: str,
    target: Target,
    release: Path,
    options: OptiFineOptions,
    java: Path,
    system: System,
) -> bool:
    assert config.harness is not None
    installation = Installation.of_this_user(options.mc)
    game = game_dir(work, variant, options.mods, options.mc)

    def launch_of(harness: Path) -> Launch:
        prepare_game_dir(work, game, release, variant, options.mods, options.option_lines, options.mc, options.shader_pack)
        return production_client(java, installation, options.forge or installation.forge_jar(), game, harness, options.dump_classes)

    suites_dir = config.suites_path()
    suite_path = script.suite_file(suites_dir, options.suite)
    commands = script.commands_of([suite_path], target, suites_dir, config.harness)
    out = proj.root / options.out / variant
    finished = session.run(root, variant, f"optifine-{options.mc}-{variant}", commands, launch_of, out, options.timeout, system)
    for late in (finished.harness / "screenshots").glob("*.png"):
        if late.stat().st_size > 0:
            shutil.copy2(late, out)
    for log in (finished.launch.log, finished.harness / protocol.LOG):
        if log.is_file():
            shutil.copy2(log, out)
    evidence = session.read_evidence(finished.harness, finished.launch.log, game, proj.mod_id, finished.hung)
    has_optifine = variant != "none" or options.mods is not None
    shader_expected = bool(options.shader_pack) and has_optifine
    expected = Expectations(
        hooks=(),
        extra={"renderer_mod": has_optifine, "shader_pack": shader_expected, "repaints": expects_repaint([options.suite])},
    )
    failures = verdict.judge(evidence, expected, proj, config, config.harness)
    result = "FAIL" if failures else "PASS"
    summary = [result, f"target: {target.name} ({variant})", f"commands: {suite_path.name}", f"screenshots: {len(finished.images)}"]
    files.write_lines(out / "result.txt", summary + failures)
    for line in [*failures, result]:
        say(variant, line)
    return not failures


def run_job(
    proj: Project,
    config: ModConfig,
    root: Path,
    work: Path,
    variant: str,
    target: Target,
    release: Path,
    options: OptiFineOptions,
    java: Path,
    system: System,
) -> bool:
    try:
        return run_variant(proj, config, root, work, variant, target, release, options, java, system)
    except ToolError as error:
        say(variant, f"FAIL: {error}")
        return False


def parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(prog="python -m tools optifine", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--mc", choices=MINECRAFT_VERSIONS, default=OptiFineOptions.mc, help="legacy Minecraft version (default: %(default)s)")
    p.add_argument("--variants", nargs="+", choices=VARIANTS, default=VARIANTS, metavar="VARIANT")
    p.add_argument("--suite", default=OptiFineOptions.suite, help="suite in tools/harness/suites (default: %(default)s)")
    p.add_argument("--out", type=Path, default=OptiFineOptions.out, help="output directory relative to repo root")
    p.add_argument("--java", type=Path, help="path to Java 8 binary (auto-detected by default)")
    p.add_argument("--mods", type=Path, help="directory of extra jars; use --variants none if it includes OptiFine")
    p.add_argument("--forge", type=Path, help="override installed Forge universal jar")
    p.add_argument("--shader-pack", type=Path, help="shader pack for OptiFine (shaders stay off without it)")
    p.add_argument("--dump-classes", action="store_true", help="dump transformed classes to CLASSLOADER_TEMP")
    p.add_argument("--timeout", type=int, default=OptiFineOptions.timeout, metavar="SECONDS")
    rundir.add_option_argument(p, "useVbo:true")
    return p


def parse(arguments: list[str], config: ModConfig) -> tuple[list[str], OptiFineOptions, Path | None]:
    parsed = parser().parse_args(arguments)
    options = OptiFineOptions(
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
    variants = list(parsed.variants)
    script.suite_file(config.suites_path(), options.suite)
    if options.shader_pack and variants == ["none"] and options.mods is None:
        raise ToolError("--shader-pack needs OptiFine (use a variant other than none, or pass --mods)")
    return variants, options, parsed.java


def main(arguments: list[str], proj: Project, config: ModConfig) -> int:
    from mod_tools.harness import linux

    variants, options, java_override = parse(arguments, config)
    root = session.harness_root(proj.root, proj.mod_id)
    work = proj.legacy / "build" / "optifine"
    system = linux.Linux(root)
    java = java_override or find_java_8()
    target = proj.find_target(f"forge-{options.mc}")
    release = target.jar(proj.mod_version(), harness=True)
    if not release.is_file():
        raise ToolError(f"no {release.name}; run: python -m tools build {target.name} --harness")
    with ThreadPoolExecutor(max_workers=len(variants)) as pool:
        passed = list(pool.map(lambda v: run_job(proj, config, root, work, v, target, release, options, java, system), variants))
    failed = [variant for variant, ok in zip(variants, passed, strict=True) if not ok]
    if failed:
        print(f"FAIL: {', '.join(failed)}")
    return 1 if failed else 0
