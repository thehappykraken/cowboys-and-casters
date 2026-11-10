# Validation

Tests ran against the final deployment artifacts on **Paper 26.2 build 133 / Java 25.0.5**, using new isolated worlds. The normal overworld test seed was `734946`.

| Evidence | What it checks |
| --- | --- |
| `static-results.json` | ZIP checksums and entry integrity, JSON, PNG/Ogg, model limits, indexed items, local references, pack versions, and NBT templates. |
| `artifact-diff.json` | Rebuild reproducibility; the alpha.4 compiled classes and client assets are byte-identical, with only metadata changed in the JAR and client ZIP. |
| `main-results.json` | Runtime item and loot registration, all structure palette IDs, six non-operator player sessions, resource pack offer, mine and trade progression, skills, spell learning and damage, shrine discovery, all four ledger projects, NPC height, horse and wagon controls, shared cargo, and the six-player finale and rewards. |
| `restart-results.json` | Campaign victory, offline reward, queued delivery, player skills and spells, and both cargo pages after restarting the same server. |
| `worldgen-results.json` | Actual blocks, jigsaw pieces, and loot containers from fully generated region files: one Shrine, one Watchpost, one Deepvault, and six Burial Vaults. For each Burial Vault, a walking route on the generated blocks was checked from outside through the stair approach to the chamber chests. |
| `structure-locations.json` | Coordinates for reproducing the world-generation check. |

The multiplayer lab used server-side test sessions. The walkability check uses the saved block geometry, with two blocks of clearance and step/jump transitions of at most one block. The alpha.4 visuals were previously checked with a Minecraft client. This run verified that the alpha.5 pack offer carries the exact packaged hash and that its visual assets are unchanged. It did not test your live server or HTTPS pack host. World generation on other seeds, heavily edited terrain, or pre-existing chunks can differ.

The disposable test probe source is under `test-probe/`. Do not install it on your live server.
