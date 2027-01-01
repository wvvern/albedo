import shutil
from pathlib import Path

from mod_tools.harness import files


def copy_shader_pack(run_dir: Path, shader_pack: Path) -> None:
    copy = run_dir / "shaderpacks" / shader_pack.name
    copy.parent.mkdir(parents=True, exist_ok=True)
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
    files.write_lines(run_dir / "config" / filename, lines)


def write_optifine_shaders(game_dir: Path, shader_pack: Path | None) -> None:
    if shader_pack:
        copy_shader_pack(game_dir, shader_pack)
    name = shader_pack.name if shader_pack else "OFF"
    files.write_lines(game_dir / "optionsshaders.txt", [f"shaderPack={name}"])
