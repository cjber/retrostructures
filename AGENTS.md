# retrostructures

Fabric 1.20.1 server mod that retroactively places registered structures into already generated chunks.

## Commands

- Game gate: `./gradlew build runGametest`. Loom needs Java 25 or newer; compiled mod classes target Java 17. On shared machines run Gradle through the gradle-slot wrapper.
- Fast checks: `./gradlew compileJava compileGametestJava`, `actionlint .github/workflows/*.yml`, `zizmor --pedantic .github/workflows`, and `gitleaks git --redact --no-banner --log-opts="--all" .`.
- `runGametest` clears `build/gametest/world` first so fixture chunks start fresh.
- Release: bump `version` in `gradle.properties`, add the `## [X.Y.Z]` entry to `CHANGELOG.md`, merge on main, then push a signed tag `vX.Y.Z`. The release workflow checks the tag matches the version, builds the jar and runs mc-publish. Fill the `curseforge-id` TODO and set the `CURSEFORGE_TOKEN` secret before the first CurseForge release.
- Icon: `python3 scripts/make_icon.py` writes `media/icon-400.png` and the mod icon.

## Rules

- Server-side feature only; no mixins unless a Fabric API event cannot express it.
- Every placement records completed work in `PlacedStructures` so a second run never places the same structure twice in a chunk.
- Structure IDs, placement rules, biome checks and loot come from the loaded structure and structure set registries, never a hardcoded list.
- Only write into chunks that are already generated and loaded; never generate terrain when placing.
- User-visible changes add a line under `## [Unreleased]` in `CHANGELOG.md` and update `README.md` and `docs/curseforge.md`.
- Keep test fixtures in the gametest source set, out of the release jar.

## Layout

- `src/main/java/dev/cjber/retrostructures/Retrostructures.java`: mod entrypoint and command registration
- `src/main/java/dev/cjber/retrostructures/RetrostructuresCommand.java`: `/retrostructures` and `/retrogen` commands
- `src/main/java/dev/cjber/retrostructures/StructureRetrogen.java`: chunk scan, structure placement and loot placement
- `src/main/java/dev/cjber/retrostructures/PlacedStructures.java`: saved placement records
- `src/gametest/`: server gametest and its data pack fixtures

## Standards

- `repo-standards`: the RS-* requirements every cjber and agent-labs-dev repo meets; its `audit.py` checks this repo.
