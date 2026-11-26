# Add FORAGER to the Paper server GitHub repository

This project is designed to live inside an existing server repository without committing generated server worlds, player data, secrets, or the live `plugins` directory.

## Empty server repository

For the currently empty `cowboys-and-casters` repository, copy the contents of this folder directly into the repository root. Do not add another wrapper folder.

## Resulting repository layout

```text
your-paper-server-repository/
├─ build.gradle.kts
├─ gradlew
├─ gradlew.bat
├─ gradle/
├─ src/
├─ tools/
├─ docs/
├─ .github/
│  └─ workflows/
│     └─ build.yml
└─ README.md
```

Then commit normally:

```bash
git checkout -b feature/forager-paper
git add .
git commit -m "Add FORAGER Chapter I Paper plugin"
git push -u origin feature/forager-paper
```

Open a pull request. The workflow validates content, compiles against the Paper 26.3 API with Java 25, and uploads the plugin (which bundles the datapack) and the resource pack as build artifacts.

## Artifact names

Every build is named with a unique build id passed to Gradle as `-PbuildId`, instead of the static `version` in `gradle.properties`. The id is also the plugin's version in `paper-plugin.yml`, so `/plugins` and the startup log show which build is running. The `syncVersionProperty` Gradle task writes the id into the `version=` line of `gradle.properties`, so that line always matches the artifacts just built.

| Trigger | Build id | Plugin JAR |
|---|---|---|
| Pull request | first 8 characters of the PR head commit (not the merge commit) | `forager-paper-1a2b3c4d.jar` |
| Push to `main` or manual run | first 8 characters of the built commit | `forager-paper-1a2b3c4d.jar` |
| Published release | the release tag | `forager-paper-v1.2.4.jar` |

The resource pack follows the same pattern (`forager-resource-pack-<id>.zip`), and the bundle artifact is `forager-paper-bundle-<id>`. Characters outside `A-Z a-z 0-9 . _ -` in a tag become `-`. A local `./gradlew build` without `-PbuildId` uses `version` from `gradle.properties` and leaves the file alone. A local build with `-PbuildId=<id>` names the artifacts the same way as CI and rewrites that line, so set `version=` back to the real version before committing. In CI the change only exists in the runner's checkout.

## Publishing a release

To publish a release:

1. Create and publish a GitHub Release with the tag you want, such as `v0.14.0-alpha.2`. Publishing it runs the build workflow on the tagged commit, and the artifacts are named after the tag (see Artifact names).
2. Download the plugin JAR and resource-pack ZIP from that workflow run (each is also uploaded on its own, and both are in the bundle), or build locally. The run summary lists the resource pack's SHA-1.
3. Attach the plugin JAR and resource-pack ZIP to the release. The datapack is inside the JAR.
4. Use the resource-pack release asset's direct URL in the server configuration.
5. Recalculate and commit or configure the exact SHA-1 used by the live server.

## What not to commit

- live world directories
- `plugins/ForagerLostAges/players`
- `campaign.yml`, `community.yml`, `finale.yml`, or `wagons.yml` from production
- server access tokens, panel credentials, or private resource-pack credentials
- `.gradle`, `build`, `run`, logs, crash reports, or Java installations

If the server repository automatically deploys on merge, keep deployment as a separate protected job. The included workflow builds artifacts but does not stop or modify a live server.
