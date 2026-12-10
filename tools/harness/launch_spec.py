"""How a game starts without Gradle: the prepare of a node records the launch of each run task (LaunchSpec.java, launch-spec.gradle),
and each game of the node starts from that record with its own harness folder, game folder, heap and processor count."""

import json
import os
from dataclasses import dataclass
from pathlib import Path

from tools.harness import files, protocol
from tools.harness.launch import Launch
from tools.project import Target

# The JVM arguments that the record has from the prepare and that each game sets itself.
OWN_JVM_ARGUMENTS = ("-Djava.class.path=", protocol.JVM_PROPERTY, "-Xmx", "-Xms", "-XX:ActiveProcessorCount=")
# The first Java whose launcher reads an argument file (@file); Java 8 gets the class path in CLASSPATH instead.
FIRST_ARGUMENT_FILE_JAVA = 9
# The variables of the display and the session never come from the record, but from the hidden desktop (headless.game_environment).
SESSION_PREFIXES = ("DISPLAY", "WAYLAND_", "XDG_", "SWAYSOCK", "HYPRLAND_", "SDL_", "DBUS_")
# The variables of the shell that ran Gradle, which say nothing about the game.
SHELL_VARIABLES = ("PWD", "OLDPWD", "_")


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
    """The file that launch-spec.gradle names after the project path of the run task."""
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


def added_environment(spec: Spec, base: dict[str, str]) -> dict[str, str]:
    """The variables that the run task added to the environment of the prepare, such as MOD_CLASSES of Forge."""
    return {
        name: value
        for name, value in spec.environment.items()
        if base.get(name) != value and not name.startswith(SESSION_PREFIXES) and name not in SHELL_VARIABLES
    }


def quote(argument: str) -> str:
    """An argument in double quotes, which cmd.exe and the POSIX shell (headless.arguments_of) read alike."""
    if '"' in argument:
        raise ValueError(f"cannot quote {argument!r}")
    return f'"{argument}"'


def argument_file_line(argument: str) -> str:
    """An argument of a Java argument file, where a backslash escapes in quotes."""
    return '"' + argument.replace("\\", "\\\\").replace('"', '\\"') + '"'


def launch(spec: Spec, target: Target, harness: Path, run_dir: Path, heap: str, processors: int) -> Launch:
    """The game of the record, with the harness folder on the command line, where the harness finds each game by it."""
    jvm_args = [argument for argument in spec.jvm_args if not argument.startswith(OWN_JVM_ARGUMENTS)]
    own = [f"{protocol.JVM_PROPERTY}{harness}", f"-Xmx{heap}", f"-XX:ActiveProcessorCount={processors}"]
    # A path of the record that names the game folder of the prepare names the one of this game.
    args = [argument.replace(str(spec.cwd), str(run_dir)) for argument in spec.args]
    environment = added_environment(spec, dict(os.environ))
    class_path = os.pathsep.join(spec.class_path)
    if target.java >= FIRST_ARGUMENT_FILE_JAVA:
        argument_file = harness / "launch.args"
        rest = [*jvm_args, "-cp", class_path, spec.main, *args]
        files.write_lines(argument_file, [argument_file_line(argument) for argument in rest], encoding="utf-8")
        command = [spec.java, *own, f"@{argument_file}"]
    else:
        environment["CLASSPATH"] = class_path
        command = [spec.java, *own, *jvm_args, spec.main, *args]
    return Launch(" ".join(quote(argument) for argument in command), run_dir, harness / "game.log", tuple(environment.items()))
