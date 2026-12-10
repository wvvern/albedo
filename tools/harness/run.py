"""Runs a suite of the test harness in the dev game of each target on a hidden desktop and checks the result.

The default suite builds a test scene in a superflat world and takes screenshots of vanilla, each built-in profile, night with and
without fullbright, and the settings screen. Screenshots go to <out>/<target>/ with result.txt, which starts with PASS or FAIL and then
has each reason. The exit code is 1 when a target fails. tools/harness/verdict.py has what a run must show to pass.

Each target runs in its own game, and all targets run at the same time. With several suites, each suite of each target runs in its own
game, in the game folder runs/<suite> of the node. All of these games run at the same time, as many as the free memory and the
hardware threads hold.
The output of each goes to <out>/<suite>/<target>/.

    python -m tools harness fabric-26.3 forge-1.8.9
    python -m tools harness fabric-26.3 forge-1.8.9 --suite sky-sharp --out build/sky-sharp
    python -m tools harness all --suite shots chroma edges --out build/release
    python -m tools harness fabric-1.21.11 --compat sodium --extra scene-compat --out build/compat-sodium
    python -m tools harness fabric-26.3 --compat iris --shader-pack C:/temp/pack.zip --extra scene-compat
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
# The heap of each game, and the memory that it takes with its native memory (textures, LWJGL, the JIT); the free memory divided by
# this is the number of games that run at the same time.
GAME_HEAP = "3G"
GAME_BYTES = 4 * 1024**3
# The hardware threads for each game, which it also gets as its processor count (-XX:ActiveProcessorCount), so that its chunk builders
# and other pools fit its share.
THREADS_PER_GAME = 1.0
# The prepares that run at the same time, each in a Gradle daemon with the heap of org.gradle.jvmargs (6 GB in modern/gradle.properties)
# that later prepares reuse.
PREPARES = 2
GRADLE_BYTES = 6 * 1024**3


def run_target(target: Target, options: RunOptions, system: System, specs: Path, processors: int) -> bool:
    """Runs one target, writes its output folder and tells whether it passed."""

    def launch_of(harness: Path) -> Launch:
        devrun.prepare_run_dir(target, options)
        spec = launch_spec.read(launch_spec.spec_file(specs, target))
        return launch_spec.launch(spec, target, harness, options.run_dir(target), GAME_HEAP, processors)

    suites = options.suites(target)
    label = f"{target.name} {options.suite}"
    out = project.ROOT / options.out / target.name
    commands = script.compose(script.read_suites(suites), target)
    finished = session.run(label, options.harness_name(target), commands, launch_of, out, options.timeout, system)
    evidence = session.read_evidence(finished.harness, finished.launch.log, options.run_dir(target))
    failures = verdict.judge(evidence, devrun.expectations(target, options))
    result = "FAIL" if failures else "PASS"
    summary = [result, f"target: {target.name}", f"commands: {', '.join(f'{suite}.txt' for suite in suites)}", f"screenshots: {len(finished.images)}"]
    files.write_lines(out / "result.txt", summary + failures)
    # The next suite of the target starts a new harness folder, so the output folder keeps the log of a failed run.
    if failures and finished.launch.log.is_file():
        shutil.copy2(finished.launch.log, out)
    for line in [*failures, result]:
        say(label, line)
    return not failures


def run_job(target: Target, options: RunOptions, system: System, specs: Path, processors: int) -> bool:
    """Runs one suite of one target and tells whether it passed; an error fails only this run."""
    try:
        return run_target(target, options, system, specs, processors)
    except ToolError as error:
        say(f"{target.name} {options.suite}", f"FAIL: {error}")
        return False


def prepare(node: list[Target], options: RunOptions) -> Path | None:
    """Builds a node once for all of its games and records how each of its targets starts (launch_spec.py), or None when it fails."""
    first = node[0]
    name = f"{first.build_dir.name}-{first.node}"
    specs = session.HARNESS_ROOT / "launch" / name
    shutil.rmtree(specs, ignore_errors=True)
    # The record drops the harness folder of the prepare, and each game gets its own.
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
    """The targets of each node, which one Gradle run prepares together."""
    nodes: dict[tuple[bool, str], list[Target]] = {}
    for target in targets:
        nodes.setdefault((target.legacy, target.node), []).append(target)
    return list(nodes.values())


def longest_first(jobs: list[tuple[Target, RunOptions]]) -> list[tuple[Target, RunOptions]]:
    """The jobs with the longest suites first, so that the last game to end does not start last."""
    return sorted(jobs, key=lambda job: script.wait_ticks(script.read_suites(job[1].suites(job[0]))), reverse=True)


def game_slots(jobs: int, free_bytes: int, threads: int) -> int:
    return max(1, min(jobs, (free_bytes - PREPARES * GRADLE_BYTES) // GAME_BYTES, int(threads / THREADS_PER_GAME)))


def parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="python -m tools harness", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("targets", nargs="+", metavar="TARGET", help=f'for example fabric-26.3, or "{ALL}" for each target')
    parser.add_argument("--suite", nargs="+", default=[RunOptions.suite], help="the suites that run after the scene (default: %(default)s)")
    parser.add_argument("--extra", nargs="+", default=[], metavar="SUITE", help="more suites, between the scene and the suite")
    parser.add_argument("--out", type=Path, default=RunOptions.out, help="the output folder, from the repository root (default: %(default)s)")
    parser.add_argument("--timeout", type=int, default=RunOptions.timeout, metavar="SECONDS")
    parser.add_argument("--jobs", type=int, default=0, help="at most this many games at the same time (default: as many as the machine holds)")
    parser.add_argument(
        "--compat", default=RunOptions.compat, metavar="MOD", help="a dev-only renderer mod: sodium, embeddium, rubidium, iris or oculus"
    )
    parser.add_argument("--shader-pack", type=Path, help="a shader pack for --compat iris; without it, Iris has shaders off")
    parser.add_argument("--config", type=Path, help="a config.json that the game starts with in place of the default config")
    rundir.add_option_argument(parser, "useVbo:false")
    parser.add_argument("--gui-scale", type=int, default=RunOptions.gui_scale, help="0 is auto; 2 gives the settings screen room for the sky preview")
    parser.add_argument("--backend", choices=("opengl", "vulkan"), default=RunOptions.backend, help="the graphics backend of 26.2 and later")
    parser.add_argument("--vulkan-validation", action="store_true", help="the Vulkan validation layers of the game")
    parser.add_argument(
        "--loader",
        choices=[loader.value for loader in Loader],
        default=RunOptions.loader.value,
        help="for a fabric target: quilt runs the release jar of the node on Quilt Loader, quilt-dev runs the dev classes on it",
    )
    return parser


def options_of(parsed: argparse.Namespace) -> RunOptions:
    """The options of the first suite."""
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
    """Raises a ToolError for a suite with no file or for options that do not go together."""
    for suite in (*suites, *options.extra):
        script.suite_file(suite)
    if options.shader_pack and "iris" not in options.compat:
        raise ToolError("--shader-pack needs --compat iris")
    if options.loader.on_quilt and any(target.loader != "fabric" for target in targets):
        raise ToolError(f"--loader {options.loader} runs only fabric targets")


def parse(arguments: list[str]) -> tuple[list[Target], list[RunOptions], int]:
    """The targets, the options of each suite, and the most games at the same time."""
    parsed = parser().parse_args(arguments)
    options = options_of(parsed)
    targets = list(project.targets()) if parsed.targets == [ALL] else [project.find_target(name) for name in parsed.targets]
    check(targets, options, parsed.suite)
    jobs = parsed.jobs or len(targets) * len(parsed.suite)
    if len(parsed.suite) == 1:
        return targets, [options], jobs
    return targets, [dataclasses.replace(options, suite=suite, out=options.out / suite, own_folder=True) for suite in parsed.suite], jobs


def main(arguments: list[str]) -> int:
    # Only a real run needs psutil and the calls of the system, so the tests of parse run without them.
    import psutil

    from tools.harness import host, processes

    targets, runs, jobs = parse(arguments)
    system = host.system()
    processes.wait_for_tool(project.ROOT, "build")
    threads = psutil.cpu_count()
    slots = game_slots(jobs, psutil.virtual_memory().available, threads)
    processors = max(2, threads // slots)
    say("harness", f"{slots} games at the same time, {processors} processors each")
    failed: list[str] = []
    passed: list[tuple[Target, Future[bool]]] = []
    with ThreadPoolExecutor(max_workers=slots) as games, ThreadPoolExecutor(max_workers=PREPARES) as prepares:

        def start(node: list[Target]) -> None:
            """Prepares a node and then queues its games, while the games of the nodes before it already run."""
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
