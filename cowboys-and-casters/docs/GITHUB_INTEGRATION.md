# Add FORAGER to the Paper server GitHub repository

This project is designed to live inside an existing server repository without committing generated server worlds, player data, secrets, or the live `plugins` directory.

## Recommended repository layout

```text
your-paper-server-repository/
├─ plugins-src/
│  └─ forager-lost-ages/
│     ├─ build.gradle.kts
│     ├─ gradlew
│     ├─ gradlew.bat
│     ├─ gradle/
│     ├─ src/
│     ├─ tools/
│     └─ docs/
├─ .github/
│  └─ workflows/
│     └─ forager-paper.yml
└─ server-files-controlled-by-your-team/
```

Copy this project folder into `plugins-src/forager-lost-ages`. Copy `server-repository-template/.github/workflows/forager-paper.yml` to the repository root's `.github/workflows/forager-paper.yml`.

Then commit normally:

```bash
git checkout -b feature/forager-paper
git add plugins-src/forager-lost-ages .github/workflows/forager-paper.yml
git commit -m "Add FORAGER Chapter I Paper plugin"
git push -u origin feature/forager-paper
```

Open a pull request. The workflow validates content, compiles against the Paper 26.2 API with Java 25, and uploads the plugin, resource pack, and datapack as build artifacts.

## Standalone repository option

If FORAGER has its own repository, use the included `.github/workflows/build.yml` without moving it. The repository root should be this project root.

## Publishing a release

After a successful build:

1. Download the three workflow artifacts or build locally.
2. Create a GitHub Release such as `v0.14.0-alpha.1`.
3. Attach the plugin JAR, datapack ZIP, and resource-pack ZIP.
4. Use the resource-pack release asset's direct URL in the server configuration.
5. Recalculate and commit or configure the exact SHA-1 used by the live server.

## What not to commit

- live world directories
- `plugins/ForagerLostAges/players`
- `campaign.yml`, `community.yml`, `finale.yml`, or `wagons.yml` from production
- server access tokens, panel credentials, or private resource-pack credentials
- `.gradle`, `build`, `run`, logs, crash reports, or Java installations

If the server repository automatically deploys on merge, keep deployment as a separate protected job. The included workflow builds artifacts but does not stop or modify a live server.

