# Architecture

Albedo uses a ports-and-adapters layout. Almost all logic lives in `core/` with no Minecraft dependencies; each Minecraft era provides a thin adapter. For build and test instructions, see [development.md](development.md).

| Module | Contents |
|--------|----------|
| `core/` | Plain Java 8. Config, `Policy`, texture classification and pixel math, custom sky baking and shaders, the pages of the settings menu (`menu/`), the copy of the shared menu (`dev.albedo.settingsui`), unit tests (`test/`), and the test harness (`src/harness/`). Compiled into every jar, except `src/harness/` (replaced by the no-op `DevMode` stub in `src/release/`). |
| `modern/` | Minecraft 1.16.5 through 26.3 on Fabric, NeoForge, and Forge (up to 1.20.4), Mojang mappings, managed with Stonecutter. `common/` holds the adapter, mixins, and harness shims (`harness/`, called only from `ModernHarnessHost`); loader subprojects contain only the entrypoint and config screen hook. |
| `legacy/` | Minecraft 1.8.9 and 1.12.2 on Forge with MCP mappings. Shared adapter code lives in `legacy/src`; per-version folders in `legacy/versions/<mc>/` hold `Game` (static wrappers for renamed game members), `SpriteUpload`, version-specific mixins, and `harness/HarnessGame`. |

No single toolchain builds both 1.8.9 Forge and 26.x, so `modern/` and `legacy/` are separate Gradle builds. Both compile `core/src`.

## Ports and adapters

- Core makes all rendering and configuration decisions: config loading, groups, texture matching, colors, pixel math, presets, keybindings, and reloads. `Policy` captures an immutable snapshot of all render decisions for one config state.
- `Platform` is the port to the game (config directory, logging, resource reload, chunk rebuild, texture repaint upload, texture files for the pictures of the menu, messages, keys, clipboard).
- `DevHooks` is the narrow interface exposed to the game (`tick`, `frame`, `hookRan`, `skySeconds`, and Chroma timing hooks). In release jars `DevMode.hooks()` always returns `DevHooks.NONE`; in harness builds `DevMode` starts `dev/Harness` when `-Dalbedo.harness=<dir>` is set.
- `dev/HarnessHost` is the port from `dev/Harness` to the game (worlds, input, frame readback, sky draws, GPU timers, hook names). `ModernHarnessHost` and `LegacyHarnessHost` implement it, and `Harness` instantiates whichever host exists on the classpath.
- `texture/ChromaTexels.Source` supplies sprite Chroma texels to `ChromaTexels.Atlas`, and `texture/ChromaFrames.Host` bridges the Chroma frame schedule back to core. Adapters pass `Albedo::chromaTexels` and `ChromaHost.INSTANCE` so `texture` does not depend on `Albedo`.
- Each adapter (`ModernPlatform`, `LegacyPlatform`) implements the ports, wraps decoded pixels in `PixelBuffer`, and routes mixin callbacks through `ModernHooks` or `LegacyHooks`.
- No loader API is required (including Fabric API); mixins handle ticks, keys, and config integration directly.
- Each jar's mixin list is generated at build time from compiled classes in the `mixin` package ending in `Mixin`, `Accessor`, or `Invoker`. Do not edit mixin lists by hand or place non-mixin classes in that package (`python -m tools check-jar` validates this).

## Harness and mod

The harness calls the mod, and the mod never names the harness. A release jar has only what the release sources explain:

| Part | Where it lives | What keeps it out of a release jar |
|------|----------------|------------------------------------|
| Core harness and its test shaders | `core/src/harness/` | Release builds do not read the folder. They compile the no-op `DevMode` of `core/src/release/` in its place. |
| Adapter harness (`ModernHarnessHost`, `LegacyHarnessHost`, `harness/`, `MouseGrabMixin`, the input invokers, `Harness*` helpers) | Beside the adapter code, because it needs the same Stonecutter conditions and package-private access | Release builds exclude the patterns of `harness-sources.txt`. Mod code that names an excluded class does not compile in a release build. |
| Dev-run mixin of Forge 1.16.5 | `modern/forge/dev-1.16.5/` | Only a `runClient` with `-Pharness` reads the folder. |
| Output of harness builds (`-Pharness`, `-PharnessJar`) | `build-harness/` of each node, with the Gradle state in `.gradle-harness/` | Both settings files stop a harness build that shares the Gradle state of release builds, because Gradle then leaves deleted classes in `build/`. |

`python -m tools check-jar`, which CI runs on each jar before a release, is the guard behind all of these:

- Each entry must have its source in `core/src/main`, `core/src/release`, or `src/main` of the adapter, less `harness-sources.txt`. The only other entries are the few that the build makes and the shaded Mixin runtime of the legacy jars (`MADE` and `LEGACY_MADE` in `tools/jar_check.py`). Run it in the checkout that built the jar.
- Each name of mod code in the jar, also inside a string or a metadata file, must be in the jar, and nothing may contain the word `harness`.

No check can tell that code in a release source folder is dev code when it does not name the harness. That is for review.

## Hooks

Adapters intercept data at stable boundaries rather than inside renderer internals. Because core operates on decoded pixels, textures from vanilla, resource packs, and mods all follow the same path.

| Point | Modern hook | 1.8.9 and 1.12.2 hook |
|-------|-------------|-----------------------|
| Atlas sprites, before mipmaps | `SpriteLoader.stitch`; 1.16.5-1.19.2 `TextureAtlasSprite` constructor call in `TextureAtlas.load` | `TextureAtlasSprite.loadSprite`; 1.12.2 `loadSpriteFrames` |
| Other textures | `TextureContents.load` (1.21.4+), `SimpleTexture.doLoad` | `SimpleTexture.loadTexture` |
| Downloaded skins, capes, elytra | `TextureManager.register` of `DynamicTexture` (1.21.4+), `HttpTexture.load` | `ThreadDownloadImageData.setBufferedImage` |
| Biome colormaps | `GrassColor`, `FoliageColor`, `DryFoliageColor` `init` | `ColorizerGrass`, `ColorizerFoliage` |
| Block tint | `ModelBlockRenderer`; Forge 1.16.5 `BlockInfo`; Sodium, Embeddium, and Rubidium `BlockRenderer` (see below) | `BlockModelRenderer` (1.12.2 `BlockColors.colorMultiplier` inside it), Forge `BlockInfo` |
| Water tint | `BiomeColors.getAverageWaterColor`; Sodium 0.5, Embeddium 0.3, and Rubidium 0.7 `WaterColorProvider.getColor` | `BiomeColorHelper.getWaterColorAtPos` |
| Fullbright | Gamma in `LightTexture`; 26.x `LightmapRenderStateExtractor` | Gamma in `EntityRenderer.updateLightmap` |
| Smooth lighting | `Minecraft.useAmbientOcclusion`; 26.x `ModelBlockRenderer`; Sodium `LevelSlice` | `Minecraft.isAmbientOcclusionEnabled` |
| Face shade | `ClientLevel.getShade`; Forge 1.16.5 `LightUtil.diffuseLight`; 26.x `CardinalLighting.byFace` | Chunk mesh quads (`Game.addQuad`, `LegacyHooks.vertexColor`) |
| Entity shadows | `EntityRenderer`; before 1.21.9 `EntityRenderDispatcher` | `Render.doRenderShadowAndFire` |
| Player armor | `HumanoidArmorLayer.submit` (before 1.21.9 `render`); player checked by entity type, render state class before 1.21.9, entity before 1.21.2 | `LayerArmorBase.doRenderLayer` |
| Player elytra (Player armor) | `WingsLayer.submit` (before 1.21.9 `render`, before 1.21.2 `ElytraLayer.render`); counter `elytra` | 1.12.2 `LayerElytra.doRenderLayer`; 1.8.9 has no elytra |
| Player head slot (Player armor) | `CustomHeadLayer.submit` (before 1.21.9 `render`), which draws blocks, skulls, and items that are not armor; player checked as for armor; counter `headSlot` | `LayerCustomHead.doRenderLayer` |
| Player cape | `CapeLayer.submit` (players and mannequins distinguished by entity type), before 1.21.9 `render` (players only); counter `cape` | `LayerCape.doRenderLayer` |
| Player name tags | `LivingEntityRenderer.shouldShowName` (players, not mannequins); counter `nameTags` | `RendererLivingEntity.canRenderName`, 1.12.2 `RenderLivingBase.canRenderName` |
| Team skin, cape, downloaded elytra | `AbstractClientPlayer.getSkin` (before 1.20.2 its three texture getters); counter `teamSkin` | `TextureManager.bindTexture` while `RenderPlayer` draws a player or the arm; counters `teamSkin`, `teamArmor` |
| Team armor, other elytra | `RenderTypes.armorCutoutNoCull` (26.3 also its `Glint` form, before 1.21.11 in `RenderType`) inside the two layers above; counter `teamArmor` | Same as the row above |
| Team leather | `EquipmentLayerRenderer.getColorForLayer`; before 1.21.2 `DyedItemColor.getOrDefault`; before 1.20.5 the dye read in `HumanoidArmorLayer.renderArmorPiece`; counter `teamDye` | The dye read in `LayerArmorBase`; counter `teamDye` |
| Sky and fog color | `LevelRenderer` sky pass, `FogRenderer` (before 1.21.2 `setupColor` via `SetupColorFogMixin`; 1.21.2-1.21.5 static `computeFogColor` via `StaticFogMixin`); `ModernFog` | `RenderGlobal.renderSky`, `EntityRenderer.updateFogColor` (`LegacyHooks.fogRgb`) |
| Custom sky | `SkyRenderer` from 1.21.2 (`GlSkyLayersMixin` to 1.21.5, `SkyLayersMixin` from 1.21.6); 1.17-1.21.1 `LevelRenderer.renderSky` (`GlRenderSkyMixin`); 1.16.5 `LevelRenderer.renderSky` (`FixedSkyMixin`) | `RenderGlobal.renderSky` (`LegacySkyPatch`) |
| Hidden clouds | `Options.getCloudsType`; 26.x `getCloudStatus` | Clouds texture |
| Item and block bits | `SingleQuadParticle.Layer.textureAtlasLocation` (1.21.9+), `ParticleRenderType.renderType` (1.21.4-1.21.8), `ParticleRenderType.TERRAIN_SHEET.begin`; counter `particleBits` | `EffectRenderer.renderParticles`, 1.12.2 `ParticleManager.renderParticles` |
| Particle color | `SingleQuadParticle.extract`, before 1.21.9 `render` (`ParticleTintMixin`); counter `particleTint` | `EntityFX.renderParticle`, 1.12.2 `Particle.renderParticle`, and the particles that draw their own quad (`OwnQuadParticleMixin`); counter `particleTint` |
| Titles | `Hud.extractTitle` (before 26.2 `Gui`, before 26.1 `renderTitle`); before 1.20.5 the title read in `Gui.render`, and `renderTitle` in the HUD class of Forge and NeoForge; counter `titles` | `GuiIngameForge.renderTitle` |
| Action bar | `Hud.extractOverlayMessage` (before 26.2 `Gui`, before 26.1 `renderOverlayMessage`); before 1.20.5 the message read in `Gui.render`, and `renderRecordOverlay` in the HUD class of Forge and NeoForge; counter `actionBar` | `GuiIngameForge.renderRecordOverlay` |
| Boss bars | `BossHealthOverlay.extractRenderState` (before 26.1 `render`); counter `bossBars` | `GuiBossOverlay.renderBossHealth`; 1.8.9 `GuiIngame.renderBossHealth` |
| Scoreboard | `Hud.displayScoreboardSidebar` (before 26.2 `Gui`); counter `scoreboard` | `renderObjective` read in `GuiIngameForge.renderGameOverlay` |
| Tick | `Minecraft.tick` | `Minecraft.runTick` |

Notes:

- Sodium, Embeddium, and Rubidium hooks are `@Pseudo` mixins with `remap = false` and `require = 0`. They target internal classes, so new renderer mod releases can silently stop matching; test updates with `-Pcompat`.
- Block tint hooks per renderer generation (counter `sodiumTint`):
  - Sodium 0.2-0.4, Embeddium 0.3.18, Rubidium 0.2-0.6 (1.16.5-1.19.4): `SodiumTintRedirectMixin` intercepts `getColors` on the biome color blender in `BlockRenderer` and returns a white array (never `null`).
  - Sodium 0.5, Embeddium 0.3, Rubidium 0.7 (1.20.1-1.20.6): `SodiumTintRedirectMixin.albedo$tint` on `getVertexColors`. Because these versions cache water colors separately, `SodiumWaterMixin` (counter `sodiumWater`) handles water tint; older versions go through `BiomeColors`.
  - Sodium 0.6+ and Embeddium 1.0 (1.21.1+): `SodiumTintMixin` on `colorizeQuad`, `tintQuad`, or `getVertexColors`, depending on version.
  - The first two generations use plain Mixin rather than MixinExtras because Forge lacks MixinExtras before 1.20.5.
- No look makes an opaque block see-through (`core/texture/OpaqueFaces`): a block texture with at least 15 of 16 opaque pixels keeps its alpha, so a hidden block is black. The layers of the game that test alpha also hold full blocks, such as the grass block up to 1.21.11.
- From 26.2 on the game draws signs as blocks with textures such as `block/oak_sign`. They still belong to the signs and not to the blocks. The game chooses while it loads whether a block can be see-through, so a style that hides signs or makes them see-through needs a resource reload there (`Layout.needsReload`).
- Foliage has no dedicated render hook: texture hooks make plant textures transparent. `core/texture/Foliage` matches plants by texture name, so modded plants with unrecognized names remain visible.
- The name tag hook answers whether a name shows and does not stop the drawing, because Entity Culling draws the names of culled players through another renderer. The score goes with the name: before 1.21.9 the game draws both in one method, and later it skips a score that has no name position. On Forge and NeoForge, a mod that forces a tag in the name tag event skips the question, so that tag shows; so does a mod that answers first in `AvatarRenderer.shouldShowName` (1.21.9+). Names that a server draws with armor stands or text displays are not player names and stay.
- The four server text hooks stop only the drawing, so the game still counts times down, and a switch turned back on shows what still runs. On 1.8.9 the drawing itself counts the boss bar down, and the End boss music plays until that count is 0, so the hook cancels after the count.
- All action bar messages share one text field, and the game does not keep who wrote it. The switch hides all of them except messages of Albedo, which `Albedo.isOwnMessage` knows by their start.
- Optional (`require = 0`) hooks fail silently when a target shifts. Each optional hook calls `DevMode.hookRan(name)`, and the harness `hooks` check fails if any expected counter is zero. Mixin 0.7.11 on legacy stops the game for a missing method even with `require = 0`, which covers only the `@At` target there.
- 1.12.2 decodes sprite pixels in `loadSpriteFrames` instead of `loadSprite`, so its hook redirects `TextureUtil.readBufferedImage` there and passes the full strip to core just like 1.8.9. Repaints slice the strip into frames at the same point and call `generateMipmaps`.
- Forge 1.16.5 has an optional lighting pipeline (`experimentalForgeLightPipelineEnabled` in `forge-client.toml`, off by default) that bypasses both `BlockColors.getColor` and `ClientLevel.getShade`. `ForgeBlockInfoMixin` and `ForgeLightUtilMixin` handle it via `albedo.forge.mixins.json` in Forge jars before 1.19.

## Settings reload flow

Every settings change (UI, keybinding, harness, or config file) goes through `Albedo.apply`, which saves the config, builds a new `Policy`, and calls `Albedo.refresh`:

1. Sky, fog, fullbright, shadows, player armor, player capes, player name tags, team looks, server text, and clouds read the current `Policy` each frame.
2. `TextureStore.repaint` repaints every retained texture whose appearance changed from its cached original.
3. `Platform.finishRepaint` uploads the repainted textures.
4. If tints or shading changed (`Policy.sameMeshes`), `Platform.rebuildChunks` rebuilds chunk meshes.
5. `Platform.reloadResources` runs only if an upload fails or `TextureStore` exceeded its memory budget.

A menu that changes the settings itself uses `Albedo.show` for each move of a control, `keep` when a change is finished (this writes the file), and `left` when it is gone. Between the first `show` and `left` the world keeps its `Policy`, also when the file, a key, or a server changes the settings, so that everything above runs once at most.

Invariants and traps:

- A resource reload replaces sprite and texture instances. Each upload verifies the current texture object matches the one captured at load time; if not, upload returns `false` and the store drops the stale entry.
- `TextureStore` keys entries by name because some textures (such as OptiFine connected textures) share keys.
- Downloaded skins are excluded from the memory budget, and a failed skin upload does not trigger a resource reload since reloading cannot re-fetch them.
- Editing the custom sky, the team colors, or the item and block bits switch does not repaint textures (`Policy.sameTextures`).
- Starting in 1.21.6, screens render item icons from a cached item atlas that rebuilds only when GUI scale changes. After repaints, `TextureUploads.flush` resets the cached scale to `0` so icons redraw on the next frame.
- Never read `Policy` inside a resource reload listener (such as `CloudRenderer.prepare`), because settings changes do not reload resources.
- On 1.8.9, `rebuildChunks` calls `markBlockRangeForRenderUpdate` instead of `loadRenderers`; with Patcher, Essential, or OptiFine L5, `loadRenderers` can leave chunks blank.

## Settings menu

The menu itself is a library that several mods share. Its sync tool writes a copy into `dev.albedo.settingsui` and the version into `settings-ui.lock`; `python -m tools lint` fails when a file of the copy was changed by hand. The pages use only its `api` package.

- `AlbedoMenu` tells the library who the mod is. `AlbedoPages` builds the page of a path with `LookPages`, `ExceptionPages`, `SkyPages`, `ProfilePages`, and `ServerPages`. The library asks for a page again after each input and tick, so a page comes from the `Config` and keeps only what the player types or points at.
- `Albedo.settings()` is the only store. Each edit of it is one step of Undo, also an edit of a server or a key.
- `Session` edits the open profile. The first edit of a built-in profile makes a copy and says its name.
- `Previews` has all pictures: `TextureView` draws textures side by side, `SkyView` the sky, and `Icons` the small ones in lists. They are in real pixels, so a picture is sharp at any size.
- `AlbedoPagesTest` uses the pages by the names of their rows and buttons, without the window around them. `PagesFitTest` draws every page at four sizes and fails for rows that overlap and words that are cut.

## What a menu needs

`core/menu` describes the settings without a page or a row, so that a page only lists them:

- `ProfileSettings` has each setting of a profile once, with its page, the key of its name, and whether it works in that profile. `LookSetting` has those of a look, also for an exception, which is a group of the config.
- `Base` has the value that Reset brings back for a setting, from the built-in profile that the open one began as.
- `Skies` is the list of skies to choose from. A sky that the player made stays in the settings file when another one is chosen.
- `TextureFilter` finds textures and says which exception has them.
- `Thumbnails` paints one texture from its original in the `TextureStore`, with the code that paints the textures of the game. `Thumbnail` adds the hue of a rainbow as the GPU pass does.
- `Picture` paints on a thread of its own and keeps the result until its key changes, such as the profile, the size, the textures, or the step of a rainbow. A preview is drawn in each frame only while it moves or waits for its first picture.

## Animated Chroma

Albedo does not own the block shader (vanilla, Sodium, Iris, OptiFine, or the 1.8.9 fixed pipeline), but every renderer samples the texture atlas. A GPU pass recolors the atlas in place each frame because repainting the block atlas on the CPU takes around 20 ms per frame.

- Chroma is only active where the GPU pass can animate colors. The CPU paints animated Chroma sprites without hue (`Effects.apply` with `gpuHue`). Only retained atlas sprites receive `gpuHue`, and on 1.8.9 and 1.12.2 the sign, which the pass takes as an atlas with one sprite; other stand-alone textures, sprite sheets like 1.8.9 particles, and over-budget textures do not animate. Mobs and players never animate Chroma (`Category.hasChroma`) because their textures are stand-alone, and the config codec strips Chroma from them when loading older files. The Effects UI shows Chroma only when a texture category comes from an atlas (`Albedo.chromaCanMove`, `TextureStore.movingChroma`).
- `ChromaTexels` packs one RGBA8 texel per atlas texel (alpha = speed, red/green = hue, blue = OKLab chroma) with mip levels. Each mip texel averages the hue contributions of its four children so static texels contribute zero hue.
- `Faces` has the sides of a sign and a banner in their textures, so that Outline and Edge go around the board.
- With Edge enabled, only Outline pixels animate (each with its own hue) while other pixels get speed 0. The mask is the union across all animation frames (`Effects.edgeMask`).
- `texture/ChromaFrames` drives the per-frame lifecycle for all rendering families: rebuild texels if dirty, copy the atlas into the pristine copy if something wrote into it, recolor, and latch failures. Each adapter supplies a `ChromaFrames.Backend`.
- Adapter passes (`ChromaAtlases` with `ChromaPass` on 26.3 and `PrecompiledChromaPass` on 1.21.11-26.2 sharing `DeviceChromaTarget`; `GlChromaPass` on 1.17.1-1.21.10; `FixedChromaPass` on 1.16.5; `LegacyChroma` with `LegacyChromaTarget` on 1.8.9) draw the hue shift (`chroma.fsh`, `include/chroma.glsl`) from the pristine copy into each mip level at frame start. Texels with speed 0 are discarded. The device pass draws two triangles for each moving sprite, the others a triangle over the whole level.
- The shifted colors stay in the atlas between frames. `restore` puts the pristine colors back before a write: `TextureManager.tick` (animated sprites) and repaints. The next frame start then takes a new pristine copy, so the two full copies run 20 times a second and not in each frame.
- From 1.21.11 each sprite has a border of 16 texels, about 85% of the moving texels of the block atlas. The pass moves only the 2 texels of it that the game's linear and RGSS filters can read in each level (`ChromaBackend.reach`), and the whole border with anisotropic filtering.
- Hue comes from `Chroma.turns` driven by double-precision `SkyClock.longSeconds()`, with an ordered 16x16 sub-LSB dither to keep slow hue shifts smooth in 8-bit channels.
- `dev/ChromaTiming` measures the pass for the `chromatime` harness command using `DevHooks` callbacks and `HarnessHost.chromaTimer`.
- VRAM overhead is 2x the atlas with mipmaps (42.6 MiB for a 2048x2048 block atlas).

Traps:

- Each write into an atlas must come after `restore`, or shifted hues bake into the pristine copy. `ChromaFrames.shows` compares the first sprite and the texture, so `restore` never puts an old copy over a reloaded atlas.
- Texels rebuild only when an animated texture changes (`Albedo.texturePaints`) or a reload replaces the sprites, which the first sprite tells (an atlas of the same size can go into the same GL texture, on legacy and before 1.19.3 also into the same sprite map).
- On 1.21.6+, item icons with a moving sprite are marked dynamic (`ItemIconMixin`) so the cached item atlas redraws them while Chroma is active.
- On 1.8.9 with OptiFine Multitexture, blocks sample per-sprite textures instead of the atlas, so the pass stops and Chroma disables itself.
- On 1.21.11 and NeoForge 26.3, `CommandEncoder.copyTextureToTexture` copies only mip level 0 regardless of the requested level, so higher mip levels are copied with a draw pass (`chroma_copy.fsh`).
- On 1.21.5-1.21.10, device render passes only target mip 0 and cannot treat the atlas as a render target, so these versions use `GlChromaPass` on the underlying GL texture name (unwrapping NeoForge's validation wrapper via `getRealTexture`).
- On 1.8.9, the pass pushes and pops GL attributes while its own FBO is bound: OptiFine Fast Render runs without a framebuffer, where `GL_BACK` is invalid for an FBO.
- On shader compile or GPU failure, `ChromaFrames` logs one warning and calls `Albedo.chromaGpu(false)`, repainting affected sprites without Chroma.

## Item and block bits

Snowball hits, food crumbs, and block breaking bits are particles that sample the item or block atlas, so repainting their sprite would also repaint the item or block. With `CategorySettings.itemBits` on (particles only, `itemBits` in the config, off by default), `texture/BitAtlases` keeps a second copy of each such atlas with the same layout and every sprite in the Particles look, and the particle renderer binds the copy (`ParticleBits`, `LegacyBits`).

- Particle groups match bits by item or block name (`snowball`, `stone`). Sprites that the Particles look leaves alone get their own item or block look in the copy.
- The copy rebuilds at frame start only when looks change (`Policy.sameTextures`) or a reload replaces the sprites. Before 1.19.3 and on legacy a reload refills the same sprite map, so the first sprite other than the missing-texture sprite (which lives as long as the map) identifies the layout. Turning the switch or Albedo off frees the copy. On 1.8.9 the texture manager keeps the pixels of the last copy in memory until the next one.
- The copy has no mip levels, shows the first frame of animated sprites, and paints moving Chroma as still colors because the GPU pass does not reach it.
- Bits of blocks have a color of their own (60% and the biome color), which the next section removes while the bits have the Particles look.
- Never free a texture of Albedo with `TextureManager.release`: before 1.20 the manager keeps the released texture and closes it again later, when its GL name can belong to another texture. `TextureUploads.close` removes the entry first.

## Team colors

With `CategorySettings.teams` on (players only, `teams` in the config, off by default), a player whose team has a color draws with copies of the same textures in that color. `config/Teams` holds one look for all teams (Recolor or Color), a color for each `TeamColor`, and the filter; `Teams.shown` decides whether a player gets a team look.

- `TeamColor.of` is the only rule for the color of a team: the color field of the team, which colors names from 1.13 on (white is a color, reset is none), else the last color code of the prefix with no reset after it. Legacy passes no field, because the field colors no name there. Server NPCs (UUID version 2) have no team color. Lobbies color names by rank, and nothing in the packets tells a rank from a team.
- Enemies are players with another color than yours, never another team object, because servers make one team for each player to sort the player list.
- Copies, not a tint: Recolor is not a product of colors, and the layers of 1.8.9 reset the GL color. A copy belongs to a texture and a team color, not to a player, so a team change picks another copy and paints nothing.
- `texture/TeamTextures` decides when copies are made and freed, in `Albedo.updateTeams`: about 2 ms of paints a frame and at least one, at most 64 MiB, and a copy goes 10 to 20 seconds after its last draw, when the settings change its look or leave its part out, and when Albedo goes off. A hook only borrows a copy for one draw, and draws the texture of the game while there is none.
- Modern calls `updateTeams` at frame end: from 26.1 `GameRenderer.extract` puts the copies into render states before `frameStart`. Legacy calls it at frame start.
- Locations are numbered slots that later copies use again, because the game caches render types by location and 1.8.9 keeps the entry of a deleted texture.
- The dye of leather must be white on a copy. Modern asks for the dye of a layer before its texture, so `texture/TeamDyes` gives a layer its copy and a white dye only when it had a copy in the draw before. Its key is the layer object and not its value, because the leather layers of a chestplate and of leggings are equal.
- The hooks that set the player who draws have priority 2000: Mixin puts them after the hooks of other mods at the same place, so that a mod which cancels the draw leaves no player set. The dye redirects have 500, so that the redirect of another mod replaces them without a conflict.
- The hooks swap textures only, so hurt flash, glowing, transparency, and what is invisible stay as they are. A texture that its own look hides stays hidden.
- An elytra that shows the cape of its player is the cape texture, so it follows the Cape switch of the filter, and a team that hides its name tags still has its color.
- With an OptiFine shader pack, a skin whose own look changes loses its team look until the game loads it again, because the store forgets a downloaded texture that cannot be uploaded.
- Not changed: armor trims (one atlas for all), heads and the player list, mannequins, armor of mods with their own renderer, and textures that the store does not keep.

## Particle colors

The game multiplies the texture of a particle with a color of the particle: smoke is almost black, dust has the color of its block, and block breaking bits have 60%. `texture/ParticleTints` replaces this color while a particle draws, by the Particles look of its texture: white for Solid, Recolor, and Chroma where it is painted (the picked color shows as it is), its brightness for Grayscale, and no change for the other looks and for bits that have no copy.

- `begin` runs before the particle draws and changes its color fields; the next `begin` or `end` (frame end) puts them back. Nothing runs at the end of the draw method, because Sodium (for example on 1.20.1, 1.21.1, and 1.21.8) can draw the quad at the start of `SingleQuadParticle.render` and cancel the rest. `ParticleTintMixin` has priority 900, so that it runs before that hook. Game ticks run between frames, so they never see the changed color.
- Chroma counts only where the texture really has it: never in the sheets of 1.8.9-1.12.2 (tiles get no Chroma), always in a copy of an atlas, and in other sprites only while the GPU pass runs.
- A particle that draws twice in a row (anaglyph on 1.8.9, the panorama screenshot) gives `begin` the changed color. `begin` then takes the saved one, unless the particle set a new color of its own before.
- `DustColorTransitionParticle` sets its color in its own `render` and then calls the one of `SingleQuadParticle`, so a hook on the particle engine would be too early.
- The look is cached for each sprite until the policy, the copies of the atlases, or the GPU pass of Chroma change, because thousands of particles can draw in one frame. On 26.x `GameRenderer.extract`, and so `begin`, runs before `GameRenderer.render` and `frameStart`, so for one frame it still sees the old copies; the `TINTS.clear()` of a new or dropped copy corrects this.
- Sodium 0.6.13 on 1.21.4 and 1.21.5 cancels `renderRotatedQuad` in place of `render`, which `render` calls after the hook.
- Not changed: Shriek and Vibration (they write their own quad and skip the hook, but have no color of their own), particles that draw a mob or an item (elder guardian, item pickup), the 1.8.9-1.12.2 footstep (no color), and a particle of a mod with its own draw method.

The Particles catalog (`TextureCatalog.view`) lists the particle textures and after them the blocks, fluids, and items, whose bits the look reaches with `itemBits` on; `Albedo.idle` names them while the switch is off, and the screen marks them. `ParticleNames` maps the names of particles to the textures that they draw, so that a search for `smoke` finds `generic_*`. Tiles that are empty in the sheet (1.8.9 has no `damage` and `glitter_*`) are not listed.

## Custom sky

`SkyGenerator` bakes a `SkyDesign` into an equirectangular `SkyImage` on a background thread (`SkyBaker`). `SkyProgram` packs layer parameters into a single float uniform block. The sky shader (`core/src/main/resources/assets/albedo/shaders`) evaluates the same block per pixel ("Sharp" mode); the baked equirectangular image serves as fallback.

- Each sky configuration compiles a specialized shader: `SkyLayerSteps.layerSteps` emits `ALBEDO_LAYER_STEPS` as direct calls per layer with blend mode, mask, and part flags baked as compile-time constants. Numeric parameters stay in the uniform block, so shaders only recompile when layer structure changes. `SkyShaderCache` caches recent shaders.
- Sharp sky only shades uncovered sky pixels. During the sky pass, the adapter writes black to far-depth pixels (depth test on, blending off) so vanilla sun, moon, and stars render onto black. After solid terrain draws, the sky sphere renders at far depth with additive blending, producing the sky behind the celestial bodies while preserving portal mod sub-views.
- After-solid hook locations (counter `afterSolid`):
  - 26.3: `LevelRenderer.executeSolid`
  - 1.21.6-26.2: `Lighting.setupFor` for level rendering (also triggers under Sodium)
  - 1.20.5-1.21.5: `renderSectionLayer`
  - 1.17-1.20.4: `renderChunkLayer` or `renderSectionLayer` with `PoseStack` (`SkyAfterChunkLayerMixin`)
  - 1.16.5: `renderChunkLayer` (`FixedSkyMixin`)
  - Before 1.21.6, the hook fires after the cutout layer (`FixedSky.afterLayer`, `GlSky.afterLayer`).
  - Legacy: `RenderGlobal.renderBlockLayer`.
- `SkyDefer` defers the sky sphere to the after-solid hook only if that hook fired on the previous frame; otherwise it renders immediately in the sky pass. If another mod suppresses the hook, the fallback costs fill-rate rather than breaking the sky (at most one black frame).
- The term texture also packs coarse cloud and fractal noise fields baked at texel centers (`SkyGenerator.CLOUD_FIELD_OCTAVES`); the shader samples them linearly and evaluates fine octaves per pixel.
- Up to `SkyProgram.MAX_TERMS` term filters (blur, bloom, pixelate, crystallize, swirl) are supported on the GPU; exceeding the limit falls back to the baked image. Field images fill remaining slots up to `MAX_SLOTS`; layers without a slot compute noise per pixel.

Invariants:

- The CPU baker and GLSL shader must stay bit-for-bit aligned on integer hashes and noise. The Java twins (`SkyStars`, `SkyMeteors`, `Aurora`, `DeepField`, `Galaxy`, `Noise`, `SkyMath`) must be updated alongside their GLSL includes (`include/sky_stars.glsl`, etc., included by `sky_layers.glsl`). Verify with the `skycompare` harness command after any sky change.
- `SkyGeneratorTest.thePresetsKeepTheirPixels` pins a pixel hash for every preset bake. Update it intentionally whenever preset output changes.
- `SkyClock.seconds()` wraps every 3600 seconds to preserve 32-bit float precision, so periodic waves must complete an integer number of cycles per hour. `longSeconds()` does not wrap and drives sky rotation. Meteor hashes wrap slots modulo 3600 so in-flight meteors survive the boundary. `Aurora.clock` wraps at `Aurora.PERIOD` (7200 s).
- Bakes, UI previews, and `skycompare` use a still clock (`SkyProgram.STILL`); meteors only render in the live shader. Animated or rotating skies update the uniform block each frame via `SkyProgram.at`.
- Meteors and aurora live in world space and do not rotate with the sky (the baked fallback rotates aurora with the sky).
- Any rotating sky draws and bakes across the full sphere (`SkyDesign.drawnExtent`) regardless of `extent`, so tilting does not expose a hard horizon seam. Always read `drawnExtent`, not `extent`, when rendering.
- Changing render mode, spike mode, or rotation does not trigger a rebake (`SkyDesign.baked`), except for star trails which are baked.
- Star spikes: bakes, equirectangular renders, and `skycompare` align spikes to sky north (`SkyStars.SPIKE_NORTH`). Sharp mode with `SkyDesign.Spikes.SCREEN` (default) aligns spikes to screen up (`SkyImage.sharpSteps` defines `ALBEDO_SCREEN_SPIKES`, and `albedoSharpPixel` derives screen up from `dFdy`). `skycompare` does not observe screen-aligned spikes because it uses the equirectangular shader.
- Never branch on layer kind at runtime inside a layer step: NVIDIA's shader compiler stops inlining after roughly seven dynamic branches, slowing sky rendering by ~60%. Never index a constant array with a per-pixel value, which spills to local memory. Benchmark shader changes with `skytime 3840 2160` on 26.3 (26.x compiles via SPIR-V).
- Every GL program and pipeline tracks its lifecycle in `ShaderState`. Failed or closed shaders never recompile.
- `core/shader/` holds shared shader infrastructure (`ShaderSource` for loading, include inlining, `Dialect`, and Chroma sources; `ShaderState`). `core/sky/SkyLayerSteps` manages sky shader sources, generated layer steps, and `includes(steps)`. Chroma passes depend on `shader/`, not `sky/`.

Version-specific traps:

- 26.x: texture writes are forbidden inside a render pass, so uploads run before the sky pass. The sky pass prepares only the overworld skybox.
- 26.x: shader includes are inlined on the render thread (`ShaderSource.inline`) before worker compilation. Letting shaderc resolve includes via Java callbacks can overflow the worker stack guard under Java 25 and crash the JVM with no `hs_err` log. `PearlPipeline` supplies its own shader sources directly because Fabric without Fabric API does not load mod asset namespaces.
- 1.21.8-26.2: `PrecompiledSharpSky` and `PrecompiledChromaPass` precompile via `Precompiled` before each pass because resource reloads clear the pipeline cache. Never cast `GpuTexture` directly to a GL texture class; NeoForge's validation layer wraps it. `DeviceApi` abstracts device API changes across 1.21.10, 1.21.11, 26.1, 26.2, and 26.3 (`DeviceChromaTarget`).
- Before 26.2, the device API lacks a half-float texture format, so the term texture is rewritten via GL after a 1-texel `writeToTexture` binds it. On 26.2 OpenGL, half-float writes are still sent as bytes so the GL rewrite remains; on Vulkan the upload works directly and `DeviceApi.isGl()` guards raw GL calls.
- 26.2 uses a reversed depth buffer: pipelines test `GREATER_THAN_OR_EQUAL` against far depth 0, and `DeviceApi.dialect()` defines `ALBEDO_REVERSED_DEPTH`.
- 26.2 Vulkan: binding a pipeline with depth state in a pass without a depth attachment crashes the driver, so Chroma and `skycompare` use `DeviceApi.colorOnly`. Vulkan also rejects pipelines that omit any sampler declared in the shader, so Sharp sky always declares `AlbedoTerms`.
- 1.21.11: the device only frees compiled pipelines on resource reload, so pipelines are keyed by layer steps to avoid redundant compilations when switching back.
- 1.17.1-1.21.5 (`GlSky`, `GlSharpSky`, `GlMesh`, `GlProgram`) and 1.8.9 (`LegacySharpSky`, `LegacyGlProgram`) compile raw GL programs: GLSL 1.30, falling back to 1.20 + `EXT_gpu_shader4`, then baked image. Raw GL draws save and restore state through `GlState` via `GlStateManager` so Minecraft's cached GL state remains consistent.
- 1.21.2-1.21.5 render in the frame-graph sky pass using matrices from `RenderSystem`. `SkyRenderer` handlers on 1.21.2-1.21.11 avoid parameter capture because method signatures changed frequently. On 1.21.5 no framebuffer is bound between passes, so `GlSky` opens an empty device render pass to bind the main target.
- 1.17.1-1.21.5 with an active Iris shader pack: sky and fog colors stay vanilla (`ModernSky.vanillaWithPack`) because the shader pack's framebuffer expects its own programs.
- Lava, powder snow, blindness, and darkness: from 1.18 onward Minecraft skips the sky pass automatically. On 1.17 `GlSky` checks `ModernFog.skySkipped`; on 1.16.5 `ModernFog.fogHidesSky` also includes water. Fog color follows the same rules (`SkyVisibility` in core, `ModernCamera` shim in modern).
- 1.16.5 uses the fixed pipeline via ports of the legacy classes (`FixedSky`, `FixedSharpSky`, `FixedChromaPass`), separate from `legacy/` due to Mojang names and LWJGL 3. Their programs extend `GlProgram`, and `FixedSharpSky` uses `GlState.ofFixedDraw` because OpenGL 2.0 has no VAOs. `FixedSkyMixin` redirects the three `VertexBuffer.draw` calls in `renderSky` to capture the sky disc camera matrix and the sunrise fan's `BufferUploader.end`.
- 1.8.9: below cloud height, clouds draw before terrain and blend with the sky, so the sky sphere draws before `RenderGlobal.renderClouds`. The black occlusion sphere uses depth range `[1, 1]`.
- 1.8.9 with Use VBOs enabled (off by default on 1.8.9, on by default on 1.12.2): vanilla leaves its sky VBO bound before our hook, and LWJGL rejects client-memory draws while a VBO is bound, so `LegacySky.drawSky` unbinds it. Test both settings.
- Nothing that blends with the sky or skips depth testing may draw between the sky pass and solid terrain, or it will blend against black (for example NeoForge `AFTER_SKY` translucent draws).

## OptiFine on 1.8.9

- Different OptiFine builds rename methods in `BlockModelRenderer`, `BlockFluidRenderer`, and `FaceBakery`. `MixinPlugin` detects OptiFine and selects either `*VanillaMixin` or `OptiFine*Mixin`. `OptiFineRenderPatch` locates tint and brightness call sites by target and descriptor rather than method name.
- `LegacySkyPatch` locates each draw in `RenderGlobal.renderSky` by the field it reads rather than by index because OptiFine inserts extra draws. Missing targets log a warning and fall back to vanilla sky.
- When OptiFine Sky is off or a shader pack is active, the sky stays vanilla. With Fast Render enabled, game framebuffers are unbound, so the harness manages its own FBO.
- The texture classifier maps OptiFine paths (`optifine/ctm/`, `mcpatcher/ctm/`, `cit/`, `sky/`, `random/entity/`) to the category of the textures they replace.
- Verified against HD U M6 pre2 and HD U L5 (`python -m tools optifine`). OptiFine on 1.12.2 is unsupported: `MixinPlugin` still disables vanilla mixins there, and `OptiFineRenderPatch` targets 1.8.9 names.

## Version conditions (modern)

Stonecutter `//? if` conditions are allowed only in `modern/`, never in `core/`. Files specific to one rendering family wrap the entire file in a family constant defined in `modern/stonecutter.gradle`:

- Base families: `gl_fixed` (`<1.17`), `gl_core` (`1.17-1.21.1`), `frame_graph` (`1.21.2-1.21.4`), `gpu_device` (`1.21.5-26.2`), `renderpearl` (`>=26.3`).
- Cross-family constants: `gl_sky` (`1.17-1.21.5`), `gl_chroma` (`1.17-1.21.10`), `gl_program` (`<1.21.11`), `device_sky` (`1.21.6-26.2`), `device_chroma` (`>=1.21.11`).

Shared code dispatches to the active family implementation (`ModernSky` calls `PearlSky`, `PrecompiledSky`, `FixedSky`, or `GlSky`; `TextureUploads` calls `DeviceAtlasUpload` or `GlAtlasUpload`).

Every version literal used in a Stonecutter condition must appear in the boundary table below (enforced by `python -m tools lint`). To add a new Minecraft version node, see [development.md](development.md#add-a-minecraft-version).

| Boundary | Main API change |
|----------|-----------------|
| `1.17` | Shader pipeline (`ShaderInstance`, `drawWithShader`), vertex arrays; before it the fixed pipeline |
| `1.18` | `renderSky` takes a `Camera`; Forge `fmllegacy`/`fmlclient` packages renamed; SLF4J logging |
| `1.19` | `OptionInstance`, `Component.literal`, `ConfigScreenHandler` |
| `1.19.3` | `SpriteContents`, `SpriteLoader`; JOML replaces `com.mojang.math` |
| `1.20` | `GuiGraphics` |
| `1.20.2` | `mouseScrolled` with 4 numbers; `Screen.render` draws the background; `PlayerSkin` |
| `1.20.3` | `renderSectionLayer` with a `PoseStack` |
| `1.20.5` | `renderSectionLayer` with two matrices; `Gui.renderTitle` and `renderOverlayMessage`; MixinExtras on all loaders; `DyedItemColor` |
| `1.21` | `MeshData`, `ResourceLocation.fromNamespaceAndPath`, `DeltaTracker` |
| `1.21.2` | `SkyRenderer`, frame graph, `CloudRenderer`, static `computeFogColor`, `EquipmentLayerRenderer` |
| `1.21.4` | `TextureContents.load`, `ReloadableTexture`; no `SimpleTexture.doLoad` or `HttpTexture`; `EquipmentClientInfo` |
| `1.21.5` | `GpuDevice`, `RenderPass`, `RenderPipeline`; no `VertexBuffer` |
| `1.21.6` | `GpuTextureView`, `fog.FogRenderer`, `Lighting.setupFor`, uniform buffers |
| `1.21.9` | Input event objects (`KeyEvent`, `MouseButtonEvent`), `extractShadow` |
| `1.21.10` | `writeToTexture` with a `ByteBuffer`; `grabOrReleaseMouse` takes a `Window` |
| `1.21.11` | `Identifier`, `GpuSampler`, render pass into mip levels above 0, padded atlas sprites |
| `26.1` | Render state extraction, `CardinalLighting`, new pipeline builder states |
| `26.2` | `Gui.screen()`, `Hud`, `GpuFormat`, `GpuQueryPool`, reversed depth buffer |
| `26.3` | `com.mojang.renderpearl.api`, `executeSolid`, SDL window and input |

## Compat mods in dev runs

Pass `-Pcompat=sodium|embeddium|rubidium|iris|oculus` to a modern `runClient` task (or `--compat` to `python -m tools harness`) to include that mod in the dev run. Pinned versions live in `modern/versions/<v>/gradle.properties`.

- Sodium runs on Fabric 1.16.5-26.3 and NeoForge 1.21.1+; Embeddium on Forge 1.16.5, 1.18.2, 1.19.2, 1.20.1, and NeoForge 1.20.4; Rubidium on Forge 1.16.5-1.20.1 (excluding 1.17.1); Oculus on Forge 1.20.1. Forge 1.17.1 and 1.20.4 have no Embeddium or Rubidium. Embeddium fails to boot on NeoForge 1.20.6 and 1.21.4 due to a missing lambda target in its `ClientLevel` mixin.
- Sodium 0.3 and 0.4 (1.17.1-1.19.2) require an explicit `joml_version` in dev because Loom drops the nested jar. On 1.16.5, Fabric API is excluded from Sodium 0.2 to prevent pulling in a second Fabric Loader.
- Iris dev runs work on Fabric 1.21.4, 1.21.5, 1.21.11, 26.1, 26.2, and 26.3 (1.21.4 pins Sodium 0.6.13 + Iris 1.8.8); other targets run Sodium only.
- Sodium 0.6.13 does not start in NeoForge 1.21.5 dev runs because it requires the Fabric rendering API.
- `lwjgl_version` pins the game's exact LWJGL version (3.3.1 on 1.20.1, 3.3.2 on 1.20.4, 3.3.3 on 1.20.6) because Sodium 0.5 refuses to start otherwise.
- NeoForge 1.21.1 pins Sodium 0.6.13 because the NeoForge dev runtime loads the 0.8.13 jar only as a library rather than a mod.
- NeoForge 1.20.5+ and 26.x load compat jars unremapped because remapping strips the jar-in-jar metadata Sodium relies on.
- Under `--compat`, `python -m tools harness` disables NeoForge's Blaze3D validation layer (`enableB3DValidationLayer`) because Sodium 0.8.14 on NeoForge 1.21.11 casts a texture that the validation layer wraps.
