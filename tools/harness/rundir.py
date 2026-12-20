"""Game directory configuration helpers (options.txt, loader TOML, shader packs, mod state)."""

import argparse
import shutil
from pathlib import Path

from tools.harness import files

WORLD = "AlbedoTest"
QUIET_OPTIONS = {
    "onboardAccessibility": "false",
    "narrator": "0",
    "soundCategory_master": "0.0",
    "pauseOnLostFocus": "false",
    "tutorialStep": "none",
    "skipMultiplayerWarning": "true",
    "joinedFirstServer": "true",
    "fullscreen": "false",
}


def mod_config(run_dir: Path) -> Path:
    return run_dir / "config" / "albedo" / "config.json"


def key_value(line: str) -> str:
    if ":" not in line:
        raise ValueError(line)
    return line


def add_option_argument(parser: argparse.ArgumentParser, example: str) -> None:
    help_text = f"extra options.txt entry, e.g. {example}"
    parser.add_argument("--option", action="append", default=[], type=key_value, metavar="KEY:VALUE", help=help_text)


def parse_option_lines(lines: list[str]) -> dict[str, str]:
    return dict(line.split(":", 1) for line in lines if ":" in line)


def read_options(file: Path) -> dict[str, str]:
    return parse_option_lines(files.read_lines(file))


def write_options(file: Path, options: dict[str, str]) -> None:
    files.write_lines(file, (f"{key}:{value}" for key, value in options.items()))


def set_toml_key(file: Path, key: str, value: str) -> None:
    """Place `key = value` at the top of a TOML file (outside any table), replacing any prior entry."""
    kept = [line for line in files.read_lines(file) if line.split("=")[0].strip() != key]
    files.write_lines(file, [f"{key} = {value}", *kept], encoding="utf-8")


def copy_shader_pack(run_dir: Path, shader_pack: Path) -> None:
    copy = run_dir / "shaderpacks" / shader_pack.name
    copy.parent.mkdir(parents=True, exist_ok=True)
    # Replace directory packs cleanly so stale files from an earlier run do not linger.
    if copy.is_dir():
        shutil.rmtree(copy)
    if shader_pack.is_dir():
        shutil.copytree(shader_pack, copy)
    else:
        shutil.copy2(shader_pack, copy)


def write_shader_properties(run_dir: Path, filename: str, shader_pack: Path | None) -> None:
    lines = ["disableUpdateMessage=true", f"enableShaders={'true' if shader_pack else 'false'}"]
    if shader_pack:
        copy_shader_pack(run_dir, shader_pack)
        lines.append(f"shaderPack={shader_pack.name}")
    # Iris and Oculus parse their properties files as ISO-8859-1 without a BOM.
    files.write_lines(run_dir / "config" / filename, lines)


def write_iris_properties(run_dir: Path, shader_pack: Path | None) -> None:
    write_shader_properties(run_dir, "iris.properties", shader_pack)


def write_optifine_shaders(game_dir: Path, shader_pack: Path | None) -> None:
    if shader_pack:
        copy_shader_pack(game_dir, shader_pack)
    name = shader_pack.name if shader_pack else "OFF"
    files.write_lines(game_dir / "optionsshaders.txt", [f"shaderPack={name}"])


def reset_mod_state(run_dir: Path, config: Path | None = None) -> None:
    file = mod_config(run_dir)
    file.unlink(missing_ok=True)
    if config:
        file.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(config, file)
    shutil.rmtree(run_dir / "saves" / WORLD, ignore_errors=True)
