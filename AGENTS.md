# retrostructures

Fabric 1.20.1 server mod that retroactively places registered structures into already generated chunks. Source targets Java 17; Loom needs Java 25 or newer.

## Commands

```sh
./gradlew --no-daemon build        # compile, unit tests and jar in build/libs
./gradlew --no-daemon runGametest  # headless server gametests
./gradlew --no-daemon build runGametest  # local gate
./gradlew --no-daemon compileJava compileGametestJava  # quick compile check
scripts/capture.sh                 # rebuild docs/screenshots on Xvfb from a fixed seed world
python3 scripts/make_icon.py       # regenerate media/icon-400.png and the mod icon
```

Run one Gradle command at a time with `nice` on busy machines. `scripts/capture.sh` starts the client on Xvfb with a repo-local profile and never uses the user's display.

## Release

Set `version` in `gradle.properties`, move the `## [Unreleased]` notes under a dated `## [X.Y.Z]` heading in `CHANGELOG.md`, merge on `main`, then push a signed tag `vX.Y.Z`. `release.yml` checks the tag against `gradle.properties` and `fabric.mod.json`, builds the jar, attaches it to the GitHub release and publishes to CurseForge with `mc-publish` when `CURSEFORGE_TOKEN` exists (and to Modrinth when `MODRINTH_TOKEN` and the `MODRINTH_PROJECT_ID` repository variable exist). The store description is `docs/store.md` and the store fields are `docs/store.json`.

## Conventions

- Server-side features only; no mixins unless a Fabric API event cannot express it. Client code lives under `client` and runs only the screenshot capture development aid.
- Structure IDs, placement rules, biome checks and loot come from the loaded structure and structure set registries, never a hardcoded list.
- Only write into chunks that are already generated and loaded; never generate terrain when placing.
- Every placement records completed work in `PlacedStructures` so a second run never places the same structure twice in a chunk.
- Every tunable lives in `config/retrostructures.json` with a default and a clamp; missing or broken files fall back to defaults. Game-independent rules such as config parsing and paging live free of Minecraft types and have JUnit tests under `src/test`.
- Server behaviour has Fabric gametests under `src/gametest`, one per README promise. Test fixtures stay in the gametest source set, out of the release jar.
- Every player-facing change adds a bullet under `## [Unreleased]` in `CHANGELOG.md` and updates `README.md` and `docs/store.md`.
- Screenshots come from `scripts/capture.sh`; do not hand-edit them.

## Standards

- `repo-standards`
- `game-mod`
- `minecraft-mod`

## Waivers

- MOD-10: the icon is drawn by `scripts/make_icon.py` rather than hand pixel art; redrawing it is left for an art pass.
