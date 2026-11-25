# Start here

1. Install Java 25 and use Paper 26.2.
2. Back up the entire server, especially the world and plugin data folders.
3. Run `./gradlew validateForagerContent` and `./gradlew build`.
4. Copy the plugin JAR into the server's `plugins` directory. The datapack is bundled inside it; delete any old standalone `forager-datapack-*.zip` from the world's `datapacks` directory.
5. Host the resource-pack ZIP at a direct HTTPS URL, calculate its SHA-1, and enter both in `plugins/ForagerLostAges/config.yml` after the first server start.
6. Restart the server and confirm `/plugins`, that `ForagerLostAges/provided` appears in `/datapack list enabled`, and `/forager status`.
7. Complete the one-time admin setup in [docs/ADMIN_SETUP.md](docs/ADMIN_SETUP.md).
8. Run the staging checklist in [docs/PLAYTEST_CHECKLIST.md](docs/PLAYTEST_CHECKLIST.md) before production deployment.

For adding the source to an existing server repository, use [docs/GITHUB_INTEGRATION.md](docs/GITHUB_INTEGRATION.md).

