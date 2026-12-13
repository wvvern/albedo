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
- **Categories:** Style blocks, fluids, items, mobs, players, particles, weather, and more independently: solid color, recolor, average color, grayscale, or hidden.
- **Item and block bits:** Let snowball hits, food crumbs, and block breaking bits follow the Particles look with one switch.
- **Team colors:** Give players the color of their team, with your own color for each team and a filter for enemies, parts, and colors. Lobbies that color names by rank show those colors too; turn single colors off, or use a per-server rule.
- **Effects:** Add subtle block edge bevels, shape outlines on blocks and items, or animated rainbow chroma across full textures or edges.
- **Groups:** Match specific textures with glob patterns (e.g. `dirt`, `grass_block*`) to give them their own look.

### Custom Skies

- **Layered editor:** Combine gradients, horizon glows, clouds, stars, galaxies, deep fields, meteors, and auroras with post-processing filters like blur and bloom.
- **Presets:** Built-in visual gallery with Dusk, Nebula, Galaxy, Meteors, Aurora, and Trails.
- **Stars & motion:** Realistic star color temperatures, diffraction spikes, twinkle, axial sky rotation, and optional star trails.
- **GPU-rendered:** Evaluated per pixel on the GPU so skies stay crisp at any FOV or zoom.

### Controls & Per-Server Profiles

- **Per-server rules:** Automatically switch profiles or disable Albedo on specific servers.
- **World toggles:** Fullbright, smooth/directional shading, foliage visibility, entity shadows, player armor (with elytra and any block or item worn on the head), player capes, and player name tags.
- **Server text:** Hide titles, the action bar, boss bars, or the scoreboard, each with its own switch. The action bar switch also hides the game's own messages there, such as jukebox and dismount hints.
- **Keybinds:** `F9` opens settings, `F6` toggles Albedo, `F7` cycles profiles.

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

A setting that your version of Albedo does not know has no effect, is named in the log, and stays in the file. A file with a syntax error is never overwritten, so changes in the menu are not saved until you correct or delete it.

```json
{
  "activeProfile": "my-profile",
  "servers": { "hypixel.net": "quake-black" },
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

## Development

See [docs/](docs/) for architecture notes, build instructions, and release documentation.

## License

Apache License 2.0. See [LICENSE](LICENSE).

Not affiliated with the 2017 Albedo colored-lighting mod by elucent.
