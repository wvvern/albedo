# Rules

## Setup

JDK 21 and 25, Python 3.12+, and `ruff`. In-game harness runs require Linux with Sway, Xwayland, `xrandr`, and the packages in `tools/requirements.txt`.

## Code

- `core/` compiles for Java 8 and uses no Minecraft, loader, Mixin, LWJGL, AWT, or ImageIO types.
- Keep decisions in `core/`; mixin handlers only forward calls and start with `albedo$`.
- Config types are immutable; update them through `with*` methods.
- Stonecutter comments (`//? if`) belong only in `modern/`, with each boundary documented in [tools/versions.md](tools/versions.md). Keep Stonecutter active on `26.4`.
- Never edit `settingsui/` directly; make changes in `settings-ui` and sync them.
- Production code must never reference harness classes. Adapter harness files must be listed in `harness-sources.txt`.
- Tracked text files are ASCII with spaces (no tabs, no trailing spaces, trailing newline). Comments explain why, not what. No `TODO`.

## Test

Add a JUnit test for new behavior in `core/`. Before pushing:

```bash
(cd modern && ./gradlew --configure-on-demand :core:check)
python -m tools lint
python -m unittest discover -s tools/tests -t .
ruff check tools && ruff format --check tools
```

Then run the in-game harness and build sample jars:

```bash
python -m tools harness fabric-26.4 forge-1.8.9 --suite shots
python -m tools build fabric-26.4
```

When invoking Gradle directly, build one Minecraft version per run so Loom caches do not collide across versions.

## Commit

`type: Imperative summary` (max 72 chars, no trailing period). Types: `feat`, `fix`, `perf`, `refactor`, `test`, `docs`, `ci`, `chore`.

## Release

1. Verify CI is green on `master` and harness suites pass across all targets (`harness all --suite ...`).
2. For a full release, bump `mod_version` in `modern/gradle.properties` and add `## X.Y.Z` to `CHANGELOG.md` (`python -m tools release-notes X.Y.Z` must print it). For a compatibility-only release of new Minecraft version(s), keep `mod_version` unchanged and add `## X.Y.Z+mc<node>` to `CHANGELOG.md` (`python -m tools release-notes vX.Y.Z+mc<node>`).
3. Copy `modrinth/DESCRIPTION.md` to the CurseForge page by hand, and check the content disclosures on Modrinth.
4. Push `master`, then push tag `vX.Y.Z` for a full release (all 41 jars) or `vX.Y.Z+mc<node>` (e.g. `v1.2.0+mc26.4`) for a compatibility-only release that builds and publishes only new Minecraft node(s) not yet published under `vX.Y.Z` (rebuilding an already-published version requires bumping `mod_version`). CI publishes to GitHub, Modrinth, and CurseForge, and syncs `modrinth/DESCRIPTION.md`.
