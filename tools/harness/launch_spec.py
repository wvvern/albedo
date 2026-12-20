"""Build direct JVM launches from recorded Gradle run specs (LaunchSpec.java / launch-spec.gradle)."""

import json
import os
from collections.abc import Mapping
from dataclasses import dataclass
from pathlib import Path

from tools.harness import files, protocol
from tools.harness.launch import Launch
from tools.project import Target

# JVM flags recorded during prepare that each individual game launch overrides.
OWN_JVM_ARGUMENTS = ("-Djava.class.path=", protocol.JVM_PROPERTY, "-Xmx", "-Xms", "-XX:ActiveProcessorCount=")
# Java 9+ supports @argfile; Java 8 receives the long classpath via CLASSPATH instead.
FIRST_ARGUMENT_FILE_JAVA = 9
# Display/session variables always come from headless.game_environment, never from the prepare step.
SESSION_PREFIXES = ("DISPLAY", "WAYLAND_", "XDG_", "SWAYSOCK", "I3SOCK", "HYPRLAND_", "SDL_", "DBUS_", "MISE_", "__MISE_")
SHELL_VARIABLES = ("PWD", "OLDPWD", "_", "SHLVL")


@dataclass(frozen=True)
class Spec:
    java: str
    jvm_args: tuple[str, ...]
    class_path: tuple[str, ...]
    main: str
    args: tuple[str, ...]
    cwd: Path
    environment: dict[str, str]


def spec_file(folder: Path, target: Target) -> Path:
    return folder / f"{target.run_task.rsplit(':', 1)[0].replace(':', '_')}.json"


def read(file: Path) -> Spec:
    record = json.loads(file.read_text(encoding="utf-8"))
    return Spec(
        java=record["java"],
        jvm_args=tuple(record["jvm_args"]),
        class_path=tuple(record["class_path"]),
        main=record["main"],
        args=tuple(record["args"]),
        cwd=Path(record["cwd"]),
        environment=record["environment"],
    )


def added_environment(spec: Spec, base: Mapping[str, str]) -> dict[str, str]:
    """Extract env vars added by Gradle's run task (e.g. Forge MOD_CLASSES), excluding session/shell noise."""
    return {
        name: value
        for name, value in spec.environment.items()
        if base.get(name) != value and not name.startswith(SESSION_PREFIXES) and name not in SHELL_VARIABLES
    }


def argument_file_line(argument: str) -> str:
    return '"' + argument.replace("\\", "\\\\").replace('"', '\\"') + '"'


def launch(
    spec: Spec,
    target: Target,
    harness: Path,
    run_dir: Path,
    heap: str,
    processors: int,
    base_env: Mapping[str, str] | None = None,
) -> Launch:
    jvm_args = [argument for argument in spec.jvm_args if not argument.startswith(OWN_JVM_ARGUMENTS)]
    own = [
        f"-Dmenu.press={Path(__file__).with_name('press.py')}",
        f"{protocol.JVM_PROPERTY}{harness}",
        f"-Xmx{heap}",
        f"-XX:ActiveProcessorCount={processors}",
    ]
    args = [argument.replace(str(spec.cwd), str(run_dir)) for argument in spec.args]
    environment = added_environment(spec, os.environ if base_env is None else base_env)
    class_path = os.pathsep.join(spec.class_path)
    if target.java >= FIRST_ARGUMENT_FILE_JAVA:
        argument_file = harness / "launch.args"
        rest = [*jvm_args, "-cp", class_path, spec.main, *args]
        files.write_lines(argument_file, [argument_file_line(argument) for argument in rest], encoding="utf-8")
        command = (spec.java, *own, f"@{argument_file}")
    else:
        environment["CLASSPATH"] = class_path
        command = (spec.java, *own, *jvm_args, spec.main, *args)
    return Launch(command, run_dir, harness / "game.log", tuple(environment.items()))
