import argparse
import re
from collections.abc import Iterable, Iterator
from pathlib import Path
from typing import Any

from mod_tools import project
from mod_tools.config import HarnessConfig, ModConfig, ResultCheck, Rule
from mod_tools.harness import script
from mod_tools.harness.devrun import RunOptions
from mod_tools.harness.verdict import Evidence, Expectations
from mod_tools.jar_check import Subject, mixin_config
from mod_tools.lint import NODE_PROPERTIES, Tree
from mod_tools.project import Project, Target
from mod_tools.report import Problem, ToolError

from tools import shaders

ROOT = Path(__file__).resolve().parent.parent
FIRST_UNOBFUSCATED = "26.1"
SHADER_MODS = ("iris", "oculus")
REPAINTED = re.compile(r"Repainted [1-9]\d* textures")
RELOAD_REASON = re.compile(r"textures could not be repainted|resource packs exceed texture cache limit|failed to upload repainted textures to GPU")
LEGACY_HOOKS = ("afterSolid", "beforeClouds", "tint", "shade", "reloadStep", "textureUpload", "mouseGrab")
MODERN_HOOKS = ("afterSolid", "tint", "fullbright", "shadow", "skyPass", "mouseGrab")
RENDERER_MOD_HOOKS = ("fullbright", "shadow", "skyPass", "sodiumTint", "mouseGrab")
SUITE_HOOKS = {
    "bits": ("particleTint",),
    "name-tags": ("nameTags",),
    "player-layers": ("headSlot",),
    "sky-sharp": ("skyScaled",),
    "teams": ("teamSkin", "teamArmor", "teamDye"),
}
NO_REPAINT_SUITES = frozenset({"mod-list"})
RESULTS = (
    ResultCheck("skycompare", re.compile(r"^skycompare .*: same$"), "results with 'same'"),
    ResultCheck("framechanged", re.compile(r"^framechanged "), "results"),
    ResultCheck("color", re.compile(r"^color "), "results"),
)


def iris_runtime_libs(tree: Tree, _proj: Project, _config: ModConfig) -> Iterator[Problem]:
    for file in tree.matching(NODE_PROPERTIES):
        node = Path(file).parent.name
        if project.version_key(node) >= project.version_key(FIRST_UNOBFUSCATED):
            continue
        properties = project.parse_properties(tree.text(file))
        if properties.get("iris_fabric") and not properties.get("iris_libs_fabric"):
            yield Problem(file, "remapped node with iris_fabric requires iris_libs_fabric")


def forge_mixins(subject: Subject) -> Iterator[str]:
    if subject.target.legacy:
        return
    config = "albedo.forge.mixins.json"
    if subject.target.loader == "forge" and not subject.target.at_least("1.19"):
        yield from mixin_config(subject, config, "dev/albedo/forge/mixin/")
        if config in subject.jar.names and config not in subject.jar.manifest.get("MixinConfigs", ""):
            yield f"manifest does not list {config} in MixinConfigs"
    elif config in subject.jar.names:
        yield f"jar has {config}, which only Forge below 1.19 needs"


def wither_of_1_12(line: str) -> str:
    return line.replace("WitherBoss", "Wither").replace("#EC00B8", "#7B00EC")


def without_elytra(line: str) -> str | None:
    return None if "elytra" in line else line


def old_grass_name(line: str) -> str:
    return re.sub(r"\bshort_grass\b", "grass", line)


def old_replaceitem(line: str) -> str:
    return re.sub(r"^run item replace entity (\S+) (\S+) with ", r"run replaceitem entity \1 \2 ", line)


def old_particle_options(line: str) -> str:
    return re.sub(r"^(run particle \w+)\{\w+:\"([^\"]+)\"\}", r"\1 \2", line)


def particle_arguments_of_1_12(line: str) -> str:
    return re.sub(r"^(run particle [a-z]+)_(\d+) (.*)$", r"\1 \3 normal @a \2", line)


def old_below_name_slot(line: str) -> str:
    return line.replace("setdisplay below_name", "setdisplay belowName")


def old_custom_name(line: str) -> str:
    return re.sub(r"CustomName:(\{[^}]*\})", r"CustomName:'\1'", line)


def without_mannequin(line: str) -> str | None:
    return None if "mannequin" in line or (line.startswith("color ") and "#5555FF" in line) else line


def without_darkness(line: str) -> str | None:
    return None if "darkness" in line else line


def legacy_1_12(target: Target) -> bool:
    return target.legacy and target.at_least("1.12")


def modern_before(version: str):
    return lambda target: not target.legacy and not target.at_least(version)


RULES = (
    Rule(legacy_1_12, wither_of_1_12),
    Rule(legacy_1_12, script.entity_ids_of_1_12),
    Rule(legacy_1_12, particle_arguments_of_1_12),
    Rule(lambda target: target.legacy and not target.at_least("1.9"), without_elytra),
    Rule(modern_before("1.20.3"), old_grass_name),
    Rule(modern_before("1.18"), script.move_scene_up),
    Rule(modern_before("1.18"), script.tp_from_player),
    Rule(modern_before("1.20.5"), old_particle_options),
    Rule(modern_before("1.17"), old_replaceitem),
    Rule(modern_before("1.20.2"), old_below_name_slot),
    Rule(modern_before("1.21.5"), old_custom_name),
    Rule(lambda target: not target.at_least("1.21.9"), without_mannequin),
    Rule(lambda target: not target.at_least("1.19"), without_darkness),
)


def shader_mod_of(target: Target, compat: str) -> str | None:
    if target.legacy or not compat:
        return None
    mods = {mod.strip().lower() for mod in compat.split(",")}
    return next((mod for mod in SHADER_MODS if mod in mods), None)


def expects_repaint(suites: Iterable[str]) -> bool:
    named = [suite.removesuffix(".txt") for suite in suites if not suite.startswith("scene-")]
    return not named or any(suite not in NO_REPAINT_SUITES for suite in named)


def required_hooks_fn(target: Target, options: RunOptions, _commands: Iterable[str]) -> tuple[str, ...]:
    renderer_mod = bool(options.extra.get("compat"))
    hooks = LEGACY_HOOKS if target.legacy else RENDERER_MOD_HOOKS if renderer_mod else MODERN_HOOKS
    suites = [suite.stem for suite in options.all_suites()]
    return hooks + tuple(hook for suite in suites for hook in SUITE_HOOKS.get(suite, ()))


def add_compat_args(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--compat", default="", metavar="MOD", help="dev-only renderer mod (sodium, embeddium, rubidium, iris, oculus)")
    parser.add_argument("--shader-pack", type=Path, help="shader pack for --compat iris or oculus (shaders stay off without it)")


def parse_compat_options(parsed: argparse.Namespace) -> dict[str, Any]:
    return {
        "compat": parsed.compat,
        "shader_pack": parsed.shader_pack.resolve() if parsed.shader_pack else None,
    }


def validate_compat_options(_targets: list[Target], options: RunOptions, _suites: list[str]) -> None:
    compat = options.extra.get("compat", "")
    compat_mods = {mod.strip().lower() for mod in compat.split(",")}
    if options.extra.get("shader_pack") and not (compat_mods & set(SHADER_MODS)):
        raise ToolError("--shader-pack needs --compat iris or oculus")


def prepare_shader_dir(target: Target, options: RunOptions, run_dir: Path, _proj: Project) -> None:
    shader_mod = shader_mod_of(target, options.extra.get("compat", ""))
    if shader_mod:
        shaders.write_shader_properties(run_dir, f"{shader_mod}.properties", options.extra.get("shader_pack"))


def extra_gradle_properties(_target: Target, options: RunOptions) -> dict[str, str | bool]:
    compat = options.extra.get("compat", "")
    return {"compat": compat} if compat else {}


def disable_b3d_validation(_target: Target, options: RunOptions) -> bool:
    return bool(options.extra.get("compat"))


def extra_expectations(target: Target, options: RunOptions, _commands: Iterable[str]) -> dict[str, Any]:
    compat = options.extra.get("compat", "")
    suites = [suite.stem for suite in options.all_suites()]
    return {
        "renderer_mod": bool(compat),
        "shader_pack": bool(options.extra.get("shader_pack")) and shader_mod_of(target, compat) is not None,
        "repaints": expects_repaint(suites),
    }


def extra_verdicts(evidence: Evidence, expected: Expectations, _proj: Project) -> Iterator[str]:
    game = evidence.game_log
    if expected.extra.get("repaints", True) and not REPAINTED.search(game):
        yield "game log missing 'Repainted N textures'"
    if not expected.extra.get("renderer_mod", False):
        for reason in dict.fromkeys(RELOAD_REASON.findall(game)):
            yield f"game log has reload reason: {reason}"
    if expected.extra.get("shader_pack", False):
        iris_loaded = "Using shaderpack" in game and "disabling shaders" not in game
        optifine_loaded = "Loaded shaderpack:" in game and "Shaders can not be loaded" not in game and "No shaderpack loaded." not in game
        if not (iris_loaded or optifine_loaded):
            yield "shader pack did not load"


def optifine_command(arguments: list[str], proj: Project, config: ModConfig) -> int:
    from tools.harness import optifine

    return optifine.main(arguments, proj, config)


CONFIG = ModConfig(
    root=ROOT,
    uses_settings_ui=True,
    extra_lint_checks=(iris_runtime_libs,),
    extra_jar_checks=(forge_mixins,),
    extra_commands={"optifine": optifine_command},
    harness=HarnessConfig(
        default_suite="shots",
        test_world="AlbedoTest",
        required_hooks_fn=required_hooks_fn,
        rules=RULES,
        auto_scene=True,
        result_checks=RESULTS,
        check_failed_compares=True,
        extra_cli_args=add_compat_args,
        parse_extra_options=parse_compat_options,
        validate_options=validate_compat_options,
        prepare_run_dir_hook=prepare_shader_dir,
        extra_gradle_properties=extra_gradle_properties,
        disable_b3d_validation=disable_b3d_validation,
        extra_verdicts=extra_verdicts,
        extra_expectations=extra_expectations,
    ),
)
