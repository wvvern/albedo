# Architecture

Albedo repaints textures when the game loads them, before any renderer sees them. So packs, other mods and Sodium need little code of their own.

| Folder | What is in it |
|--------|---------------|
| `core/` | Nearly all of the logic, in Java 8, without a class of the game |
| `modern/` | The adapter for 1.16.5 to 26.3. Stonecutter builds all versions from one source |
| `legacy/` | The adapter for Forge 1.8.9 and 1.12.2 |
| `tools/` | Build, checks and tests in the game, as `python -m tools` |

`modern/` and `legacy/` are two Gradle builds, because no toolchain can build both. Each compiles `core/` into its jars. An adapter catches calls of the game with mixins, asks `core/` what to do, and implements `Platform`, through which `core/` reaches the game.

## What a change does

Each change makes a new `Policy`, an immutable answer to every question of the renderer. A change in the menu does so a moment after the last move of a slider. `Albedo.refresh` then does only what changed again:

```mermaid
flowchart LR
    A[Menu, key or file] --> B[Policy] --> C[Albedo.refresh]
    B --> D[Sky, fog, shadows: read in each frame]
    C --> E[Textures: repainted from the originals]
    C --> F[Tint and shading: chunks rebuilt]
```

## Where to look

| For | Open |
|-----|------|
| Settings and the file format | `core/config`, `ConfigCodec` |
| Painting of textures | `core/texture`: `TextureStore`, `PixelTransformer` |
| The moving rainbow | `ChromaFrames`, and the `*ChromaPass` classes |
| The sky | `core/sky`, and the shaders in `assets/albedo/shaders` |
| Team colors | `Teams`, `TeamTextures` |
| Pages of the menu | `core/menu`, from `AlbedoPages` |
| Calls from the game | `ModernHooks`, `LegacyHooks`, and the `mixin` packages |
| The menu itself | `settingsui/`, a copy of [settings-ui](https://github.com/wvvern/settings-ui) |
| Tests in the game | `core/src/harness`, `tools/harness/suites` |

## Good to know

- The sky exists twice, in Java and in GLSL. Change both, then run the suite `sky-sharp`.
- The rainbow changes the texture atlas itself. Each write to the atlas must come after `ChromaFrames` has put the original colors back.
- Settings usually do not reload resources, so a reload listener must not read `Policy`.
- Hooks into Sodium and its forks are optional and can stop matching without an error. Test them with `--compat`.
- The test code in `core/src/harness` is never in a release jar; `core/src/release` has an empty `DevMode` in its place.
