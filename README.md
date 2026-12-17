# Retrostructures

Retrostructures adds structures from your installed mods and datapacks to chunks that already exist in a Minecraft 1.20.1 world. Run one command to place a village, dungeon, outpost or modded structure in old terrain near you without exploring new land.

[![CI](https://github.com/cjber/retrostructures/actions/workflows/ci.yml/badge.svg)](https://github.com/cjber/retrostructures/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/cjber/retrostructures)](https://github.com/cjber/retrostructures/releases)

![A plains village placed into an existing flat world by /retrostructures run](docs/screenshots/village-placed.png)

The command feedback names the placed structure and chunk, and the village buildings, paths and farms sit in terrain that already existed.

## Install

Needs Minecraft 1.20.1 (Java Edition), Fabric Loader 0.20.1 or later and Fabric API. Put the jar in the `mods` folder of your world or server and start the game.

Retrostructures is a server-side mod. Players joining a server do not need Retrostructures installed to see placed structures or read command replies, but any mod that supplies the structures or loot you place must be installed on the clients that join. Keep Retrostructures installed in a singleplayer instance or on the server to run its commands.

No config file is required. First start writes `config/retrostructures.json` with defaults.

## Quick start

Run these commands with operator permission (permission level 2, or cheats enabled in singleplayer).

1. See which structures can be placed in the current dimension:

   ```
   /retrostructures list
   ```

   The list is paged, eight IDs per page. Click a green ID to fill in a run command with that ID.
2. Check what a placement would do without changing the world, then place it. Radius is in chunks, defaults to 8 and can be 0 to 32:

   ```
   /retrostructures preview minecraft:village_plains 4
   /retrostructures run minecraft:village_plains 4
   ```
3. Check the world's recorded placements:

   ```
   /retrostructures status
   ```

`/retrostructures preview all 4` and `/retrostructures run all 4` try every enabled structure registered in the current dimension. `/retrostructures` shows the command help, and `/retrogen` is a short alias.

## Features

- **Any registered structure.** Uses the game's structure and structure set registries, so vanilla structures and structures from mods or datapacks such as Apotheosis dungeons are found by ID without a hardcoded list.
- **Normal placement rules.** Reads each structure set's placement rule, biome check, weighted variant choice and structure pieces. Placed structures keep their blocks, block entities and loot tables, including loot from modded chests.
- **Preview before placing.** `/retrostructures preview` runs the same scan and reports what would be placed without writing starts, blocks, loot or placement records.
- **Safe against duplicates and overlaps.** A structure is skipped when a start already exists in that chunk, when the placement is recorded from an earlier run, or when its footprint would intersect an existing structure start.
- **Loaded chunks only.** Chunks that are not loaded are skipped, and a structure whose footprint crosses into an unloaded chunk is skipped instead of generating new terrain.
- **Saved records.** Completed placements are stored in the world with their dimension, structure ID and chunk, so a second run skips them even if chunk data was copied or restored.
- **Paged structure list.** `/retrostructures list [page]` shows eight IDs per page and fills in a run command when you click an ID.
- **Server config.** `config/retrostructures.json` sets the default radius, maximum radius, disabled structures and maximum placements per run, and `/retrostructures reload` applies edits without a restart.

## Configuration

The mod writes `config/retrostructures.json` on first start and works without editing it.

| Field | Default | Range | Effect |
|---|---|---|---|
| `defaultRadius` | 8 | 0 to `maxRadius` | Radius used when `[radius]` is omitted. |
| `maxRadius` | 32 | 1 to 32 | Largest radius the commands accept. |
| `disabledStructures` | empty | list of structure IDs | Structure IDs hidden from the list and skipped by preview and run. Naming a disabled ID in a command is rejected. |
| `maxPlacementsPerRun` | 0 | 0 to 4096 | Maximum structures preview or run handles in one command. 0 means no limit. |

Values outside their range are clamped and invalid structure IDs are dropped. A missing or unreadable file uses the defaults. Run `/retrostructures reload` after editing the file.

## Limits

- Chunks must already be generated and loaded. The command skips unloaded chunks and structures whose footprint crosses into unloaded chunks instead of generating new terrain.
- A structure ID must belong to a structure set with a placement rule to be placeable. Other IDs are reported as not placeable.
- Structure blocks replace existing blocks in their footprint, so back up a world before running the command broadly.
- The commands need permission level 2 (operator or cheats).

## Compatibility

Minecraft 1.20.1 Java Edition with Fabric Loader 0.20.1 or later and Fabric API. Works in singleplayer and on dedicated Fabric servers. Install on the server; clients do not need Retrostructures itself, but install any mod whose structures or loot you place on clients that join. Structure IDs, biome checks and placement rules come from the loaded registries, so modded structure sets and datapacks are picked up when their data is loaded.

## Screenshots

![The preview command reports a plains village would be placed without changing the world](docs/screenshots/preview.png)

The preview reports that a plains village would be placed at chunk -16, 17 in an existing flat world, and the field stays empty.

![A pillager outpost placed into already generated flat terrain](docs/screenshots/outpost-placed.png)

A pillager outpost placed by `/retrostructures run minecraft:pillager_outpost 0` into already generated flat terrain.

![The paged structure list in chat over the placed village](docs/screenshots/structure-list.png)

The paged `/retrostructures list` shows placeable structure IDs in chat; clicking an ID fills in the run command for that structure.

## Development

Run these with Java 25 or newer for Loom; compiled mod classes target Java 17.

```sh
./gradlew --no-daemon build        # compile, unit tests and jar in build/libs
./gradlew --no-daemon runGametest  # headless server gametests
scripts/capture.sh                 # rebuild screenshots on Xvfb from a fixed seed world
python3 scripts/make_icon.py       # regenerate the icon files
```

See [AGENTS.md](AGENTS.md) for conventions and release steps, [THIRD_PARTY.md](THIRD_PARTY.md) for credits, and [docs/store.md](docs/store.md) for the store description.

## Contributing and security

Read [CONTRIBUTING](https://github.com/cjber/.github/blob/main/CONTRIBUTING.md) before opening a pull request, and report vulnerabilities privately as described in [SECURITY](https://github.com/cjber/.github/blob/main/SECURITY.md).

## License

MIT. See [LICENSE](LICENSE).
