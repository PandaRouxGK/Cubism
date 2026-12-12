<p align="center"><img src="src/main/resources/assets/cubism/icon.png" width="160" alt="Cubism logo"></p>

<h1 align="center">Cubism<br>
<a href="https://www.curseforge.com/minecraft/mc-mods/cubism"><img src="https://img.shields.io/badge/CurseForge-Cubism-F16436?logo=curseforge&logoColor=white&style=flat" alt="Cubism on CurseForge"></a>
<a href="https://discord.gg/mu4cBXxt4f"><img src="https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white&style=flat" alt="Cubism Discord server"></a>
</h1>

Cubism is a Minecraft mod that makes the overworld a finite cube planet in space.

Each of the six faces is a full Minecraft world. When you walk over an edge, gravity turns and you stand on the next face. Above the build height, you can float into space and see the whole planet. Overworld and Nether supported, End not yet supported.

Check out our [wiki](https://github.com/CoolpickB/Cubism/wiki)!

## Requirements

- Minecraft 26.4
- Fabric Loader 0.20.1 or later
- Fabric API
- Java 25

To play, select the **Cubism** world type when you create a world. The mod must be on the server and on each client.

## Mod support

Cubism works with Sodium, Iris, Voxy, Lithium, Chunky and more. The [Mod Support](https://github.com/CoolpickB/Cubism/wiki/Mod-Support) page of the wiki lists each mod and its limits.

Voxy and Chunky have no build for 26.4 yet. Cubism still compiles against their 26.3 builds, and the support for them is not tested in 26.4.

## What is different in 26.4

- **Terrain light.** 26.4 keeps the lightmap of a terrain vertex in two bytes. The face and the weights toward the diagonals no longer fit there, so Cubism cannot tag the terrain light. Terrain near an edge takes the light of the camera face, with no blend toward the next face. Entities, block entities and particles keep their own lightmap of each face. Giving the terrain its blend back is a separate task, see the TODO in `sample_lightmap.glsl`.
- **Sky and planet.** 26.4 extracts the sky state before it makes the sky renderer of the level, so `SkyRenderer.extractRenderState` never ran. The cube had no frame for the sun, the moon and the stars, and the planet stayed hidden. `LevelExtractor` now sets that frame before the sky draws. From orbit the stars and the planet show again.
- **Clouds.** 26.4 has no separate OIT cloud pass, so the guard that copied the depth once is gone.
- **Seam crossing.** Walking over an edge moves the player onto the next face, and the camera turns with it. The server follows the crossing and moves the chunk tickets of the player to the new face: a block placed with `execute at @p run setblock ~ ~5 ~ stone` lands after the crossing, so the server holds the ground under the player.
- **Structures.** The structures of a chunk are made off the server thread in 26.4, so the starts that fold over an edge are added after that task finishes.
- **Sodium.** Sodium 0.9 moved the layouts of its terrain shaders to `SodiumTerrainPipelines` and dropped the sampler argument of `drawChunkLayer`. The compat code follows both.
- **Shader packs.** With Iris, the programs of the pack draw the sky, the space, the stars and the planet of the cube, from the patches of `CubeShaderPatch` and the planet texture that `IrisShaderPackMixin` binds. The mesh of `PlanetView` stays out in that path. Terrain, the seam and the crossing work with a pack as they do without one.
- **Packs of another family.** The patches of `CubeShaderPatch` need the `lib/common.glsl` of a pack like Complementary Reimagined. A pack without that file, BSL for one, runs unpatched: it keeps its own sky at any height, and its programs compile. Complementary Reimagined r5.10.1 and BSL 10.1.9 both render the world and cross an edge with 26.4.

A world that uses the Cubism world type counts as experimental. Minecraft asks "These settings are experimental and could one day stop working. Do you wish to proceed?" when you create such a world, and again when you open one that is already saved. Click **Yes**; a tool that drives only the world list cannot dismiss that screen, because the screen is a warning, not a list.

**Commands address the cube, not the storage.** In a cube world, `/setblock 700 80 0` means cube x 700, which is off the face, so the command reports "That position is not loaded" or edits the region above the cube. Use `execute at @p run setblock ~ ~5 ~ stone` to reach the blocks under the player.

If you find a problem with another mod, open an issue. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Client options

The client options are in `config/cubism-client.properties`. The game writes this file at the first start.

| Key | Default | Effect |
|---|---|---|
| `debugCommands` | `false` | Adds the `/cubelight` and `/cubevoxy` commands. For debugging. |
| `edgeCameraTilt` | `true` | The camera turns with gravity over an edge. When false, the camera turns only over the last 2 blocks before the seam. You can also set this in the Accessibility options. |
| `showStorageLine` | `false` | F3 shows the storage position and the chunks that are missing near you. For debugging. |
| `traceLoads` | `false` | Each world load writes a timeline to `logs/cubism-load-<time>.log`. For debugging. |
| `traceLook` | `false` | The look and the face of the player go to `logs/cubism-look.log`. For debugging. |

To write the load timeline on a dedicated server, start the server with `-Dcubism.loadTrace=true`.

## Build

1. Install Java 25.
2. Clone this repository.
3. Run `./gradlew build`.

The mod jar is in `build/libs`.

To copy each build into the mods folder of a test instance, add this line to `~/.gradle/gradle.properties`:

```properties
cubism.deployDir=/path/to/instance/mods
```

## License

MIT. See [LICENSE](LICENSE).

## AI

This mod was heavily assisted by AI code. I extensively test every new feature by hand, and always respond to issues and feedback myself. All of the assets, currently just a few textures, were and will in the future always be human-made.
