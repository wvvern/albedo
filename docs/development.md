# Development

## Prerequisites

- JDK 21 and JDK 25 (Gradle auto-provisions JDK 8 for 1.8.9, 1.12.2, and 1.16.5 if absent).
- Python 3.12+ for repository tools.
- For local headless harness runs on Linux: `sway`, `xorg-xwayland`, `xorg-xrandr`, and `psutil` (`pip install -r tools/requirements.txt` or Arch `python-psutil`). CI tools require only the Python standard library.

## Building and checking

```bash
python -m tools build                                                    # all release jars -> build/libs/
python -m tools build fabric-26.3 neoforge-26.3                          # selected targets
cd modern && ./gradlew :fabric:26.3:releaseJar :neoforge:26.3:releaseJar # single node via Gradle
cd legacy && ./gradlew build                                             # Forge 1.8.9 and 1.12.2
```

Before pushing, run the same checks CI enforces:

```bash
cd modern && ./gradlew :core:check                                       # Java 8 compile, Checkstyle, JUnit 5 tests
python -m tools lint                                                     # repository-wide checks
python -m unittest discover -s tools/tests -t .                          # Python tool tests
ruff check tools && ruff format --check tools                            # Python lint/format (tools/ruff.toml)
```

For CI jobs and release workflow, see [releasing.md](releasing.md). For system design, see [architecture.md](architecture.md).

## Modern build (Stonecutter)

- Each version node lives in `modern/versions/<v>/` and is listed in `modern/settings.gradle` under `nodes` (common and Fabric), `forgeNodes`, and `neoforgeNodes`.
- Always configure one node per Gradle invocation (`--configure-on-demand` is set in `modern/gradle.properties`). Configuring multiple nodes in one run can cause Loom to mix Forge mappings across nodes and poison the shared cache:
  - Symptoms: `cannot access Screen` at compile time, or `NoClassDefFoundError: gjp$a` in dev runs.
  - Recovery: stop Gradle daemons, delete `~/.gradle/caches/fabric-loom/<mc>/loom.mappings.*forge-<mc>-<forge>*`, `~/.gradle/caches/fabric-loom/<mc>/forge/<mc>-<forge>`, and `~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/forge-<mc>-<forge>-minecraft-merged*`, then rebuild that node alone.
- Keep `modern/stonecutter.gradle` active on `26.3` (`vcsVersion` in `modern/settings.gradle`). Changing it rewrites branch comments across `modern/`; `python -m tools lint` enforces this.
- `modern/common` compiles against Mixin 0.8.5 annotations because 0.8.7 emits array-form `at` attributes on `@Redirect`/`@ModifyArg` that MixinExtras < 0.5 (NeoForge 1.20.6, Fabric Loader 0.15, Forge modpacks) cannot read.
- `-Pmc_override=<version>` swaps the Minecraft dependency version within a node's range without altering Stonecutter conditions.
- `mod_version` in `modern/gradle.properties` sets the version for both `modern/` and `legacy/`; pass `-Pmod_version=<version>` to override.

## Dev clients

- Modern: `cd modern && ./gradlew :fabric:26.3:runClient` (substitute any loader and node).
- Legacy: `cd legacy && ./gradlew --configure-on-demand :1.12.2:runClientDev` (or `:1.8.9:runClientDev`).
- `-Pquilt` runs a Fabric dev client on Quilt Loader.
- `-Pcompat=sodium|embeddium|rubidium|iris|oculus` adds a renderer compat mod (see [architecture.md](architecture.md#compat-mods-in-dev-runs)).
- A direct `gradlew` run with `-Pharness` or `-PharnessJar` also needs `--project-cache-dir .gradle-harness` (see [architecture.md](architecture.md#harness-and-mod)); `python -m tools` passes it.
- Forge 1.16.5 with `-Pharness` includes a dev-only mixin from `modern/forge/dev-1.16.5` to work around two unmapped SRG calls Loom leaves on `Transformation` (`NoSuchMethodError: Transformation.func_227987_b_()`). `python -m tools check-jar` rejects release jars containing it.

## Add a Minecraft version

1. Create `modern/versions/<v>/gradle.properties`, plus `modern/<loader>/versions/<v>/gradle.properties` with `loom.platform=forge` or `loom.platform=neoforge` where applicable.
2. Add `<v>` to `nodes` (and `forgeNodes` / `neoforgeNodes`) in `modern/settings.gradle`. CI picks up the new node automatically from these lists.
3. Configure Modrinth metadata in the node's `gradle.properties` as needed: `modrinth_versions` (defaults to `minecraft_version`), `modrinth_versions_fabric` (if Fabric covers additional minor versions), and `modrinth_loaders_fabric=fabric quilt` (if verified on Quilt). Values are space-separated.
4. Build the node and fix compile errors using Stonecutter `//? if` conditions on boundaries from the table in [architecture.md](architecture.md#version-conditions-modern), adding new boundary rows when an API changed.
5. Run `python -m tools harness fabric-<v>` and verify `result.txt` starts with `PASS`.

## Tools

Run tools from the repository root via `python -m tools <command>`. Pass `--help` to any command for its options. Target names have the form `<loader>-<node>`, e.g. `fabric-26.3` or `forge-1.8.9`.

| Command | Description |
|---------|-------------|
| `build [TARGET...]` | Builds release jars into `build/libs/` (or `--out`), one Gradle run per node, up to 8 in parallel, logging to `build/logs/<node>.log`. Waits if a harness run is active in the same checkout. `--harness` builds harness jars into `build/harness-libs/` (used by `optifine`; never release these). |
| `lint` | Runs repository checks beyond Checkstyle (ASCII/whitespace hygiene, `albedo$` mixin prefixes, Stonecutter active version and boundary table, node config consistency, Modrinth version ranges). |
| `check-jar JAR...` | Validates release jars (or a directory of jars) of this checkout without launching Minecraft: a release source for each entry (see [architecture.md](architecture.md#harness-and-mod)), mixin lists, licenses, class versions, icon, and loader metadata. |
| `release-notes X.Y.Z` | Extracts the `CHANGELOG.md` section for a release version. |
| `ci-matrix` | Emits the node build and Modrinth upload matrices consumed by `.github/workflows/ci.yml`. |
| `harness TARGET...` | Runs headless test suites on target dev clients (`all` runs every target). |
| `optifine` | Runs the 1.8.9 harness jar inside a production client with OptiFine under headless Sway. |

Tool layout notes:

- `tools/project.py` is the single source of truth for reading `modern/settings.gradle`, node properties, jar names, run directories, and Gradle task names.
- `tools/harness/protocol.py` owns the file names and log markers shared with `core/src/harness/`.
- CI commands (`build`, `lint`, `check-jar`, `release-notes`, `ci-matrix`) and all unit tests use the Python standard library only.

## Headless test harness (Linux)

`python -m tools harness <target>...` launches each target's dev client inside an isolated headless Sway + Xwayland session (`tools/harness/headless.py`) and drives it with command scripts from `tools/harness/suites/` via `core/src/harness/java/dev/albedo/core/dev/Harness.java`.

```bash
python -m tools harness fabric-26.3 forge-1.8.9 --suite sky-sharp --out build/run
python -m tools harness all --suite shots chroma edges --out build/release
```

How runs execute:

- Each node runs Gradle once (up to 2 prepares in parallel) to compile the harness into `build-harness/` and capture a launch spec. Individual suite runs then start `java` directly from that spec, longest suites first, throttled by available RAM (4 GB per client) and CPU threads (or `--jobs`).
- Each suite runs in its own game directory (`runs/<suite>`) with output written to `<out>/<suite>/<target>/` (or `<out>/<target>/` for a single suite). Clients that fail to acquire a GL context due to GPU memory pressure retry up to twice. Pass all targets and suites in one invocation so the scheduler packs them efficiently.
- Suites in `tools/harness/suites/`: `shots` (vanilla, built-in profiles, shading/shadows, nebula sky, fullbright night, the menu, player armor, pastel water), `sky-sharp` (`skycompare` across sky presets), `chroma`, `pastel`, `player-layers`, `edges`, `bits` (smoke, and item and block bits in the Particles look), `server-text` (titles, action bar, boss bars, scoreboard), `name-tags` (names above players, mobs, and armor stands), `teams` (team colors on skin, leather armor, and elytra, and `teamtint`, which measures the skins and armor that Recolor paints), `opaque` (a chest under a hidden roof of grass blocks never shows), `signs` (the style of the signs on standing, wall, and hanging signs, beside another style of the blocks), `menu` (the settings menu through its key, with each page at five sizes), and `mod-list` (the Config button of the mod list of 1.8.9, 1.12.2, and the newest NeoForge). The `scene-modern`, `scene-legacy`, and `scene-compat` suites set up the test world and prepend automatically.
- Suites are written for the latest Minecraft version. `tools/harness/script.py` rewrites lines for older versions (ground level before 1.18, block/entity names); lines prefixed with `modern:` or `legacy:` run only on that build.
- Common options: `--suite`, `--extra <suite>`, `--compat <mod>`, `--shader-pack <zip>`, `--config <config.json>`, `--option key:value` (e.g. `useVbo:true`), `--gui-scale <n>`, `--backend opengl|vulkan` (26.2+, with optional `--vulkan-validation`), `--loader quilt|quilt-dev` (Fabric targets), `--jobs <n>`, `--timeout <sec>`.
- Each target writes `<out>/.../result.txt` starting with `PASS` or `FAIL` followed by failure reasons (harness `!` errors, unexpected screenshot dimensions, failed `skycompare`, missing hook counters (with those that `SUITE_HOOKS` adds for a suite, because only it always has their target in view), unexpected resource reloads, player death; see `tools/harness/verdict.py`). Failed runs copy `game.log` into the output folder. Exit code is 1 if any target fails.
- The `hooks` command logs optional hook invocation counts (e.g. `hooks: afterSolid=1807 tint=100562`) before `quit`; any required counter at zero fails the target.
- Runtime logs and Sway logs live in `/tmp/albedo-harness-<uid>/<checkout>/<target>` (`sway-<pid>-<n>.log`). A run aborts immediately if another instance is already using that directory.
- `MouseGrabMixin` (harness-only) suppresses mouse grabs while `-Dalbedo.harness` is set.
- Common script commands: `sky <preset>`, `waitsky`, `skycompare`, `skytime [w h]`, `skyclock <s>|run`, `effects`, `chromatime`, `menu open <page>`, `menu click <part>`, `type <text>`, `key <name>`, `hooks`, `quit` (see `Harness.java` for the full list). Add a short `wait` after `menu` commands before taking a screenshot.

## Code conventions

### Architecture

- `core/` compiles for Java 8 (`options.release = 8`) and must not reference Minecraft, loader, Mixin, LWJGL, AWT, Swing, or ImageIO types (enforced by Checkstyle).
- Never write to `System.out` or `System.err` in core; use `Platform.info` and `Platform.warn`.
- Mixin handler methods must be prefixed with `albedo$` (enforced by `python -m tools lint`). Keep original target names on `@Shadow` and `@Accessor` members.
- Keep mixin handlers thin: extract inputs and delegate to an adapter helper; keep decisions in `core/`.
- Config types are immutable; updates return a new instance via `with*` methods.
- Add JUnit 5 tests in `core/src/test/` for changes to core behavior.

### Modern Stonecutter code

- Put rendering-family-specific code in whole-file guarded classes using the constants in `modern/stonecutter.gradle` (`gl_fixed`, `gl_core`, `frame_graph`, `gpu_device`, `renderpearl`, `gl_sky`, `gl_chroma`, `gl_program`, `device_sky`, `device_chroma`). Use version predicates only for isolated API changes.
- When a shared method accumulates several version branches, extract a version shim or move the logic into a family class.
- Every version in a `//? if` / `//? elif` condition must exist in the boundary table in [architecture.md](architecture.md#version-conditions-modern) (`python -m tools lint` checks this).
- Shared files in `modern/` must stay Java 8 compatible because the 1.16.5 node builds with Java 8.

### Style and commits

- Core Java style is enforced by `core/config/checkstyle/checkstyle.xml` (150-char lines, no unused imports, import order: third-party, blank line, `java`/`javax`, blank line, static). To suppress a check locally, use `@SuppressWarnings("checkstyle:<check>")` with a brief reason.
- All text files must be 100% ASCII, spaces only (no tabs), no trailing whitespace, and end with a newline (enforced by `python -m tools lint`).
- Keep comments focused on non-obvious invariants, ordering constraints, or driver/API quirks. Avoid `TODO`/`FIXME` comments in source files.
- Use Conventional Commits for commit titles (imperative, max 72 characters, no trailing period): `feat`, `fix`, `perf`, `refactor`, `test`, `docs`, `ci`, `chore`.
