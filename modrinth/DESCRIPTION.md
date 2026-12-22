# Albedo

Repaint Minecraft. Give blocks, water, mobs, players, particles, and the sky any color you want, or hide HUD and world elements you don't need. Works with resource packs and other mods.

![Minecraft world shown in three Albedo profiles](https://raw.githubusercontent.com/wvvern/albedo/master/modrinth/header.png)

## Usage

Albedo starts off. Press `F9` in-game and select Albedo, or open it from Mod Menu or the mods list, and pick a built-in profile to turn it on; your first edit automatically duplicates it into an editable copy.

- Each texture category has its own page, and individual textures can override it.
- Build custom skies from layers such as stars, clouds, auroras, and a solar eclipse, in Low, High, or Shader quality.
- Tint player skins, armor, and capes to match team colors.
- Turn on Fullbright, or hide titles, boss bars, the scoreboard, name tags, and armor, from the World page.
- Assign a dedicated profile per server, or disable Albedo on specific servers.

`F6` toggles Albedo on and off, and `F7` cycles profiles. Settings are stored in `config/albedo/config.json`.

## Limits

- Some multiplayer servers ban Fullbright or team coloring. Check server rules; you can disable Albedo per server. Fullbright is off by default, but some built-in profiles turn it on.
- Solid blocks stay solid: a hidden one turns black, not see-through.
- When using a shader pack, the shader usually overrides sky and lighting.
- OptiFine is supported on 1.8.9 and 1.12.2 (enable OptiFine's Sky option for custom skies).
- Clouds can be hidden but not recolored.

## Versions

| Loader | Minecraft |
|--------|-----------|
| Fabric | 1.16.5, 1.17.1, 1.18.2, 1.19 to 1.20.1, 1.20.3 to 1.21.11, 26.1 to 26.3 |
| Quilt | Fabric jar, 1.16.5 to 1.21.11 |
| NeoForge | 1.20.4, 1.20.6, 1.21, 1.21.1, 1.21.3 to 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 |
| Forge | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4 |

Fabric API is not required.

## Source

Source code and issue tracker are on [GitHub](https://github.com/wvvern/albedo) under Apache 2.0.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft. Not related to the 2017 mod Albedo by elucent.
