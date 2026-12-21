# retrostructures

Fabric 1.20.1 server mod that retroactively places registered structures into already generated chunks.

## Commands

- Game gate: `./gradlew build runGametest`. Loom needs Java 25 or newer; compiled mod classes target Java 17. On shared machines run one Gradle build at a time.
- Fast checks: `./gradlew compileJava compileGametestJava`, `actionlint .github/workflows/*.yml`, `zizmor --pedantic .github/workflows`, and `gitleaks git --redact --no-banner --log-opts="--all" .`.
- `runGametest` clears `build/gametest/world` first so fixture chunks start fresh.
- Release: bump `version` in `gradle.properties`, add the `## [X.Y.Z]` entry to `CHANGELOG.md`, merge on main, then push a signed tag `vX.Y.Z`. The release workflow checks the tag matches the version, builds the jar and runs mc-publish. The CurseForge upload uses the `CURSEFORGE_TOKEN` secret.
- Icon: `python3 scripts/make_icon.py` writes `media/icon-400.png` and the mod icon.
- Captures: `scripts/capture.sh` rebuilds `docs/screenshots` on Xvfb from a fixed-seed world. The client code lives in the capture source set, outside the release jar; run it through `MOD_CAPTURE_LOCK=~/.cache/agent-scratch/mods-restructure/capture.lock python3 ~/drive/mods/wow/forever-core/tools/mod_visual_proof.py --repo . capture` with Java 25 or newer.

## Rules

- Server-side feature only; no mixins unless a Fabric API event cannot express it. Client code lives only in `src/capture` for screenshot capture.
- Every placement records completed work in `PlacedStructures` so a second run never places the same structure twice in a chunk.
- Structure IDs, placement rules, biome checks and loot come from the loaded structure and structure set registries, never a hardcoded list.
- Only write into chunks that are already generated and loaded; never generate terrain when placing.
- Player-facing changes add a line under `## [Unreleased]` in `CHANGELOG.md` and update `README.md`, `docs/store.json` and `docs/curseforge.md`.
- Keep test fixtures in the gametest source set and capture code in the capture source set, out of the release jar.

## Standards

- `repo-standards`: the RS-* requirements every cjber and agent-labs-dev repo meets; its `audit.py` checks this repo.
- `game-mod`: the MOD-* requirements every cjber game mod meets.
- `minecraft-mod`: Fabric commands, gametests, CI and release for Minecraft mods.
