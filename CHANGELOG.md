# Changelog

What changed in each release, in the terms someone using Retrostructures would notice.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the versions follow
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- `/retrostructures preview` reports what a run would place without changing the world.
- `/retrostructures list` is paged, eight IDs per page, and clicking an ID fills in a run command.
- Config file at `config/retrostructures.json` for default radius, max radius, disabled structures and max placements per run, with `/retrostructures reload` to reload it.
- Overlap checks skip a structure when its footprint would intersect an existing structure start.
- Command replies are plain text built on the server, so players on a server do not need the mod installed to read them.

### Changed

- `/retrostructures run` and preview stop at `maxPlacementsPerRun` when it is set and report the skipped unloaded chunks, existing starts, partial structures and overlapping starts.

## [1.0.0] - 2026-12-16

- Initial release: `/retrostructures` places registered structures into already generated chunks.
