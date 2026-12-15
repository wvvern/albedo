# Changelog

## 1.1.0

- feat: Add a new settings menu, shared with the other mods that use it, with a live preview of your own textures, Undo, a reset for each setting, and full use with the keyboard
- feat: Open the menu with `F9`, now a key bind of the game, also from the mods list of Forge 1.8.9 and 1.12.2
- feat: Add the built-in profiles prismatic, blue-hour, bedwars, woodblock and october
- feat: Add a Teams tab that gives the skin, armor and cape of each player the color of their team
- feat: Add Hide titles, Hide action bar, Hide boss bars, Hide scoreboard and Hide name tags on the World page
- feat: Hide armor also hides what players wear on their head
- feat: Add Recolor item bits, so snowball hits, food crumbs and block breaking bits take the Particles look
- feat: Add an outline and the rainbow to signs, paintings, banners and item frames
- feat: Add a color picker and an opacity slider for every color
- feat: Copy exceptions and sky layers; a built-in sky stays as it is when you edit it
- feat: Keep settings from a newer version of Albedo in place of refusing the whole file
- fix: Show particles, fog and the Dusk sky in their real colors
- fix: Give signs on 26.2 and newer the look of the Signs tab
- fix: Keep opaque blocks opaque, so you no longer see caves through a hidden grass block
- fix: Move the rainbow on breaking blocks from 1.15 on
- fix: Let the game close with the rainbow on, and stop the Forge 1.16.5-1.19.2 mods list from crashing on Albedo
- fix: Keep your settings when the game stops while it saves, and keep a broken config file as a copy

## 1.0.1

- feat: Update mod icon to 64x64 pixel art with chroma edges

## 1.0.0

First stable release.

- feat: Paint blocks, fluids, items, mobs, players, particles, and weather with solid colors, recoloring, average color, grayscale, or hidden modes
- feat: Stackable bevel, shape outline, and GPU-animated chroma effects (full texture or edge-only)
- feat: Layered GPU-rendered custom sky editor with gradients, glows, clouds, stars, galaxies, deep fields, meteors, auroras, filters, axial rotation, star trails, and six built-in presets
- feat: Built-in profiles (`quake-white`, `quake-black`, `minimal`, `pastel`), custom texture groups with glob/regex matching, JSON import/export, and per-server profile rules
- feat: World toggles for fullbright, shading, foliage visibility, entity shadows, player armor, and player capes
- feat: In-game settings UI (`F9`), quick toggle (`F6`), profile cycle (`F7`), and live config hot-reload
- compat: Supports Minecraft 1.8.9, 1.12.2, 1.16.5-1.21.11, and 26.1-26.3 across Fabric, Quilt, Forge, and NeoForge, plus Sodium, Embeddium, Rubidium, Vulkan (26.2+), Iris (shaders off), and OptiFine (1.8.9)

## 0.9.1

- fix: Exclude remaining development shaders and test code from release jars

## 0.9.0

- feat: Add author, Modrinth, source, and issue tracker metadata to mod lists
- fix: Strip development test harness classes from release jars and separate bundled Mixin licenses on 1.8.9 and 1.12.2

## 0.8.1

- fix: Prevent crash on Apply when running with Sodium Extra on 1.21.11+

## 0.8.0

- feat: Align bright star diffraction spikes to a uniform angle and add a Screen spikes option for sharp rendering
- fix: Remove seam discontinuity on chroma edge outlines

## 0.7.4

- fix: Keep animated chroma working after resource pack reloads on 1.8.9 and 1.12.2
- fix: Prevent rare crash when custom skies fall back to baked textures

## 0.7.3

- feat: Draw outlines around actual silhouettes for plants, rails, ladders, and items
- feat: Add edge-only chroma mode and Player cape toggle; hide player elytra with Player armor
- feat: Restrict chroma to atlas-backed categories where animation runs smoothly
- fix: Refresh hotbar and inventory item icons immediately on 1.21.6+ after style changes
- fix: Keep Albedo disabled on a server after removing its rule during the same session

## 0.7.2

- feat: Add Player armor toggle on the World page
- fix: Merge server profile selection and disable option into one selector
- fix: Hide chroma speed controls on non-animated categories and keep mob armor trims static

## 0.7.1

- fix: Render full-sphere skies when rotation is enabled and fill below-horizon gradients on Dusk and Aurora presets
- fix: Reset sky rotation when switching from a rotating preset like Trails to a still preset

## 0.7.0

- feat: Replace sky preset buttons with a visual preview gallery
- feat: Add Deep field layer, Galaxy detail/animation controls, and improved Aurora curtains
- fix: Allow closing settings with Esc after switching sky style from a layer page

## 0.6.2

- fix: Apply profile colors to foliage and water properly with Sodium, Embeddium, and Rubidium across 1.16.5-1.20.6
- compat: Support Quilt on 1.16.5-1.21.11 via the Fabric jar

## 0.6.1

- fix: Support sharp custom skies and animated chroma on the 26.2 Vulkan backend

## 0.6.0

- compat: Expand release matrix across Fabric, Forge, NeoForge, and minor versions from 1.12.2 through 26.2
- compat: Lower minimum Fabric Loader requirement to 0.15.0 and keep vanilla sky/fog under Iris shaders on 1.21.1
- fix: Fix flat sky rendering on NeoForge 1.21.11 and pastel water surfaces on 26.3

## 0.5.1

- feat: Increase maximum chroma animation speed and speed up pastel chroma
- fix: Fix chroma mipmap artifacts on 1.21.11 and NeoForge 26.3
- fix: Fix settings text input on 26.3, AltGr input on 1.8.9, and Ctrl+A overwrite behavior
- fix: Preserve vanilla underwater, lava, powder snow, and blindness sky/fog behavior and refresh clouds immediately on profile change

## 0.5.0

- feat: Reintroduce GPU-accelerated animated chroma with Speed, Vivid, and Bright controls
- feat: Enable slow real-time sky rotation by default
- perf: Render custom skies 2-4x faster with depth culling and faster star trails
- fix: Smooth aurora curtains, fix hourly animation wraps, and prevent 1.8.9 VBO crashes
- compat: Fall back to static chroma on 1.8.9 when OptiFine AF/AA is active

## 0.4.1

- feat: Add realistic star colors, diffraction spikes, twinkle, cloud pulse, Meteors and Aurora layers, and axial sky rotation with star trails
- fix: Fix sharp-sky clipping, horizon seams, and 26.3/1.21.11 startup crashes
- compat: Support custom skies with OptiFine on 1.8.9 when OptiFine Sky is enabled
- config!: Temporarily remove chroma effect; switch pastel profile to soft block tints

## 0.4.0

- feat: Add GPU sharp sky rendering, full-sphere sky toggle, animated chroma controls, and collapsible Effects section
- fix: Fix mouse clicks in settings UI on 26.3

## 0.3.0

- feat: Add layered custom sky editor with presets (Dusk, Nebula, Galaxy), filters, masks, transforms, and live preview
- feat: Add chroma, bevel, and outline effects, pastel profile, and downloaded player skin recoloring
- config!: Remove Image texture mode in favor of resource packs

## 0.2.0

- feat: Add per-server profile rules, Recolor mode with Detail/Colors/Light sliders, and live reload diagnostics
- fix: Back up invalid config files on error and keep texture/group edits synchronized during reloads

## 0.1.0

- feat: Initial release with profile presets, category styling, texture groups, settings UI (`F9`), hotkeys (`F6`/`F7`), world toggles, and instant texture repainting
- compat: Support Minecraft 1.8.9, 1.21.1, 1.21.11, and 26.3 with Sodium, Embeddium, and OptiFine
