# Cowboys and Casters / FORAGER Paper 0.16.0-alpha.1

Corrective Chapter I release built from the attached 0.15.0-alpha.1 source. Target: Minecraft and Paper 26.2, pinned Paper API 26.2.build.133-stable, Java 25, Gradle 9.5.1.

## Corrections delivered

| Gap | Change in this release |
|---|---|
| Natural loot invisible to plugin mechanics | Accept validated `forager:item_id` and the plugin namespace. Normalize datapack loot and existing inventory items into canonical carriers and metadata. Remove legacy identity tags from normalized ingredients so exact recipes match. |
| Partial payment on failed purchases | Check the complete balance before consuming any items. Reject negative quantities. Ledger vanilla requirements exclude FORAGER items sharing the same carrier. |
| Skills missing from runtime | Load all 36 packaged nodes, costs and prerequisites. Preserve Forge mastery under its existing account. Wire all civilization effects and magic branch effects, including initiate gates, inscriptions, mana, cooldown, targeting and spell damage. Paginate the skill tree. |
| Mastery dead ends | Add one-time harvest and metal discoveries, Tideborn biome exploration, learned spell discoveries, and Artisan rewards for new ruins. Existing exploration rewards remain. |
| Orin catalog ignored | Serve the 11 authored offers with their original prices, results, discovery gates and unique claims. Preserve two supplemental Arcane Fabric and Survey offers, for 13 total. Orin's opening Edge offer grants the first Forge lesson. |
| Inert collectible items | Supply Crates grant 8 bread, 16 torches and 4 cooked beef; Coin Caches grant 4 Relic Shards. The craftable Antiquarian's Bell opens trading near Orin. A craftable Solar Fragment attaches to an offhand FORAGER weapon and implements its authored undead proc. |
| Damage rank specification ignored | Honed Runic Edge damage upgrades stop at rank 3, cost 0/2/3 Artisan Points, and require 0/10/25 Forge mastery. Existing higher ranks are retained, with further damage upgrades blocked. |
| Unsafe inventory menus | Use plugin-owned InventoryHolders and server action maps. Cancel inventory movement and drags in menus. Dispatch actions on the next tick and recheck the active menu and service requirements. |
| Watered-down navigation | Add full skill pagination, spell pagination, discovery pages, opening/expedition/finale journal pages, weekly event leaderboard and themed inventory backgrounds. Vanilla-title fallback is configurable. |
| Duplicate wagon cargo | Share one authoritative inventory for each 54-slot page, preserve page sessions through inventory close events, save cargo and position every five seconds, and avoid partial restore writes. |
| Wagon controls/recovery | Apply held input continuously, verify the harnessed horse is alive, retain riders while moving seats, restrict harness changes to the owner/admin, and remove stale actors as old chunks load. Cargo remains cooperative by default; owner-only storage is configurable. |
| Deepvault branch collisions | Add deterministic Grand and Final bridges before large rooms. Prioritize the mandatory reliquary branch. Preserve the original hub footprint and provide non-overlapping first branches. |
| Unreachable Sigil chests | Add a three-block-wide stair and upper walkway to all three reliquary chests. Mandatory bridges and the final room use stable processors. The reliquary retains its original entrance connector. |
| Finale deposits and readiness | Only six distinct living Survival/Adventure explorers can deposit, only within the configured arena. Use the deposited Beacon positions for conduits. Retry readiness automatically. Protect filled Beacons and show their filled model. |
| Finale completion/recovery | Keep arena chunks loaded during combat, clean stale actors and attached visuals, persist victory eligibility before delivery, record Chapter I completion, and open newly placed Forge Doors after victory. Admins can refund/clear invalid deposits. |
| Lost Soul Bound items and thrown hammers | Persist owner deliveries. Soul Bound items survive offline owners and restarts; hammer returns have a timeout and durable escrow. Full inventories keep deliveries queued. |
| Reward delivery loss | Queue finale items for each eligible player before marking the profile reward. Use item receipt tags during mailbox delivery and save player inventory before acknowledging delivery. |
| World mutation/protection gaps | Require right-click for item actions, honor denied interactions, expose correct proposed block types to placement checks, and guard tracked blocks against pistons/explosions. New Deepvault froglights carry explicit generated provenance. Honor the automatic-world-edit toggle for held lights. |
| Generic spell behavior | Make fields persist with captured cast values; barriers intercept hostile projectiles and repel enemies without replacing world blocks. Ray-traced targets and beams stop at solids. Summons are excluded from friendly damage. Spell damage cannot trigger melee upgrade/proc effects. |
| Chapter events absent | Persist rotating weekly Provisions, Arcane, Defense and Relics donation competitions, bounded scores, leaderboard, tied-leader rewards and admin controls. Shared excavation remains the main campaign route. |

## Verification for this exact release

- Java compilation and the Gradle build pass against the pinned Paper API.
- 15 unit tests pass: profile resources, focus behavior, spell catalog, the 36-node prerequisite graph, legacy aliases, loot identity namespaces, rejection of unknown items, and non-partial currency consumption.
- Static content validation passes: 132 indexed items, 42 spells, 530 JSON files, and 20 structure templates.
- 124 additional release checks pass, including typed NBT round trips, jigsaw target connections, merchant definition fidelity, skill requirements, room spacing and walking accessibility.
- The walking model finds 1,090 reachable standing positions in the final reliquary and a route adjacent to all three chests.
- Plugin JAR, datapack and resource pack are built together and checked as archives. Checksums are supplied with the deployment bundle.

Live Paper boot, registry loading, generated-world inspection, client rendering, multiplayer combat and protection-plugin compatibility were deferred at your direction. Geometry checks describe the packaged templates; they do not establish live jigsaw generation behavior.

## Installing or upgrading

1. Stop the server and retain a backup of the world and `plugins/ForagerLostAges`.
2. Replace the old plugin JAR and FORAGER datapack with the matching files in this deployment bundle. Keep the existing plugin data folder.
3. Host the new resource pack, then set its direct URL and the supplied SHA-1 in `plugins/ForagerLostAges/config.yml`. The old resource pack does not include the new menu font or filled Beacon model.
4. Merge the new `ui`, `events` and `wagons.public-storage` settings from the sample config. Missing keys use the new defaults.
5. Restart when you are ready for server validation. Use `/forager doctor`, `/forager selftest` and the included deferred-validation checklist.
6. New Deepvault geometry and generated-light provenance apply to new terrain. Existing generated rooms are not retroactively rebuilt.

The plugin name and data folder remain `ForagerLostAges`. Existing profiles, skills, gear, wagon cargo and campaign data are retained. On their first join, players who already had awakened magic receive both base Initiate skills; new players follow the authored tree. Previously loaded spells are not deleted. Legacy skill effects remain where they existed, while new nodes require their authored costs and prerequisites.

If old deposits refer to invalid Beacons, use `/forager finale clear` to queue Sigil refunds, set the correct arena, then place the Beacons again. `reset` only resets actors and retains deposits.

## Defaults introduced where the assets did not specify mechanics

- Weekly events rotate on Monday 00:00 UTC, after Frontier Expeditions opens. Provisions accepts bread, Arcane accepts Flame Shards, Defense accepts Defense Shards and Relics accepts Relic Shards. The per-player weekly score cap defaults to 1,024. Tied leaders receive 3 Knowledge and 2 Artisan Points; other contributors receive 1 of each. The leaderboard describes these as contribution competitions, not spellcasting or combat tournaments.
- Solar Fragment recipe: Centurion Seal above a Flame Shard, with gold to the left, right and below. Sneak-right-click the fragment with a weapon in the offhand to attach it.
- Antiquarian's Bell recipe: Relic Shard, vanilla Bell, Relic Shard in a horizontal row. Ring within 12 blocks of Orin.
- `observatory_discovered` is recorded on the first generated Deepvault visit. A separate Observatory structure is not present in the supplied templates.
- Magic offense targets hostile monsters. Temporary magic barriers affect projectiles and enemies; they are not permanent block walls.

## What this release does not add

The authored town, mine, forge interior and finale arena still use the documented one-time admin setup. Dedicated new town/Observatory blueprints, later chapters, firearms and dimensions are not supplied by this corrective Chapter I release. Paper uses vanilla block carriers, item displays and inventory menus; the original Fabric custom screens and native custom block IDs are not a vanilla-client feature.

The eight glazed terracotta carrier textures remain globally replaced by the resource pack, although only tracked generated ores produce shards. Old generated froglights do not acquire natural provenance automatically; this avoids converting player-built lights into relics. The Solar Fragment reuses the medallion artwork.

Normal restart and full-inventory recovery have durable code paths. A process crash at the exact boundary between vanilla player saves and plugin YAML writes still needs crash-injection testing; this release does not claim atomic transactions across those files. Wagon position/cargo autosaves have a five-second interval.

## Rebuilding

Use `./gradlew clean build` with Java 25. `check` runs both static validators and the unit tests. `python3 tools/full_test.py` remains available for later disposable-server validation. `python3 tools/repair_deepvault.py` reproduces the structure correction and is idempotent. The source bundle excludes build caches and generated binaries.
