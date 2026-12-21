# Retrostructures

Retrostructures places dungeons, villages, temples, outposts and other registered structures and their loot from vanilla, mods and datapacks into chunks that were already generated in Minecraft 1.20.1. It is for Fabric players who want structures from installed mods or datapacks to appear in an existing world near them.

[![CI](https://github.com/cjber/retrostructures/actions/workflows/ci.yml/badge.svg)](https://github.com/cjber/retrostructures/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/cjber/retrostructures)](https://github.com/cjber/retrostructures/releases)

![A plains village placed into already generated terrain by the run command](docs/screenshots/retrostructures.png)

The village sits in terrain that was already generated before the command ran.

![The run, duplicate check and status output in chat over the placed village](docs/screenshots/command-feedback.png)

The run command reports the placed structure and chunk. A second run skips it, and status counts the saved placement.

![The placeable structure list in chat](docs/screenshots/structure-list.png)

The list command names the structure IDs that can be placed in this dimension.

## Install

Requires Minecraft 1.20.1, Fabric Loader 0.20.1 or newer, and Fabric API. Download the jar from [Releases](https://github.com/cjber/retrostructures/releases) and put it in the world's `mods` folder (or the server's `mods` folder).

## Quick start

1. Enter the world where you want new structures, with operator permission (in singleplayer, enable cheats).
2. List the structures that can be placed in this dimension:

   ```
   /retrostructures list
   ```

3. Place a structure around you. Radius is in chunks, defaults to 8 and can be 0 to 32. Replace `minecraft:village_plains` with an ID from the list:

   ```
   /retrostructures run minecraft:village_plains 4
   ```

4. Check what has been recorded in the world:

   ```
   /retrostructures status
   ```

`/retrostructures run all 4` tries every structure registered in the current dimension. `/retrostructures` alone shows the command help.

## How it works

Retrostructures uses the game's structure and structure set registries, so vanilla structures and structures from any mod or data pack, such as Apotheosis dungeons, are found by ID without a hardcoded list. For each chunk in the radius where a structure set starts, it reads the set's placement rules, biome check, random variant choice and structure pieces, writes the start into the existing chunk, adds structure references and places blocks, block entities and loot. A saved record of completed placements plus the chunk's own structure start prevents duplicate placement on later runs.

## Limits

- Chunks must already be generated and loaded. The command skips unloaded chunks and structures whose footprint crosses into unloaded chunks instead of generating new terrain.
- A structure ID must belong to a structure set with a placement rule to be placeable.
- Structure blocks replace existing blocks in their footprint, so back up a world before running the command broadly.
- The command needs permission level 2 (operator or cheats).

## Development

See [AGENTS.md](AGENTS.md) for build, test and release commands. The store listing copy is in [docs/store.json](docs/store.json) and [docs/curseforge.md](docs/curseforge.md), and the Minecraft mod is built from the [Fabric example template](https://fabricmc.net/develop/template/).

## Contributing and security

Read [CONTRIBUTING](https://github.com/cjber/.github/blob/main/CONTRIBUTING.md) before opening a pull request, and report vulnerabilities privately as described in [SECURITY](https://github.com/cjber/.github/blob/main/SECURITY.md).

## License

MIT. See [LICENSE](LICENSE).
