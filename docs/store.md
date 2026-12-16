# Retrostructures

Retrostructures adds structures from your installed mods and datapacks to chunks that already exist in a Minecraft 1.20.1 world. Place a village, dungeon, outpost or modded structure near you in old terrain without exploring new land.

![A plains village placed into an existing flat world by /retrostructures run](https://raw.githubusercontent.com/cjber/retrostructures/main/docs/screenshots/village-placed.png)

The command feedback names the placed structure and chunk, and the village buildings, paths and farms sit in terrain that already existed.

## Features

- **Any registered structure.** Uses the game's structure and structure set registries, so vanilla structures and structures from mods or datapacks such as Apotheosis dungeons are found by ID without a hardcoded list.
- **Normal placement rules.** Reads each structure set's placement rule, biome check, weighted variant choice and structure pieces. Placed structures keep their blocks, block entities and loot tables, including loot from modded chests.
- **Preview before placing.** `/retrostructures preview` reports what would be placed without writing starts, blocks, loot or placement records.
- **Safe against duplicates and overlaps.** A structure is skipped when a start already exists in that chunk, when the placement is recorded from an earlier run, or when its footprint would intersect an existing structure start.
- **Loaded chunks only.** Chunks that are not loaded are skipped, and a structure whose footprint crosses into an unloaded chunk is skipped instead of generating new terrain.
- **Saved records.** Completed placements are stored in the world, so a second run skips them even if chunk data was copied or restored.
- **Paged structure list.** `/retrostructures list [page]` shows eight IDs per page and fills in a run command when you click an ID.
- **Server config.** `config/retrostructures.json` sets the default radius, maximum radius, disabled structures and maximum placements per run, and `/retrostructures reload` applies edits without a restart.

## Commands

Run these in game with operator permission (permission level 2, or cheats enabled in singleplayer).

- `/retrostructures list [page]` lists structure IDs that can be placed in the current dimension. Modded structures appear with their mod ID.
- `/retrostructures preview <structure|all> [radius]` reports what a run would place without changing the world.
- `/retrostructures run <structure|all> [radius]` places structures in visible chunks around you. Radius is in chunks, defaults to 8 and is capped at 32. Use `0` for only your current chunk.
- `/retrostructures status` shows how many placements this world has recorded.
- `/retrostructures reload` reloads `config/retrostructures.json`.
- `/retrogen` is a short alias for `/retrostructures`.

## Configuration

The mod writes `config/retrostructures.json` on first start and works without editing it.

| Field | Default | Range | Effect |
|---|---|---|---|
| `defaultRadius` | 8 | 0 to `maxRadius` | Radius used when `[radius]` is omitted. |
| `maxRadius` | 32 | 1 to 32 | Largest radius the commands accept. |
| `disabledStructures` | empty | list of structure IDs | Structure IDs hidden from the list and skipped by preview and run. Naming a disabled ID in a command is rejected. |
| `maxPlacementsPerRun` | 0 | 0 to 4096 | Maximum structures preview or run handles in one command. 0 means no limit. |

Values outside their range are clamped and invalid structure IDs are dropped. A missing or unreadable file uses the defaults. Run `/retrostructures reload` after editing the file.

## Notes

- Only structures that belong to a structure set with a placement rule can be placed. A structure ID with no structure set is reported as not placeable.
- A structure set places structures at its usual start chunks. Running the command over a wider radius finds more start chunks.
- Blocks in a structure's footprint replace existing blocks there. Make a backup before running it on a world you care about.
- Chunks further away that have not been generated are skipped, not created.
- Install on the server or in the `mods` folder of a singleplayer world. Players joining a server do not need Retrostructures installed to see placed structures, but any mod whose structures or loot you place must be installed on the clients that join.

## Compatibility

Minecraft 1.20.1 Java Edition with Fabric Loader 0.20.1 or later and Fabric API. Works in singleplayer and on dedicated Fabric servers.

## Screenshots

![The preview command reports a plains village would be placed without changing the world](https://raw.githubusercontent.com/cjber/retrostructures/main/docs/screenshots/preview.png)

The preview reports that a plains village would be placed at chunk -16, 17 in an existing flat world, and the field stays empty.

![A pillager outpost placed into already generated flat terrain](https://raw.githubusercontent.com/cjber/retrostructures/main/docs/screenshots/outpost-placed.png)

A pillager outpost placed by `/retrostructures run minecraft:pillager_outpost 0` into already generated flat terrain.

![The paged structure list in chat over the placed village](https://raw.githubusercontent.com/cjber/retrostructures/main/docs/screenshots/structure-list.png)

The paged `/retrostructures list` shows placeable structure IDs in chat; clicking an ID fills in the run command for that structure.
