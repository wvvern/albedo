"""Dev-client run directory setup, Gradle properties, and verdict expectations."""

import shutil
from dataclasses import dataclass
from pathlib import Path

from tools import project
from tools.harness import protocol, rundir, script, verdict
from tools.harness.verdict import Expectations, Loader
from tools.project import Target

# First Minecraft version supporting explicit graphics backend selection (OpenGL / Vulkan).
FIRST_BACKEND_CHOICE = "26.2"
SHADER_MODS = ("iris", "oculus")


@dataclass(frozen=True)
class RunOptions:
    suite: str = "shots"
    extra: tuple[str, ...] = ()
    out: Path = Path("build/screenshots")
    timeout: int = 600
    compat: str = ""
    shader_pack: Path | None = None
    config: Path | None = None
    option_lines: tuple[str, ...] = ()
    gui_scale: int = 0
    backend: str = ""
    vulkan_validation: bool = False
    loader: Loader = Loader.FABRIC
    # When running multiple suites concurrently, isolate each suite in runs/<suite>.
    own_folder: bool = False

    def shader_mod(self, target: Target) -> str | None:
        if target.legacy:
            return None
        mods = {mod.strip().lower() for mod in self.compat.split(",")}
        return next((mod for mod in SHADER_MODS if mod in mods), None)

    def iris(self, target: Target) -> bool:
        return self.shader_mod(target) == "iris"

    def forced_backend(self, target: Target) -> str:
        return self.backend if not target.legacy and target.at_least(FIRST_BACKEND_CHOICE) else ""

    def suites(self, target: Target) -> list[str]:
        return [script.scene_of(target), *self.extra, self.suite]

    def run_dir(self, target: Target) -> Path:
        return target.project_dir / "runs" / self.suite if self.own_folder else target.run_dir

    def harness_name(self, target: Target) -> str:
        return f"{target.name}-{self.suite}" if self.own_folder else target.name


def loader_config(target: Target, renderer_mod: bool) -> dict[str, tuple[str, str]]:
    if target.legacy or target.loader == "fabric":
        return {}
    # Forge/NeoForge early loading window fails under headless sway; let the game create its own window.
    config = {"fml.toml": ("earlyWindowControl", "false")}
    if target.loader == "neoforge":
        # Sodium 0.8.14 casts a texture wrapped by NeoForge's Blaze3D validation layer.
        config["neoforge-client.toml"] = ("enableB3DValidationLayer", "false" if renderer_mod else "true")
    return config


def prepare_run_dir(target: Target, options: RunOptions) -> None:
    run_dir = options.run_dir(target)
    game_options = rundir.QUIET_OPTIONS | {"guiScale": str(options.gui_scale)} | rundir.parse_option_lines(list(options.option_lines))
    rundir.write_options(run_dir / "options.txt", game_options)
    # Remove any release jar left by a previous Quilt run so it does not collide with dev classes.
    for jar in (run_dir / "mods").glob(project.JAR_GLOB):
        jar.unlink()
    if options.loader.release_jar:
        (run_dir / "mods").mkdir(parents=True, exist_ok=True)
        shutil.copy2(target.jar(project.mod_version(), harness=True), run_dir / "mods")
    for file, (key, value) in loader_config(target, bool(options.compat)).items():
        rundir.set_toml_key(run_dir / "config" / file, key, value)
    shader_mod = options.shader_mod(target)
    if shader_mod:
        rundir.write_shader_properties(run_dir, f"{shader_mod}.properties", options.shader_pack)
    rundir.reset_mod_state(run_dir, options.config)


def gradle_properties(target: Target, harness: Path, options: RunOptions) -> dict[str, str | bool]:
    return {
        "harness": str(harness),
        "compat": options.compat,
        "backend": options.forced_backend(target),
        "vulkanValidation": options.vulkan_validation,
        "quilt": options.loader.on_quilt,
        "quiltJar": options.loader.release_jar,
        "harness_window": protocol.WINDOW_PROPERTY,
    }


def expectations(target: Target, options: RunOptions) -> Expectations:
    suites = options.suites(target)
    return Expectations(
        hooks=verdict.required_hooks(target, bool(options.compat), suites),
        backend=options.forced_backend(target),
        loader=options.loader,
        renderer_mod=bool(options.compat),
        shader_pack=bool(options.shader_pack) and options.shader_mod(target) is not None,
        repaints=verdict.expects_repaint(suites),
    )
