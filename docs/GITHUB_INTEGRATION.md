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

## Publishing a release

After a successful build:

1. Download the plugin JAR and resource-pack ZIP from the workflow run (each is also uploaded on its own, and both are in the branch bundle), or build locally. The run summary lists the resource pack's SHA-1.
2. Create a GitHub Release such as `v0.14.0-alpha.2`.
3. Attach the plugin JAR and resource-pack ZIP. The datapack is inside the JAR.
4. Use the resource-pack release asset's direct URL in the server configuration.
5. Recalculate and commit or configure the exact SHA-1 used by the live server.

## What not to commit

- live world directories
- `plugins/ForagerLostAges/players`
- `campaign.yml`, `community.yml`, `finale.yml`, or `wagons.yml` from production
- server access tokens, panel credentials, or private resource-pack credentials
- `.gradle`, `build`, `run`, logs, crash reports, or Java installations

If the server repository automatically deploys on merge, keep deployment as a separate protected job. The included workflow builds artifacts but does not stop or modify a live server.
