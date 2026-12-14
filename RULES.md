# Rules

## Setup

JDK 21 and 25, Python 3.12 or newer, and `ruff`. Tests in the game need Linux with Sway, Xwayland and xrandr and the packages in `tools/requirements.txt`.

## Code

- `core/` is Java 8 and uses no class of the game, a loader, Mixin, LWJGL, AWT or ImageIO.
- Decisions belong in `core/`. A mixin handler only passes values on, and its name starts with `albedo$`.
- Config types are immutable. Change them through `with*` methods.
- Version conditions (`//? if`) stand only in `modern/`, and each version in them has a row in [tools/versions.md](tools/versions.md). Stonecutter stays active on 26.3.
- Never edit `settingsui/`. Change settings-ui and sync it.
- The mod never names test code. Test classes in an adapter must match `harness-sources.txt`.
- Files are ASCII, with spaces and no tabs. A comment says why, not what. No `TODO`.

## Test

New behavior in `core/` needs a JUnit test. Before a push:

```bash
(cd modern && ./gradlew :core:check)
python -m tools lint
python -m unittest discover -s tools/tests -t .
ruff check tools && ruff format --check tools
```

Then try it in the game, and build the jars:

```bash
python -m tools harness fabric-26.3 forge-1.8.9 --suite shots
python -m tools build fabric-26.3
```

When you call Gradle yourself, build one Minecraft version per run. Several at once can break Loom's cache.

## Commit

`feat: Imperative sentence`, at most 72 characters, no period. Also `fix`, `perf`, `refactor`, `test`, `docs`, `ci`, `chore`.

## Release

1. CI is green on `master`, and the suites pass on all targets (`harness all --suite ...`).
2. Set `mod_version` in `modern/gradle.properties`, and write the section in `CHANGELOG.md`: what players notice, one `- type: Sentence` each. `python -m tools release-notes X.Y.Z` must print it.
3. Push `master`, then the tag `vX.Y.Z`. CI builds the 39 jars and publishes them on GitHub and Modrinth.
