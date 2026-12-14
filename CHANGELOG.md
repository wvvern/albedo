# Changelog

## Unreleased

- feat: Add a new settings menu, the same for all mods that use it: pages for each kind of texture with a large live preview of your own textures in the chosen look, lists that you put in order by dragging, and full use with the keyboard
- feat: Open the menu with F9 as one shared key for all mods with this menu, which is now in the key binds of the game. If you had another key for the menu, it moves there once
- feat: Open the menu from the mod list of Forge 1.8.9 and 1.12.2 too
- feat: Undo every step in the menu, also a deleted profile, exception, or sky, and reset a single setting to the value of the built-in profile
- feat: Keep a ready-made sky as it is when you edit it: your sky is a new one beside it, and a sky of your own can be deleted
- feat: Add the built-in profile prismatic: white blocks with a rainbow that runs along their edges, under the Dusk sky
- feat: Add four built-in themes: blue-hour (lamps at dusk), bedwars (black and white, where only what matters has color), woodblock (a Japanese ink print), and october (a crisp autumn day)
- feat: Add a Teams tab on the Players page that gives the skin, armor, and cape of each player the color of their team, with your own color for each of the 16 team colors and a filter for players, parts, and colors
- feat: Add World switches that hide the text servers put on your screen: titles, the action bar, boss bars, and the scoreboard. The action bar switch also hides the game's own messages there, such as jukebox and dismount hints
- feat: Add a Hide name tags switch, which is off until you turn it on and hides the names and scores above players. Holograms and the names of mobs stay; server NPCs that are player entities lose their own tag
- feat: Hide armor also hides blocks, heads, banners, and other items that players wear on their head, such as the glass some servers put there
- feat: Add a Recolor item bits switch on the Particles page, so snowball hits, food crumbs, and block breaking bits use the Particles look while items and blocks keep their own
- feat: Add an outline and the rainbow along the edges to signs, paintings, banners, and item frames. Signs on 1.8.9 and 1.12.2 can have the rainbow now too
- feat: Add one color picker for every color setting, which opens over the page with a saturation and brightness square, a hue strip, and exact 0-255 boxes for red, green, blue, and opacity
- feat: List items and blocks in the Particles search, and find particle textures by the name of the particle, such as smoke or redstone
- feat: Keep settings from a newer version of Albedo in the config file, and name them in the log, in place of refusing the whole file. Versions 1.0.1 and older still refuse a file that uses new settings, such as a new copy of a built-in profile
- fix: Give signs on 26.2 and newer the look of the signs, where they had the look of the blocks. An exception of the blocks for signs has no effect there now: make it on the Signs tab
- fix: Keep each config file that has a syntax error as its own copy, and say "Not saved" when the settings could not be saved
- fix: Keep the Chroma speed, color, light, and edge settings of a look whose Chroma is at 0, where a restart set them back
- fix: Let the game close when the rainbow is on, where it could hang after Quit, such as on NeoForge 1.21.10
- fix: Move the rainbow of the cracks on a block that breaks, where it stood still from 1.15 on, and in their preview
- fix: Show smoke, dust, and all other particles in the color of the Particles look, because the game darkened or colored them on top of it
- fix: Keep the true color of specks in a recolored texture: quartz stays white and gold stays gold, where they turned cyan and lime
- fix: Darken the fog as much as the custom sky at dusk and at night, so far hills no longer glow in front of it
- fix: Show the Dusk sky in its full colors at each time of day, where it was almost black at night under the stars of the game. A sky from before keeps Dark at night until you choose Dusk again
- fix: Show each ready-made sky as it was made, where it took over the star trails and the turning of the sky before it
- feat: Name each switch on the World page for what it hides, such as Hide titles, so that on means hidden. Your settings stay as they are
- feat: Show each change in the world while the menu is open
- fix: Change to another sky without the sky of the game in between, and on 26.3 without a blurred one between two custom skies
- fix: Keep opaque blocks opaque: a hidden or see-through grass block is black or in its full color, as other blocks are, where you saw caves through it
- feat: Set the opacity of a color with its own slider on the pages of the textures
- feat: Copy an exception or a layer of the sky, and hide a layer with one click
- fix: Keep the layers of a custom sky within reach in a small window
- fix: Put the sword sweep of 1.12.2 under Particles, as on later versions, and list its damage, end rod, and totem particles by name
- fix: Keep the old settings when the game stops while it saves them, and refuse a profile whose text nests too deep in place of a crash
- fix: Stop a slider from following the mouse after a very fast click on it
- fix: Stop the mod list of Forge 1.16.5-1.19.2 from crashing the game when you select Albedo
- fix: Show the icon of Albedo in the mod list of NeoForge 26.2 and later
- fix: Delete the settings screen's sky preview textures only once on 1.16.5-1.19.4, so reopening the screen cannot remove another texture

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
