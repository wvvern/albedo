# Albedo

![Alien planet scene, minimal profile with Galaxy sky, and quake-black](https://raw.githubusercontent.com/wvvern/albedo/master/modrinth/header.png)

Albedo is a client-side mod for recoloring blocks, fluids, mobs, skies, and the rest of the world. Flatten textures to solid colors for a clean look, or tint them while keeping their original detail.

Because textures are processed as they load, modded blocks and resource packs work out of the box.

## Features

### World & Textures

- **Profiles:** Start from built-in presets (`quake-white`, `quake-black`, `minimal`, `pastel`, `prismatic`, `blue-hour`, `bedwars`, `woodblock`, `october`) or create your own. Import and export profiles as JSON.
- **Categories:** Style blocks, fluids, items, mobs, players, particles, weather, and more independently: solid color, recolor, average color, grayscale, or hidden.
- **Team colors:** Give players the color of their team, with your own color for each team and a filter for enemies, parts, and colors.
- **Effects:** Add block edge bevels, shape outlines on blocks and items, or animated rainbow chroma across full textures or edges.
- **Groups:** Match specific textures with glob patterns (e.g. `dirt`, `grass_block*`) to give them their own look.

### Custom Skies

- **Layered editor:** Stack gradients, horizon glows, clouds, stars, galaxies, deep fields, meteors, and auroras with post-processing filters like blur and bloom.
- **Presets:** Visual preset gallery with Dusk, Nebula, Galaxy, Meteors, Aurora, and Trails.
- **Stars & motion:** Realistic star colors, diffraction spikes, twinkle, axial sky rotation, and optional star trails.
- **GPU-rendered:** Evaluated per pixel on the GPU so skies stay crisp at any FOV or zoom.

### Controls & Per-Server Profiles

- **Per-server rules:** Automatically switch profiles or disable Albedo on specific servers.
- **World toggles:** Fullbright, shading, foliage visibility, entity shadows, player armor (with elytra and any block or item worn on the head), player capes, and player name tags.
- **Server text:** Hide titles, the action bar, boss bars, or the scoreboard, each with its own switch. The action bar switch also hides the game's own messages there, such as jukebox and dismount hints.
- **Keybinds:** `F9` opens settings, `F6` toggles Albedo, `F7` cycles profiles.

## Supported Versions

| Loader   | Minecraft |
|----------|-----------|
| Fabric   | 1.16.5, 1.17.1, 1.18.2, 1.19-1.20.1, 1.20.3-1.21.11, 26.1-26.3 |
| Quilt    | 1.16.5, 1.17.1, 1.18.2, 1.19-1.20.1, 1.20.3-1.21.11 |
| NeoForge | 1.20.4, 1.20.6, 1.21, 1.21.1, 1.21.3-1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 |
| Forge    | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4 |

Fabric API is not required. On Quilt, use the Fabric jar.

## Compatibility

- **Sodium, Embeddium, Rubidium:** Fully supported.
- **Vulkan (26.2+):** Supported alongside OpenGL.
- **OptiFine (1.8.9):** Supported. Enable OptiFine's Sky option to see custom skies; with OptiFine shaders active, the sky stays vanilla. OptiFine on newer versions is unsupported.
- **Iris:** Works with shaders off. With shaders active, shader packs generally override the sky and lighting.

## Known Limitations

- On 1.21.2 and newer, clouds can only be hidden rather than recolored.
- Hiding foliage also hides the inventory icons for those plants.

## Source & License

Source code and issue tracker on [GitHub](https://github.com/wvvern/albedo). Licensed under Apache 2.0.

Not affiliated with the 2017 Albedo colored-lighting mod by elucent.
