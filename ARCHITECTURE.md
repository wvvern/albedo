# Architecture

Albedo transforms textures at load time before any renderer consumes them, keeping compatibility code for resource packs, other mods, and Sodium minimal.

The repository is split into a plain Java 8 `core/` module (no Minecraft, loader, or Mixin imports) and two separate Gradle builds because no single toolchain covers both 1.8.9 and 26.x: `modern/` (Fabric, Forge, and NeoForge for 1.16.5 to 26.4 via Stonecutter) and `legacy/` (Forge 1.8.9 and 1.12.2). Both adapters compile `core/` directly into their jars, intercept game calls with mixins, delegate decisions to `core/`, and implement `Platform`.

Every config change builds a fresh immutable `Policy`, and `Albedo.refresh` invalidates only what changed: sky, fog, and shadows read `Policy` per frame, textures re-transform from their originals without a full resource reload, and tint or shading changes trigger a chunk rebuild.

## Notes

- Custom skies are implemented in both Java (CPU fallback) and GLSL. Update both and verify with the `sky-sharp` harness suite.
- Animated chroma mutates the live texture atlas, so atlas writes must run after `ChromaFrames` restores the base pixels.
- Optional renderer mixins (Sodium, Embeddium, Rubidium) use `require = 0` and are tested via `--compat`.
- The settings UI in `settingsui/` is vendored from [settings-ui](https://github.com/wvvern/settings-ui).
- Test harness code in `core/src/harness` is excluded from release builds, which compile the no-op `DevMode` in `core/src/release` instead.
