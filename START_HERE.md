# Start here

1. Install Java 25 and use Paper 26.2.
2. Back up the entire server, especially the world and plugin data folders.
3. Run `./gradlew validateForagerContent` and `./gradlew build`.
4. Copy the plugin JAR into the server's `plugins` directory.
5. Copy the datapack ZIP into the primary world's `datapacks` directory.
6. Host the resource-pack ZIP at a direct HTTPS URL, calculate its SHA-1, and enter both in `plugins/ForagerLostAges/config.yml` after the first server start.
7. Restart the server and confirm `/plugins`, `/datapack list enabled`, and `/forager status`.
8. Complete the one-time admin setup in [docs/ADMIN_SETUP.md](docs/ADMIN_SETUP.md).
9. Run the staging checklist in [docs/PLAYTEST_CHECKLIST.md](docs/PLAYTEST_CHECKLIST.md) before production deployment.

For adding the source to an existing server repository, use [docs/GITHUB_INTEGRATION.md](docs/GITHUB_INTEGRATION.md).

