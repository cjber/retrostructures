# Retrostructures

Retrostructures places dungeons, villages, temples, outposts and other registered structures into chunks that were already generated. It works with vanilla structures and with structures added by other mods or datapacks, such as Apotheosis dungeons.

## What it does

- Adds a server command, `/retrostructures`, with `/retrogen` as a short alias.
- Uses the game's own structure registry, structure set placement rules and biome checks, so each structure appears where it could naturally generate.
- Places the structure's blocks, block entities and loot tables, including loot from modded chests.
- Saves each structure start and its references in the world, and records completed placements so running the command again never places the same structure in the same chunk twice.
- Skips chunks that are not loaded and structures whose footprint extends into chunks that are not loaded, so it never creates new terrain at the edge of explored land.

## Commands

Run these with operator permission (permission level 2):

- `/retrostructures list` shows the structure IDs that can be placed in the current dimension. Modded structures appear with their mod ID.
- `/retrostructures run <structure> [radius]` places one structure ID in a circle of chunks around you. Radius is in chunks, defaults to 8 and is capped at 32. Use `0` for only your current chunk.
- `/retrostructures run all [radius]` tries every structure registered in the current dimension.
- `/retrostructures status` shows how many placements this world has recorded.

Examples:

```
/retrostructures list
/retrostructures run apotheosis:some_dungeon 4
/retrostructures run minecraft:village_plains 0
```

## Notes

- Only structures that belong to a structure set with a placement rule can be placed. A structure ID with no structure set is reported as not placeable.
- The structure set places structures at its usual start chunks. Running the command over a wider radius finds more start chunks.
- Blocks in a structure's footprint replace existing blocks there. Make a backup before running it on a world you care about.
- Generation uses the loaded chunks in the radius. Chunks further away that have not been generated are skipped, not created.

## Compatibility

- Minecraft 1.20.1
- Fabric Loader 0.20.1 or newer
- Fabric API
- Install on the server, or in the `mods` folder of a singleplayer world. Other players joining a server do not need the mod to see placed structures, but installing it on clients keeps mod lists equal.

## Screenshots

![A plains village placed into already generated terrain by the run command](screenshots/retrostructures.png)

![The run, duplicate check and status output in chat over the placed village](screenshots/command-feedback.png)

![The placeable structure list in chat](screenshots/structure-list.png)
