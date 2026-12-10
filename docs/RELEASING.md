# Releasing

Pushing a tag such as `v1.2.0` makes CI build the jar of each target (39 now), create a GitHub release with the notes from `CHANGELOG.md`, and upload to Modrinth (slug `albedo`) when the variable `MODRINTH_PROJECT_ID` and the secret `MODRINTH_TOKEN` are set.

## Steps

1. Check that CI is green on `master`.
2. Pick the version: features bump the minor, fixes only bump the patch, breaking config changes bump the major (the minor before 1.0.0).
3. Set `mod_version` in `modern/gradle.properties`.
4. Write the `CHANGELOG.md` section at the top (rules below) and check it with `python -m tools release-notes X.Y.Z`.
5. Run the harness suites on every target and start the release jars in a normal game.
6. Commit `chore: Release X.Y.Z`, push, then `git tag vX.Y.Z && git push origin vX.Y.Z`.
7. Watch the CI run and check the release has 39 jars and the notes.

## Changelog

- Summarize what changed for players since the previous tag (`git log vPREV..HEAD`); it is not a commit list. Leave out refactors, tests, CI, docs and tools, and bugs that were added and fixed within the range.
- One line per change: `- type: Sentence`, imperative, no period, ASCII, written for a player. Types in this order: `feat`, `fix`, `perf`, `compat`, `config` (players must edit their config). Add `!` for a breaking change, for example `config!:`.
- Do not add the `gh attestation verify` command; CI appends it.

## CI jobs

- `plan`: runs `python -m tools ci-matrix`, which gives the other jobs, from the node lists and the node properties, a row for each node, a row for each jar upload and the number of jars.
- `check`: lint, the tests of the tools and `:core:check`; on a tag it also extracts the notes, so a missing section stops the release.
- `build` (one per node of both builds): runs `python -m tools build` for the targets of the node and `python -m tools check-jar`, and uploads `jars-<minecraft version>`. The jobs of the modern nodes only read the Gradle cache, because all nodes together exceed the repository's cache limit. So that so many downloads at once do not hit the rate limit of Maven Central, `check` and `build` read it from Google's mirror (`.github/gradle/maven-central-mirror.gradle`).
- `release`: on a tag, checks that each target has its jar, adds a build attestation to each, creates the GitHub release.
- `modrinth`: one job per jar. Each job calls `.github/workflows/modrinth.yml`, which uploads the jar from the GitHub release. The Fabric upload also lists `quilt` for the nodes with `modrinth_loaders_fabric=fabric quilt`. If an upload fails, delete the partial version on Modrinth and run `.github/workflows/modrinth.yml` by hand.
- `modrinth-environment`: after the uploads, sets the environment of each Modrinth version to client-only. Modrinth guesses the environment from the jar and can mark the Forge and NeoForge jars "client and server". After an upload by hand, run `gh workflow run modrinth-environment.yml`.
- `modrinth-page`: sets the Modrinth description to `modrinth/DESCRIPTION.md` and replaces the gallery with the images in `modrinth/gallery.txt`. The token needs the scope "Write projects". To run it without a release: `gh workflow run modrinth-page.yml`.

Jar names are `albedo-<loader>-<version>+<minecraft version>.jar`; the `26.1` node builds `+26.1.2`.
