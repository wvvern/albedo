# Releasing

Pushing a version tag such as `v1.2.0` triggers CI to build all release jars (currently 39 targets), create a GitHub release with provenance attestations and notes from `CHANGELOG.md`, and upload to Modrinth (slug `albedo`) when `MODRINTH_PROJECT_ID` and `MODRINTH_TOKEN` are configured.

## Release checklist

1. Verify CI is green on `master`.
2. Choose the version number: bump minor for features, patch for fixes only, major for breaking config changes (minor before `1.0.0`).
3. Update `mod_version` in `modern/gradle.properties`.
4. Add the new version section at the top of `CHANGELOG.md` and validate extraction with `python -m tools release-notes X.Y.Z`.
5. Run harness suites across targets and sanity-check the release jars in a standard client.
6. Commit `chore: Release X.Y.Z`, push `master`, then tag and push:

```bash
git tag vX.Y.Z && git push origin vX.Y.Z
```

7. Confirm the CI workflow finishes cleanly and the GitHub release includes all 39 jars and release notes.

## Changelog format

- Summarize player-facing changes since the previous tag (`git log vPREV..HEAD`), not a raw commit log. Omit refactors, tests, CI, docs, tools, and bugs introduced and fixed within the same range.
- One bullet per change: `- type: Sentence` (imperative, no trailing period, ASCII, plain English for players).
- Order types as: `feat`, `fix`, `perf`, `compat`, `config` (when players must edit their config). Append `!` for breaking changes (e.g. `config!:`).
- Do not include the `gh attestation verify` snippet; CI appends it automatically when creating the GitHub release.

## CI pipeline

Defined in `.github/workflows/ci.yml`:

- `plan`: runs `python3 -m tools ci-matrix` to compute the node build matrix, Modrinth upload matrix, and expected jar count from `modern/settings.gradle` and node properties.
- `check`: runs `python3 -m tools lint`, tool unit tests, Ruff lint and format checks, and `:core:check`. On tags, also extracts release notes from `CHANGELOG.md` (failing early if the section is missing).
- `build`: one job per node across `modern/` and `legacy/`. Runs `python3 -m tools build` and `python3 -m tools check-jar`, then uploads `jars-<mc>`. Modern node jobs read the Gradle cache read-only to stay within GitHub's cache limit. Both `check` and `build` route Maven Central through Google's mirror (`.github/gradle/maven-central-mirror.gradle`).
- `release` (tags only): downloads all node artifacts, verifies the total jar count, attaches build provenance attestations (`actions/attest-build-provenance`), and creates the GitHub release.
- `modrinth` (tags only, when `MODRINTH_PROJECT_ID` is set): one job per jar calling `.github/workflows/modrinth.yml` to publish the jar from the GitHub release. Fabric uploads include `quilt` when `modrinth_loaders_fabric=fabric quilt` is set on the node. If an upload fails partway, delete the partial version on Modrinth and re-run `modrinth.yml` manually.
- `modrinth-environment`: runs after `modrinth` to mark every uploaded version as client-only (Modrinth's jar inspection can misclassify Forge and NeoForge jars as client-and-server). After a manual upload, run `gh workflow run modrinth-environment.yml`.
- `modrinth-page`: updates the Modrinth project description from `modrinth/DESCRIPTION.md` and syncs the gallery from `modrinth/gallery.txt` (requires a token with "Write projects" scope). Can be triggered standalone via `gh workflow run modrinth-page.yml`.

Release jars are named `albedo-<loader>-<version>+<mc>.jar` (the `26.1` node produces `+26.1.2`).
