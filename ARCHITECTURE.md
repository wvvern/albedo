# Architecture

Albedo transforms textures at load time before any renderer consumes them, keeping compatibility code for resource packs, other mods, and Sodium minimal.

| Folder | Contents |
|--------|----------|
| `core/` | All core logic in plain Java 8, with no Minecraft, loader, or Mixin imports |
| `modern/` | Fabric, Forge, and NeoForge adapters for 1.16.5 to 26.3, built with Stonecutter |
| `legacy/` | Forge adapter for 1.8.9 and 1.12.2 |
| `tools/` | Build, lint, and in-game test harness (`python -m tools`) |

`modern/` and `legacy/` are separate Gradle builds because no single toolchain supports both 1.8.9 and 26.x. Both compile `core/` directly into their jars. Each adapter intercepts game calls with mixins, delegates decisions to `core/`, and implements `Platform`.

## Update pipeline

Every config change builds a fresh immutable `Policy` (debounced briefly while dragging sliders). `Albedo.refresh` then invalidates only the affected stage:

```mermaid
flowchart LR
    A[UI, keybind, or file] --> B[Policy] --> C[Albedo.refresh]
    B --> D[Sky, fog, shadows: read per frame]
    C --> E[Textures: re-transformed from originals]
    C --> F[Tint and shading: chunk rebuild]
```

## Where to look

| Area | Location |
|------|----------|
| Config and file codec | `core/config`, `ConfigCodec` |
| Texture transforms | `core/texture`: `TextureStore`, `PixelTransformer` |
| Animated chroma | `ChromaFrames` and `*ChromaPass` |
| Custom skies | `core/sky` and shaders under `assets/albedo/shaders` |
| Team coloring | `Teams`, `TeamTextures` |
| Settings pages | `core/menu`, starting at `AlbedoPages` |
| Game integration | `ModernHooks`, `LegacyHooks`, and `mixin/` packages |
| Shared settings UI | `settingsui/`, synced from [settings-ui](https://github.com/wvvern/settings-ui) |
| In-game harness tests | `core/src/harness`, `tools/harness/suites` |

## Good to know

- Sky rendering is implemented in both Java (CPU fallback) and GLSL; update both and verify with the `sky-sharp` suite.
- Animated chroma mutates the live texture atlas; any atlas write must happen after `ChromaFrames` restores the base pixels.
- Config updates generally avoid full resource reloads, so resource reload listeners must not depend on `Policy`.
- Sodium/Embeddium/Rubidium mixins are optional (`require = 0`) and fail silently if signatures change; test them with `--compat`.
- Harness code in `core/src/harness` is excluded from release jars; release builds compile the no-op `DevMode` in `core/src/release` instead.
