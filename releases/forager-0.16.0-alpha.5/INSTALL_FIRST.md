# Install FORAGER Paper 0.16.0-alpha.5

This is the complete deployment folder for Paper 26.2 (tested on build 133), Java 25, and Minecraft Java Edition 26.2. Extract the **outer** ZIP. Leave the two inner pack ZIPs zipped.

| File | Where it goes |
| --- | --- |
| `forager-paper-0.16.0-alpha.5.jar` | Server `plugins/` |
| `forager-datapack-0.16.0-alpha.5.zip` | The main world's `datapacks/` directory, usually `world/datapacks/` |
| `forager-resource-pack-0.16.0-alpha.5.zip` | A direct HTTPS download URL that Minecraft clients can reach |

1. Stop Paper. Back up the main world and `plugins/ForagerLostAges/`. Keep a copy of the old JAR, pack URL, hash and datapack for rollback.
2. Remove the old FORAGER JAR and old FORAGER datapack from their live directories. Install the alpha.5 versions above. Keep other plugins and datapacks.
3. Host the new resource pack ZIP. In `plugins/ForagerLostAges/config.yml`, update `resource-pack.url` and `resource-pack.sha1` in place. Use the hash in `RESOURCE_PACK_SHA1.txt`. If upgrading from a config with `finale.sentinel-health: 1600.0`, change it to `1024.0`. Keep the rest of your server's settings. For a fresh install, `config.example.yml` has the current defaults; replace its sample URL before using it.
4. Start Paper. Check `/datapack list enabled` for the alpha.5 datapack. Join from a regular client, accept the resource pack, and run `/forager doctor` with an admin account. Check for the player's `SUCCESSFULLY_LOADED` status.
5. Verify the Burial Vault in **new terrain**. Use `/locate structure forager:aurelian_burial_vault` from unexplored terrain and walk through the surface stair, entrance, descending corridor, and chamber. A locate result by itself does not establish that the structure is complete.

Existing NPCs, wagons, cargo, and campaign data carry forward. **Already generated Burial Vaults will not gain the new corridor or chamber.** Use unexplored terrain for corrected vaults, or test in a fresh world. Do not delete your world or regenerate inhabited chunks as part of this update.

For first-time setup, see [Admin setup](docs/ADMIN_SETUP.md). For what changed and what was tested, see [Release notes](RELEASE_NOTES_0.16.0-alpha.5.md).
