"""Run harness test suites on target dev clients using isolated headless displays.

Screenshots and result.txt go to <out>/<target>/ (or <out>/<suite>/<target>/ when
multiple suites are specified). Exits 1 if any target fails.

    python -m tools harness fabric-26.3 forge-1.8.9
    python -m tools harness fabric-26.3 forge-1.8.9 --suite sky-sharp --out build/sky-sharp
    python -m tools harness all --suite shots chroma edges --out build/release
    python -m tools harness fabric-1.21.11 --compat sodium --extra scene-compat --out build/compat-sodium
    python -m tools harness fabric-26.3 --compat iris --shader-pack /tmp/pack.zip --extra scene-compat
    python -m tools harness fabric-26.3 --backend vulkan --out build/vulkan
    python -m tools harness all
"""

import argparse
import dataclasses
import shutil
from concurrent.futures import Future, ThreadPoolExecutor
from pathlib import Path

from tools import gradle, project
from tools.harness import devrun, files, launch_spec, rundir, script, session, verdict
from tools.harness.devrun import RunOptions
from tools.harness.launch import Launch
from tools.harness.session import System
from tools.harness.verdict import Loader
from tools.project import Target
from tools.report import ToolError, say

ALL = "all"
# Per-game JVM heap and estimated total footprint (heap + native textures/LWJGL/JIT) used for concurrency sizing.
GAME_HEAP = "3G"
GAME_BYTES = 4 * 1024**3
THREADS_PER_GAME = 1.0
# Concurrent Gradle prepare daemons (6 GB heap each in modern/gradle.properties).
PREPARES = 2
GRADLE_BYTES = 6 * 1024**3


def run_target(target: Target, options: RunOptions, system: System, specs: Path, processors: int) -> bool:
    def launch_of(harness: Path) -> Launch:
        devrun.prepare_run_dir(target, options)
        spec = launch_spec.read(launch_spec.spec_file(specs, target))
        return launch_spec.launch(spec, target, harness, options.run_dir(target), GAME_HEAP, processors)

    suites = options.suites(target)
    label = f"{target.name} {options.suite}"
    out = project.ROOT / options.out / target.name
    commands = script.compose(script.read_suites(suites), target)
    finished = session.run(label, options.harness_name(target), commands, launch_of, out, options.timeout, system)
    evidence = session.read_evidence(finished.harness, finished.launch.log, options.run_dir(target), finished.hung)
    failures = verdict.judge(evidence, devrun.expectations(target, options))
    result = "FAIL" if failures else "PASS"
    summary = [result, f"target: {target.name}", f"commands: {', '.join(f'{suite}.txt' for suite in suites)}", f"screenshots: {len(finished.images)}"]
    files.write_lines(out / "result.txt", summary + failures)
    # Preserve game.log on failure before a later run recreates the harness directory.
    if failures and finished.launch.log.is_file():
        shutil.copy2(finished.launch.log, out)
    for line in [*failures, result]:
        say(label, line)
    return not failures


def run_job(target: Target, options: RunOptions, system: System, specs: Path, processors: int) -> bool:
    try:
        return run_target(target, options, system, specs, processors)
    except ToolError as error:
        say(f"{target.name} {options.suite}", f"FAIL: {error}")
        return False


def prepare(node: list[Target], options: RunOptions) -> Path | None:
    """Build a node once and record its launch specs via -PharnessLaunch, or return None on failure."""
    first = node[0]
    name = f"{first.build_dir.name}-{first.node}"
    specs = session.HARNESS_ROOT / "launch" / name
    shutil.rmtree(specs, ignore_errors=True)
    properties = {**devrun.gradle_properties(first, session.HARNESS_ROOT / "prepare", options), "harnessLaunch": str(specs)}
    log = session.HARNESS_ROOT / f"{name}-prepare.log"
    try:
        gradle.run(
            first.build_dir,
            *gradle.harness_cache(first.build_dir),
            *gradle.property_flags(properties),
            *(target.run_task for target in node),
            log=log,
        )
    except ToolError as error:
        say(f"{first.node} prepare", f"FAIL: {error}")
        return None
    return specs


def nodes_of(targets: list[Target]) -> list[list[Target]]:
    nodes: dict[tuple[bool, str], list[Target]] = {}
    for target in targets:
        nodes.setdefault((target.legacy, target.node), []).append(target)
    return list(nodes.values())


def longest_first(jobs: list[tuple[Target, RunOptions]]) -> list[tuple[Target, RunOptions]]:
    return sorted(jobs, key=lambda job: script.wait_ticks(script.read_suites(job[1].suites(job[0]))), reverse=True)


def game_slots(jobs: int, free_bytes: int, threads: int) -> int:
    return max(1, min(jobs, (free_bytes - PREPARES * GRADLE_BYTES) // GAME_BYTES, int(threads / THREADS_PER_GAME)))


def parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="python -m tools harness", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("targets", nargs="+", metavar="TARGET", help=f'targets (e.g. fabric-26.3), or "{ALL}"')
    parser.add_argument("--suite", nargs="+", default=[RunOptions.suite], help="suites to run after the scene (default: %(default)s)")
    parser.add_argument("--extra", nargs="+", default=[], metavar="SUITE", help="extra suites inserted between scene and suite")
    parser.add_argument("--out", type=Path, default=RunOptions.out, help="output directory relative to repo root (default: %(default)s)")
    parser.add_argument("--timeout", type=int, default=RunOptions.timeout, metavar="SECONDS")
    parser.add_argument("--jobs", type=int, default=0, help="max concurrent games (default: auto-sized from RAM and CPUs)")
    parser.add_argument(
        "--compat", default=RunOptions.compat, metavar="MOD", help="dev-only renderer mod (sodium, embeddium, rubidium, iris, oculus)"
    )
    parser.add_argument("--shader-pack", type=Path, help="shader pack for --compat iris or oculus (shaders stay off without it)")
    parser.add_argument("--config", type=Path, help="custom config.json to seed instead of defaults")
    rundir.add_option_argument(parser, "useVbo:false")
    parser.add_argument("--gui-scale", type=int, default=RunOptions.gui_scale, help="0 is auto; 2 leaves room for the sky preview")
    parser.add_argument("--backend", choices=("opengl", "vulkan"), default=RunOptions.backend, help="graphics backend for 26.2+")
    parser.add_argument("--vulkan-validation", action="store_true", help="enable Vulkan validation layers")
    parser.add_argument(
        "--loader",
        choices=[loader.value for loader in Loader],
        default=RunOptions.loader.value,
        help="fabric target loader: quilt runs the release jar on Quilt Loader; quilt-dev runs dev classes",
    )
    return parser


def options_of(parsed: argparse.Namespace) -> RunOptions:
    return RunOptions(
        suite=parsed.suite[0],
        extra=tuple(parsed.extra),
        out=parsed.out,
        timeout=parsed.timeout,
        compat=parsed.compat,
        shader_pack=parsed.shader_pack.resolve() if parsed.shader_pack else None,
        config=parsed.config.resolve() if parsed.config else None,
        option_lines=tuple(parsed.option),
        gui_scale=parsed.gui_scale,
        backend=parsed.backend,
        vulkan_validation=parsed.vulkan_validation,
        loader=Loader(parsed.loader),
    )


def check(targets: list[Target], options: RunOptions, suites: list[str]) -> None:
    for suite in (*suites, *options.extra):
        script.suite_file(suite)
    compat_mods = {mod.strip().lower() for mod in options.compat.split(",")}
    if options.shader_pack and not (compat_mods & set(devrun.SHADER_MODS)):
        raise ToolError("--shader-pack needs --compat iris or oculus")
    if options.loader.on_quilt and any(target.loader != "fabric" for target in targets):
        raise ToolError(f"--loader {options.loader} runs only fabric targets")


def parse(arguments: list[str]) -> tuple[list[Target], list[RunOptions], int]:
    parsed = parser().parse_args(arguments)
    options = options_of(parsed)
    targets = list(project.targets()) if parsed.targets == [ALL] else [project.find_target(name) for name in parsed.targets]
    check(targets, options, parsed.suite)
    jobs = parsed.jobs or len(targets) * len(parsed.suite)
    if len(parsed.suite) == 1:
        return targets, [options], jobs
    return targets, [dataclasses.replace(options, suite=suite, out=options.out / suite, own_folder=True) for suite in parsed.suite], jobs


def main(arguments: list[str]) -> int:
    # Delay psutil and Linux imports so CLI parsing and unit tests run in stdlib-only CI environments.
    import psutil

    from tools.harness import linux, processes

    targets, runs, jobs = parse(arguments)
    system = linux.Linux()
    processes.wait_for_tool(project.ROOT, "build")
    threads = psutil.cpu_count()
    slots = game_slots(jobs, psutil.virtual_memory().available, threads)
    processors = max(2, threads // slots)
    say("harness", f"{slots} games at the same time, {processors} processors each")
    failed: list[str] = []
    passed: list[tuple[Target, Future[bool]]] = []
    with ThreadPoolExecutor(max_workers=slots) as games, ThreadPoolExecutor(max_workers=PREPARES) as prepares:

        def start(node: list[Target]) -> None:
            specs = prepare(node, runs[0])
            if specs is None:
                failed.extend(target.name for target in node)
                return
            for target, options in longest_first([(target, options) for options in runs for target in node]):
                passed.append((target, games.submit(run_job, target, options, system, specs, processors)))

        for done in [prepares.submit(start, node) for node in nodes_of(targets)]:
            done.result()
        failed += [target.name for target, future in passed if not future.result()]
    failed = list(dict.fromkeys(failed))
    if failed:
        print(f"FAIL: {', '.join(failed)}")
    return 1 if failed else 0
