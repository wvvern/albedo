# Changelog

## 1.2.0+mc26.4

Compatibility release for Minecraft 26.4 and 26.4.1 on Fabric and NeoForge. Older Minecraft versions are unchanged from `v1.2.0`.

- compat: Support Minecraft 26.4 and 26.4.1 on Fabric and NeoForge (Vulkan and OpenGL, improved fog, Sodium, and Iris)

## 1.2.0

- feat: Add the Totality theme with a moving solar eclipse sky
- feat: Add an eclipse layer to the sky editor with corona size, corona brightness, and optional extra moons
- feat: Combine sky quality into one Sky tab setting with Low, High, and Shader options, defaulting to High
- feat: Rename Sharp sky quality to Shader and switch existing Sharp users to High
- feat: Add a 10% to 100% resolution slider for Shader quality
- feat: Start fresh installs with the mod off and turn it on when picking a profile
- feat: Add a None (Vanilla) entry to the profile list and mark built-in profiles
- feat: Use the Meteors sky for the Prismatic theme
- feat: Add an Edit look button when choosing textures for a group
- fix: Correct rainbow colors on distant blocks (1.8.9-1.21.10)
- fix: Prevent broken or malicious imported profiles from freezing the game

## 1.1.2

- fix: Replace JMX cross-mod menu sharing with Fabric `ObjectShare`, Mixin `IGlobalPropertyService`, and legacy `Launch.blackboard`, remove reflective `GuiGraphics` field lookup in favor of a Mixin accessor, and store the bundled settings-ui font table uncompressed
- fix: Guard optional Iris, Oculus, OptiFine, and Sodium Extra compatibility probes behind mod-loaded checks and align `26.1+` mixin compatibility level to `JAVA_25`
- fix: Omit redundant `"Blocks - "` prefix on primary block group rows so subtitles fit cleanly at 640px width
- refactor: Simplify config codec, policy, menu, sky, texture effect, and loader adapter helpers with zero behavior changes

## 1.1.1

- compat: Full shader pack compatibility across Iris, Oculus, and OptiFine (1.8.9 and 1.12.2); Albedo automatically yields sky, fog, and celestials while a shader pack is active, restores your configured sky when shaders turn off, and preserves PBR normal and specular maps (`_n`/`_s`)
- compat: Support OptiFine on Minecraft 1.12.2 alongside 1.8.9, including multitexture and 3x-stride shader sprites, shadow-pass guards, and tint/shading hooks
- fix: Hide grass and flowers now takes priority over block groups across all built-in themes and custom profiles, stops hiding flower pots, and covers newer plants and flowers across 1.8.9-26.3
- fix: Fix cloud hiding and vanilla fluid shading on 1.8.9 and 1.12.2, full face-shading removal on 26.1+, Sodium 0.5.x block tint removal on 1.20.6, and OpenGL/Vulkan state isolation for fullbright and custom skies

## 1.1.0

- feat: Refresh the in-game settings menu with Frosted Studio Glass styling across all six themes, brighter top borders, and proportional slider knobs
- feat: Rename texture exceptions to Groups, separate the Groups tab with live counts from block/player sub-tabs, pin the Add + Find toolbar at the top with a quiet precedence help button, and add always-visible Move up / Move down controls
- feat: Show per-group texture counts, shadowing warnings with one-click Move to top, reverse-lookup search by texture name, live match counts on Add all, and clearer pattern syntax errors
- feat: Support named custom skies with auto-naming when customizing presets, inline Rename / Save copy controls, and a dedicated sky design picker
- fix: Label built-in solid-leaves groups by theme, add an empty state to Servers, show inline validation errors in Profile rename/import popups, and harden keyboard navigation and text editing

## 1.0.0

Initial release.

- feat: Repaint blocks, fluids, signs, cracks, items, mobs, players, particles (including item bits), and weather with flat, tint, average, grayscale, or hidden styles, plus stackable bevel, outline, opacity, and GPU-animated rainbow effects
- feat: Layered GPU-rendered custom sky editor with gradients, glows, noise, fractals, stars, diffraction spikes, galaxies, deep fields, meteors, auroras, filters, masks, axial rotation, star trails, and six built-in presets
- feat: Built-in profiles (`quake-white`, `quake-black`, `minimal`, `pastel`, `prismatic`, `blue-hour`, `bedwars`, `woodblock`, `october`), per-texture glob/regex exceptions, JSON import/export, and per-server profile rules
- feat: Team coloring for player skins, armor, and capes
- feat: World toggles for fullbright, block shading, grass and flowers, entity shadows, player armor/capes, titles, action bar, boss bars, scoreboard, and name tags
- feat: Shared in-game settings menu (`F9`, Mod Menu, and Forge mods list) with live texture previews, color picker, undo, per-setting reset, keyboard navigation, quick toggle (`F6`), profile cycle (`F7`), and live config hot-reload
- compat: Supports Minecraft 1.8.9, 1.12.2, 1.16.5-1.21.11, and 26.1-26.3 across Fabric, Quilt, Forge, and NeoForge, plus Sodium, Embeddium, Rubidium, Vulkan (26.2+), Iris (shaders off), and OptiFine (1.8.9)
