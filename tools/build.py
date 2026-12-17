"""Build release jars for selected targets and collect them into one directory.

Up to JOBS nodes build concurrently (logging to build/logs/<node>.log when building
multiple nodes). Jars are copied only after every build succeeds. Arguments after "--"
are forwarded to Gradle.

    python -m tools build                                    all targets -> build/libs
    python -m tools build fabric-26.3 neoforge-26.3
    python -m tools build forge-1.8.9 --mod-version 1.2.0 --out dist -- --offline
    python -m tools build forge-1.8.9 --harness              harness jar -> build/harness-libs
"""

import argparse
import shutil
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from tools import gradle, project
from tools.project import Node, Target
from tools.report import ToolError, say

LIBS = Path("build/libs")
HARNESS_LIBS = Path("build/harness-libs")
LOGS = Path("build/logs")
# Each Gradle daemon uses the heap configured in modern/gradle.properties (6 GB).
JOBS = 8


def wait_for_harness() -> None:
    """Wait for any concurrent harness run in this checkout to avoid Loom cache races."""
    try:
        from tools.harness import processes
    except ImportError:
        # CI environments do not install psutil and never run the local harness.
        return
    processes.wait_for_tool(project.ROOT, "harness")


def build_node(node: Node, wanted: list[Target], mod_version: str | None, gradle_arguments: list[str], log: Path | None) -> str | None:
    say(node.name, ", ".join(target.loader for target in wanted))
    version = [f"-Pmod_version={mod_version}"] if mod_version else []
    try:
        gradle.run(node.build_dir, *version, *gradle_arguments, *(target.release_task for target in wanted), log=log)
    except ToolError as error:
        say(node.name, "FAIL")
        return str(error)
    say(node.name, "done")
    return None


def build(targets: set[Target], mod_version: str | None, out: Path, gradle_arguments: list[str], harness: bool = False) -> None:
    wait_for_harness()
    jar_version = mod_version or project.mod_version()
    work = [(node, wanted) for node in project.nodes() if (wanted := [t for t in node.targets if t in targets])]

    def run(node: Node, wanted: list[Target]) -> str | None:
        log = project.ROOT / LOGS / f"{node.name}.log" if len(work) > 1 else None
        harness_flags = ["-PharnessJar", *gradle.harness_cache(node.build_dir)] if harness else []
        return build_node(node, wanted, mod_version, [*harness_flags, *gradle_arguments], log)

    with ThreadPoolExecutor(max_workers=JOBS) as pool:
        failures = [reason for reason in pool.map(lambda item: run(*item), work) if reason]
    if failures:
        raise ToolError("\n".join(failures))
    out.mkdir(parents=True, exist_ok=True)
    for _, wanted in work:
        for target in wanted:
            # Remove older mod-version jars for the same target so stale artifacts do not accumulate.
            for stale in out.glob(target.jar_name("*")):
                stale.unlink()
            shutil.copy2(target.jar(jar_version, harness), out)
    for jar in sorted(out.glob(project.JAR_GLOB)):
        print(jar.name)


def main(arguments: list[str]) -> int:
    cut = arguments.index("--") if "--" in arguments else len(arguments)
    own, gradle_arguments = arguments[:cut], arguments[cut + 1 :]
    parser = argparse.ArgumentParser(prog="python -m tools build", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("targets", nargs="*", metavar="TARGET", help="targets to build (e.g. fabric-26.3); defaults to all")
    parser.add_argument("--mod-version", help="override mod_version from modern/gradle.properties")
    parser.add_argument("--harness", action="store_true", help="include test harness (-PharnessJar); never release these jars")
    parser.add_argument("--out", type=Path, help="output directory relative to repo root (default: build/libs or build/harness-libs)")
    options = parser.parse_args(own)
    targets = {project.find_target(name) for name in options.targets} or set(project.targets())
    # Keep harness jars separate from release jars checked by check-jar.
    out = options.out or (HARNESS_LIBS if options.harness else LIBS)
    build(targets, options.mod_version, project.ROOT / out, gradle_arguments, options.harness)
    return 0
