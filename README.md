# <img src="core/src/main/resources/albedo-icon.png" alt="" width="40" height="40" align="absmiddle"> Albedo

Repaint Minecraft. Give blocks, water, mobs, players, particles, and the sky any color you want, or hide HUD and world elements you don't need. Works with resource packs and other mods.

![Minecraft world shown in three Albedo profiles](modrinth/header.png)

## Install

Download the jar for your Minecraft version and loader from [Modrinth](https://modrinth.com/mod/albedo), [CurseForge](https://www.curseforge.com/minecraft/mc-mods/albedo-world-painter), or [GitHub Releases](https://github.com/wvvern/albedo/releases) and drop it in your `mods` folder.

| Loader | Minecraft |
|--------|-----------|
| Fabric | 1.16.5, 1.17.1, 1.18.2, 1.19.x, 1.20.x, 1.21.x, 26.1 to 26.4 |
| Quilt | 1.16.5 to 1.21.x (Fabric jar) |
| NeoForge | 1.20.4, 1.20.6, 1.21.x, 26.1 to 26.4 |
| Forge | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.x, 1.20.1, 1.20.4 |

## Usage

Albedo starts off. Press `F9` in-game and select Albedo, or open it from Mod Menu or the mods list, and pick a built-in profile to turn it on. Your first edit makes an editable copy.

- Each texture category has its own page, and individual textures can override it.
- Build custom skies from layers like stars, clouds, auroras, and a solar eclipse, in Low, High, or Shader quality.
- Tint player skins, armor, and capes to match team colors.
- Turn on Fullbright, or hide titles, boss bars, the scoreboard, name tags, and armor, from the World page.
- Set a profile per server, or disable Albedo on specific servers.

`F6` toggles Albedo on and off, and `F7` cycles profiles. Settings are stored in `config/albedo/config.json`.

## Limits

- Some multiplayer servers ban Fullbright or team coloring. Check server rules first. You can disable Albedo per server. Fullbright is off by default, but some built-in profiles turn it on.
- Hiding a solid block turns it black instead of see-through.
- When using a shader pack, the shader usually overrides sky and lighting.
- With OptiFine, turn on its Sky option to see custom skies.
- Clouds can be hidden but not recolored.

## License

[Apache 2.0](LICENSE). The settings UI uses the [Geist](core/src/main/resources/dev/albedo/settingsui/internal/draw/LICENSE-Geist.txt) font (OFL 1.1) and [Lucide](core/src/main/resources/dev/albedo/settingsui/internal/draw/LICENSE-Lucide.txt) icons (ISC and MIT).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft. Not related to the 2017 mod Albedo by elucent.

For build instructions and internals, see [ARCHITECTURE.md](ARCHITECTURE.md) and [RULES.md](RULES.md).
