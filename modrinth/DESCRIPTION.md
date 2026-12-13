# Albedo

![Alien planet scene, minimal profile with Galaxy sky, and quake-black](https://raw.githubusercontent.com/wvvern/albedo/master/modrinth/header.png)

Albedo is a client-side mod for recoloring blocks, fluids, mobs, skies, and the rest of the world. Flatten textures to solid colors for a clean look, or tint them while keeping their original detail.

Because textures are processed as they load, modded blocks and resource packs work out of the box.

## Features

### World & Textures

- **Profiles:** Start from built-in presets (`quake-white`, `quake-black`, `minimal`, `pastel`, `prismatic`, `blue-hour`, `bedwars`, `woodblock`, `october`) or create your own. Import and export profiles as JSON.
- **Looks:** Give blocks, fluids, items, mobs, players, particles, weather, and more a look of their own: one flat color, a tint that keeps the detail, the average color of each texture, gray, or hidden.
- **Team colors:** Give players the color of their team, with your own color for each team and a filter for enemies, parts, and colors.
- **Effects:** Add a raised edge to blocks, an outline to blocks and items, or a rainbow that moves over whole textures or only along their outlines.
- **Exceptions:** Choose textures from a list with a search, or with patterns (e.g. `dirt`, `grass_block*`), and give them their own look.

### Custom Skies

- **Layered editor:** Stack gradients, horizon glows, clouds, stars, galaxies, deep fields, meteors, and auroras with post-processing filters like blur and bloom.
- **Ready-made skies:** Dusk, Nebula, Galaxy, Meteors, Aurora, and Trails. When you edit one, it becomes a sky of your own, which stays until you delete it.
- **Stars & motion:** Realistic star colors, diffraction spikes, twinkle, axial sky rotation, and optional star trails.
- **GPU-rendered:** Evaluated per pixel on the GPU so skies stay crisp at any FOV or zoom.

### Menu, World & Servers

- **Servers:** Choose a profile for each server, such as `play.example.com`, or turn Albedo off there.
- **World toggles:** Fullbright, shading, foliage visibility, entity shadows, player armor (with elytra and any block or item worn on the head), player capes, and player name tags.
- **Server text:** Hide titles, the action bar, boss bars, or the scoreboard, each with its own switch. The action bar switch also hides the game's own messages there, such as jukebox and dismount hints.
- **Settings menu:** `F9` opens it in a game, and so do Mod Menu and the mods list of Forge and NeoForge. The key is "Mod settings" in the controls of the game, and it is the same for all mods with this menu.
- **Pages:** Profiles, Blocks, Items, Particles, Mobs, Players, Sky, World, Changes, and Keys. Most pages show your own textures in the look that you choose.
- **Changes and Undo:** One page lists what you changed in a built-in profile, each with its own Reset, and Undo takes back one step after the other.
- **Keys:** `F6` turns Albedo on and off, `F7` changes to the next profile. Both can be changed on the Keys page.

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
- The rainbow does not move on mobs, players, and other textures that are not part of an atlas.
- Some servers do not allow Fullbright or team colors. Check their rules; Albedo can be turned off per server.

## Source & License

Source code and issue tracker on [GitHub](https://github.com/wvvern/albedo). Licensed under Apache 2.0.

Not affiliated with the 2017 Albedo colored-lighting mod by elucent.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
