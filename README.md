# <img src="core/src/main/resources/albedo-icon.png" alt="" width="40" height="40" align="absmiddle"> Albedo

A client-side Minecraft mod that changes the color of the world: blocks, water, mobs, players, particles and the sky. Make a texture one flat color, tint it, turn it gray or hide it. Resource packs and the blocks of other mods work too.

![A world in three Albedo profiles](modrinth/header.png)

## Install

Take the jar for your Minecraft version and loader from [Modrinth](https://modrinth.com/mod/albedo) or [GitHub](https://github.com/wvvern/albedo/releases) and put it in your `mods` folder. Fabric API is not needed.

| Loader | Minecraft |
|--------|-----------|
| Fabric | 1.16.5, 1.17.1, 1.18.2, 1.19 to 1.20.1, 1.20.3 to 1.21.11, 26.1 to 26.3 |
| Quilt | Fabric jar, up to 1.21.11 |
| NeoForge | 1.20.4, 1.20.6, 1.21.1, 1.21.3 to 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 |
| Forge | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4 |

## Use

Press `F9` in a game and choose Albedo, or open it from Mod Menu or the mods list. Pick a built-in profile, then change what you like; your first edit makes a copy of it.

- Each kind of texture has its own page, and single textures can be exceptions.
- The sky is built from layers, such as stars, clouds and auroras.
- Players can wear the color of their team.
- The World page can hide titles, boss bars, the scoreboard, name tags and armor.
- A server can have its own profile, or none.

`F6` turns Albedo on and off, and `F7` goes to the next profile. Settings are in `config/albedo/config.json`; an edit of the file loads within a second.

## Limits

- Some servers forbid full brightness (Always bright) or team colors. Check their rules; you can turn Albedo off for a server.
- With a shader pack, the pack usually decides the sky and the light.
- OptiFine works on 1.8.9 only. Custom skies need its Sky option on.
- From 1.21.2 on, clouds can be hidden but not recolored.

## License

[Apache 2.0](LICENSE). The menu uses the font [Geist](core/src/main/resources/dev/albedo/settingsui/internal/draw/LICENSE-Geist.txt) (OFL 1.1) and icons from [Lucide](core/src/main/resources/dev/albedo/settingsui/internal/draw/LICENSE-Lucide.txt) (ISC and MIT).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft. Not related to the 2017 mod Albedo by elucent.

To work on the code, read [ARCHITECTURE.md](ARCHITECTURE.md) and [RULES.md](RULES.md).
