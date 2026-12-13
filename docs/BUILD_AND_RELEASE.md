# Builds, artifacts, and releases

CI (`.github/workflows/build.yml`) builds and validates every pull request, push to `main`, manual run, and published release on a GitHub-hosted runner, then uploads the plugin JAR (datapack inside) and the resource-pack ZIP.

## Artifact names

Every build is named with a unique build id passed to Gradle as `-PbuildId`, instead of the static `version` in `gradle.properties`. The id is also the plugin's version in `paper-plugin.yml`, so `/plugins` and the startup log show which build is running.

| Trigger | Build id | Plugin JAR |
|---|---|---|
| Pull request | first 8 characters of the PR head commit (not the merge commit) | `forager-paper-1a2b3c4d.jar` |
| Push to `main` or manual run | first 8 characters of the built commit | `forager-paper-1a2b3c4d.jar` |
| Published release | the release tag | `forager-paper-v1.2.4.jar` |

The resource pack follows the same pattern (`forager-resource-pack-<id>.zip`), and the bundle artifact is `forager-paper-bundle-<id>`. Characters outside `A-Z a-z 0-9 . _ -` in a tag become `-`. A local `./gradlew build` without `-PbuildId` uses `version` from `gradle.properties`. A local `./gradlew build -PbuildId=<id>` names artifacts the same way as CI; `gradle.properties` is never modified.

## Publishing a release

To publish a release:

1. Create and publish a GitHub Release with the tag you want, such as `v` followed by the `version` from `gradle.properties`. Publishing it runs the build workflow on the tagged commit, and the artifacts are named after the tag (see Artifact names).
2. Download the plugin JAR and resource-pack ZIP from that workflow run (each is also uploaded on its own, and both are in the bundle), or build locally. The run summary lists the resource pack's SHA-1.
3. Attach the plugin JAR and resource-pack ZIP to the release. The datapack is inside the JAR.
4. Use the resource-pack release asset's direct URL in the server configuration.
5. Recalculate and commit or configure the exact SHA-1 used by the live server.

## Release version checklist

The semantic release is written by hand in several places. `tools/validate_distribution.py` runs in `./gradlew build` and fails the build when any of them disagree:

- `gradle.properties`: `version`
- `src/main/resources/release.json`: `release` (also read by `/forager build`; the resource pack ships a copy as `forager-release.json`)
- `src/main/resources/datapack/pack.mcmeta` and `src/main/resources/resource-pack/pack.mcmeta`: `description` must start with `FORAGER <release> |`
- `bedrock-clothing/manifest.json`: name `FORAGER alpha.N Clothing` and the header and module `version` `[0, 16, N]`

## What not to commit

- live world directories
- `plugins/ForagerLostAges/players`
- `campaign.yml`, `community.yml`, `finale.yml`, or `wagons.yml` from production
- server access tokens, panel credentials, or private resource-pack credentials
- `.gradle`, `build`, `run`, logs, crash reports, or Java installations

If the server repository automatically deploys on merge, keep deployment as a separate protected job. The included workflow builds artifacts but does not stop or modify a live server.
