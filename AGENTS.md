# retrostructures

Fabric 1.20.1 server mod that retroactively places registered structures into already generated chunks.

## Commands

- Build: `./gradlew build` (runs the server gametests too). Heavy Gradle commands go through the machine's `gradle-slot` wrapper on shared machines.
- Gametests: `./gradlew runGametest`.
- Fast checks: `./gradlew compileJava compileGametestJava` and `actionlint .github/workflows/*.yml`.

## Rules

- Server-side feature only; no mixins unless a Fabric API event cannot express it.
- Every placement records completed work so a second run never places the same structure twice in a chunk.
- Structure IDs, placement rules and loot come from the loaded structure and structure set registries, never a hardcoded list.
- User-visible changes add a line under `## [Unreleased]` in `CHANGELOG.md` and update `README.md` and `docs/curseforge.md`.

## Standards

- `repo-standards`: the RS-* requirements every cjber and agent-labs-dev repo meets; its `audit.py` checks this repo.
