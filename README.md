# <img src="docs/icon.png" alt="" width="38" height="40" align="absmiddle"> Albedo

[![CI](https://github.com/wvvern/albedo/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/wvvern/albedo/actions/workflows/ci.yml)
[![Modrinth version](https://img.shields.io/modrinth/v/albedo?logo=modrinth&label=modrinth)](https://modrinth.com/mod/albedo)
[![Modrinth downloads](https://img.shields.io/modrinth/dt/albedo?logo=modrinth&label=downloads)](https://modrinth.com/mod/albedo)

Albedo is a client-side Minecraft mod for recoloring blocks, fluids, mobs, skies, and the rest of the world. Flatten textures to solid colors for a clean look, or tint them while keeping their detail.

Because textures are processed as they load, modded blocks and resource packs work out of the box.

![Alien planet scene, minimal profile with Galaxy sky, and quake-black](modrinth/header.png)

## Features

### World & Textures

- **Profiles:** Start from built-in presets (`quake-white`, `quake-black`, `minimal`, `pastel`, `prismatic`, `blue-hour`, `bedwars`, `woodblock`, `october`) or create your own. Profiles can be imported and exported as JSON.
- **Looks:** Give blocks, fluids, items, mobs, players, particles, weather, and more a look of their own: one flat color, a tint that keeps the detail, the average color of each texture, gray, or hidden.
- **Item and block bits:** Let snowball hits, food crumbs, and block breaking bits follow the Particles look with one switch.
- **Team colors:** Give players the color of their team, with your own color for each team and a filter for enemies, parts, and colors. Lobbies that color names by rank show those colors too; turn single colors off, or use a per-server rule.
- **Effects:** Add a raised edge to blocks, an outline to blocks and items, or a rainbow that moves over whole textures or only along their outlines.
- **Exceptions:** Choose textures from a list with a search, or with patterns (e.g. `dirt`, `grass_block*`), and give them their own look.

### Custom Skies

- **Layered editor:** Combine gradients, horizon glows, clouds, stars, galaxies, deep fields, meteors, and auroras with post-processing filters like blur and bloom.
- **Ready-made skies:** Dusk, Nebula, Galaxy, Meteors, Aurora, and Trails. When you edit one, it becomes a sky of your own, which stays until you delete it.
- **Stars & motion:** Realistic star color temperatures, diffraction spikes, twinkle, axial sky rotation, and optional star trails.
- **GPU-rendered:** Evaluated per pixel on the GPU so skies stay crisp at any FOV or zoom.

### Menu, World & Servers

- **Servers:** Choose a profile for each server, such as `play.example.com`, or turn Albedo off there.
- **World toggles:** Fullbright, smooth/directional shading, foliage visibility, entity shadows, player armor (with elytra and any block or item worn on the head), player capes, and player name tags.
- **Server text:** Hide titles, the action bar, boss bars, or the scoreboard, each with its own switch. The action bar switch also hides the game's own messages there, such as jukebox and dismount hints.
- **Settings menu:** `F9` opens it in a game, and so do Mod Menu and the mods list of Forge and NeoForge. The key is "Mod settings" in the controls of the game, and it is the same for all mods with this menu.
- **Pages:** Profiles, Blocks, Items, Particles, Mobs, Players, Sky, World, Changes, and Keys. Most pages show your own textures in the look that you choose.
- **Changes and Undo:** One page lists what you changed in a built-in profile, each with its own Reset, and Undo takes back one step after the other.
- **Keys:** `F6` turns Albedo on and off, `F7` changes to the next profile. Both can be changed on the Keys page.

## Installation

Download the jar for your Minecraft version and loader from [Modrinth](https://modrinth.com/mod/albedo) or [GitHub Releases](https://github.com/wvvern/albedo/releases) and drop it into your `mods/` folder. Fabric API is not required. On Quilt, use the Fabric jar.

| Minecraft | Fabric | Quilt | NeoForge | Forge | Fabric jar also supports |
|-----------|:------:|:-----:|:--------:|:-----:|--------------------------|
| 1.8.9     |        |       |          | Yes   |                          |
| 1.12.2    |        |       |          | Yes   |                          |
| 1.16.5    | Yes    | Yes   |          | Yes   |                          |
| 1.17.1    | Yes    | Yes   |          | Yes   |                          |
| 1.18.2    | Yes    | Yes   |          | Yes   |                          |
| 1.19.2    | Yes    | Yes   |          | Yes   | 1.19, 1.19.1             |
| 1.19.4    | Yes    | Yes   |          | Yes   | 1.19.3                   |
| 1.20.1    | Yes    | Yes   |          | Yes   | 1.20                     |
| 1.20.4    | Yes    | Yes   | Yes      | Yes   | 1.20.3                   |
| 1.20.6    | Yes    | Yes   | Yes      |       | 1.20.5                   |
| 1.21.1    | Yes    | Yes   | Yes      |       | 1.21                     |
| 1.21.3    | Yes    | Yes   | Yes      |       | 1.21.2                   |
| 1.21.4    | Yes    | Yes   | Yes      |       |                          |
| 1.21.5    | Yes    | Yes   | Yes      |       |                          |
| 1.21.8    | Yes    | Yes   | Yes      |       | 1.21.6, 1.21.7           |
| 1.21.10   | Yes    | Yes   | Yes      |       | 1.21.9                   |
| 1.21.11   | Yes    | Yes   | Yes      |       |                          |
| 26.1.2    | Yes    |       | Yes      |       | 26.1, 26.1.1             |
| 26.2      | Yes    |       | Yes      |       |                          |
| 26.3      | Yes    |       | Yes      |       |                          |

The NeoForge 1.21.1 jar also runs on 1.21.

## Configuration

Settings and keybinds are stored in `config/albedo/config.json`. Changes made on disk hot-reload automatically within a second, and syntax errors are reported in-game.

A setting that your version of Albedo does not know has no effect, is named in the log, and stays in the file. If the file has a syntax error, the next save in the game first copies it to `config.invalid.json`.

```json
{
  "activeProfile": "my-profile",
  "servers": { "play.example.com": "quake-black" },
  "profiles": {
    "my-profile": {
      "fullbright": true,
      "blocks": {
        "mode": "solid",
        "color": "#FFFFFF",
        "groups": [{ "name": "Ground", "match": ["dirt", "grass_block*"], "color": "#7A5C3A" }]
      },
      "clouds": { "mode": "hidden" }
    }
  }
}
```

## Compatibility

- **Sodium, Embeddium, Rubidium:** Fully supported.
- **Vulkan (26.2+):** Supported alongside OpenGL.
- **OptiFine (1.8.9):** Supported. Enable OptiFine's Sky option to use custom skies; with OptiFine shaders active, the sky falls back to vanilla. OptiFine on newer versions is unsupported.
- **Iris:** Works with shaders off. With shaders active, shader packs generally override the sky and lighting; on 1.17.1-1.21.5, custom skies and sky fog stay vanilla while a shader pack is enabled.

## Known Limitations

- On 1.21.2 and newer, clouds can only be hidden rather than recolored.
- Hiding foliage also hides the inventory icons for those plants.
- The rainbow does not move on mobs, players, and other textures that are not part of an atlas.
- Some servers do not allow Fullbright or team colors. Check their rules; Albedo can be turned off per server.

## Development

See [docs/](docs/) for architecture notes, build instructions, and release documentation.

## License

Apache License 2.0. See [LICENSE](LICENSE).

Not affiliated with the 2017 Albedo colored-lighting mod by elucent.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
