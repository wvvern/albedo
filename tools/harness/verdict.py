"""Pure pass/fail evaluation of harness run evidence (no filesystem or process I/O)."""

import re
from collections.abc import Iterable
from dataclasses import dataclass
from enum import StrEnum

from tools import project
from tools.harness import protocol
from tools.project import Target

REPAINTED = re.compile(r"Repainted [1-9]\d* textures")
RELOAD_REASON = re.compile(r"textures could not be repainted|resource packs exceed texture cache limit|failed to upload repainted textures to GPU")
# Match death messages starting with the dev player's name while excluding advancement/achievement chat lines.
DEATH = re.compile(r"\[CHAT\] ((?:Player\d+|Dev) (?!has (?:made|just earned|reached|completed) ).*)")
# A report of the GL itself (debug output, or the poll of the old versions), and not of GLFW, which reports a missing cursor as a GL ERROR.
GL_ERROR = re.compile(r"GL_(?:INVALID|STACK|OUT)_\w+ error.*|\b128[0-6]: (?:Invalid|Stack|Out).*")
LEGACY_HOOKS = ("afterSolid", "beforeClouds", "tint", "shade", "reloadStep", "textureUpload", "mouseGrab")
MODERN_HOOKS = ("afterSolid", "tint", "fullbright", "shadow", "skyPass", "mouseGrab")
# Renderer mods replace vanilla terrain rendering, so sodiumTint runs instead of tint/afterSolid.
RENDERER_MOD_HOOKS = ("fullbright", "shadow", "skyPass", "sodiumTint", "mouseGrab")
# Hooks that run only in what these suites draw. The mixin is optional, so nothing else reports that it is dead.
SUITE_HOOKS = {
    "bits": ("particleTint",),
    "name-tags": ("nameTags",),
    "player-layers": ("headSlot",),
    "sky-sharp": ("skyScaled",),
    "teams": ("teamSkin", "teamArmor", "teamDye"),
}


@dataclass(frozen=True)
class Evidence:
    harness_log: list[str]
    game_log: str
    taken_commands: list[str]
    image_sizes: dict[str, tuple[int, int] | None]
    has_config: bool
    hung: bool = False


class Loader(StrEnum):
    FABRIC = "fabric"
    QUILT = "quilt"
    QUILT_DEV = "quilt-dev"

    @property
    def on_quilt(self) -> bool:
        return self is not Loader.FABRIC

    @property
    def release_jar(self) -> bool:
        return self is Loader.QUILT


# Suites whose commands never trigger an atlas repaint (mod starts disabled).
NO_REPAINT_SUITES = frozenset({"mod-list"})


@dataclass(frozen=True)
class Expectations:
    hooks: tuple[str, ...]
    backend: str = ""
    loader: Loader = Loader.FABRIC
    renderer_mod: bool = False
    shader_pack: bool = False
    repaints: bool = True


def expects_repaint(suites: Iterable[str]) -> bool:
    named = [suite.removesuffix(".txt") for suite in suites if not suite.startswith("scene-")]
    return not named or any(suite not in NO_REPAINT_SUITES for suite in named)


def required_hooks(target: Target, renderer_mod: bool, suites: Iterable[str] = ()) -> tuple[str, ...]:
    hooks = LEGACY_HOOKS if target.legacy else RENDERER_MOD_HOOKS if renderer_mod else MODERN_HOOKS
    return hooks + tuple(hook for suite in suites for hook in SUITE_HOOKS.get(suite.removesuffix(".txt"), ()))


def size_text(size: tuple[int, int] | None) -> str:
    return f"{size[0]} x {size[1]}" if size else "not a PNG"


def judge(evidence: Evidence, expected: Expectations) -> list[str]:
    log = evidence.harness_log
    failures = game_log_failures(evidence, expected)
    failures += [f"harness error: {line}" for line in protocol.errors(log)]
    failures += [f"harness compare: {line}" for line in protocol.failed_compares(log)]
    failures += hook_failures(log, expected.hooks)
    failures += image_failures(evidence)
    failures += result_failures(evidence)
    failures += shader_pack_failures(evidence.game_log, expected)
    return failures


def game_log_failures(evidence: Evidence, expected: Expectations) -> list[str]:
    game = evidence.game_log
    failures = []
    if not evidence.has_config:
        failures.append("the run folder does not have config/albedo/config.json")
    if not protocol.ran_quit(evidence.harness_log):
        failures.append("the game did not get to quit")
    if evidence.hung:
        failures.append("the game did not end after quit")
    failures += [f"GL error: {error}" for error in dict.fromkeys(GL_ERROR.findall(game))]
    # Minecraft silently falls back to the other backend if the forced backend fails to initialize.
    if expected.backend and not re.search(rf"(?i)Using graphics backend {expected.backend}\b", game):
        failures.append(f"the game log does not have 'Using graphics backend {expected.backend}'")
    if expected.loader.on_quilt and not re.search(r"with Quilt Loader \d", game):
        failures.append("the game log does not have the Quilt Loader version line")
    if expected.loader.release_jar and not re.search(rf"<mods>[\\/]{project.ARCHIVE}-fabric-\S+\.jar", game):
        failures.append("the mod table of the game log does not have the release jar of Albedo")
    if "Albedo ready" not in game:
        failures.append("the game log does not have 'Albedo ready'")
    if "Blur backdrop unavailable" in game:
        failures.append("the settings UI blur backdrop fell back to opaque")
    if expected.repaints and not REPAINTED.search(game):
        failures.append("the game log does not have 'Repainted N textures'")
    # Without a renderer mod, textures must repaint in place; a full reload masks upload failures in screenshots.
    if not expected.renderer_mod:
        failures += [f"the game log has a reload reason: {reason}" for reason in dict.fromkeys(RELOAD_REASON.findall(game))]
    # A dead player shows the death screen in all subsequent screenshots.
    failures += [f"the player died: {message}" for message in dict.fromkeys(DEATH.findall(game))]
    return failures


def shader_pack_failures(game: str, expected: Expectations) -> list[str]:
    if not expected.shader_pack:
        return []
    # Iris/Oculus and OptiFine both fall back to shaders off when a pack fails to load.
    iris_loaded = "Using shaderpack" in game and "disabling shaders" not in game
    optifine_loaded = "Loaded shaderpack:" in game and "Shaders can not be loaded" not in game and "No shaderpack loaded." not in game
    if not (iris_loaded or optifine_loaded):
        return ["the shader pack did not load"]
    return []


def hook_failures(log: list[str], hooks: tuple[str, ...]) -> list[str]:
    lines = protocol.hook_lines(log)
    if not lines:
        return ["the harness log does not have a hooks line"]
    return [f"the hook {hook} did not run: {line}" for line in lines for hook in hooks if not protocol.hook_ran(line, hook)]


def image_failures(evidence: Evidence) -> list[str]:
    failures = []
    for command in evidence.taken_commands:
        images, complete = protocol.images_of(command, evidence.image_sizes)
        if not complete:
            missing = "no image" if protocol.verb(command) == protocol.SCREENSHOT else "not all images"
            failures.append(f"{missing} for: {command}")
        for image in images:
            size = evidence.image_sizes[image]
            if size != protocol.WINDOW_SIZE:
                failures.append(f"{image} is {size_text(size)}, expected {size_text(protocol.WINDOW_SIZE)}")
    return failures


def result_failures(evidence: Evidence) -> list[str]:
    verbs = [protocol.verb(command) for command in evidence.taken_commands]
    failures = []
    for verb, good_result, what in protocol.RESULTS:
        ran = verbs.count(verb)
        logged = sum(good_result.search(line) is not None for line in evidence.harness_log)
        if logged < ran:
            failures.append(f"{ran} {verb} commands gave only {logged} {what}")
    return failures
