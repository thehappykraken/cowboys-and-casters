# Changelog

Newest first. Version numbers come from `gradle.properties` and `src/main/resources/release.json`.

## Unreleased

### Security hardening

- `/forager doctor` is admin-only (`forager.admin`).
- Wagons: placement respects protection plugins and `wagons.max-per-player` (default 10; admins exempt). Only the owner (or an admin) can drive, harness a tamed horse of theirs, load villagers, or release the horse; rear seats stay open. Cargo access follows wagon ownership, not land claims: owner and admins always, others only with `wagons.public-storage: true`. New `/forager wagon remove` dismantles an owned wagon and drops its cargo and item. The harnessed horse is no longer teleported into blocks.
- Deepvault Survey: Overworld only, server-wide cooldown (`deepvault.survey-global-cooldown-seconds`), radius capped at 100 chunks. Defaults changed to `survey-radius-chunks: 100` and `survey-find-unexplored: false`; existing configs keep their values (the radius is capped regardless).
- Evertorch torches are tracked in chunk data instead of `placed-objects.yml`. Legacy `evertorch_flame` entries are dropped on startup and those torches become ordinary torches. Per-chunk lookup now uses an index instead of scanning every placed object.
- Evertorch dynamic lights are recovered from chunk data after a crash; the `dynamic-lights.yml` recovery file is no longer written (a legacy file is consumed once and deleted).
- Item-stored enchantment levels (max 3), equipment ranks (damage 3, others 5), focus affinities (max 8), loaded spells and Evertorch charges (max 64) are clamped on read; forged items cannot exceed them.
- Resurrection no longer intercepts `/kill`. Soulbound handles deaths at `MONITOR`, after other plugins decide keepInventory.
- Obsidian Messenger respects denied item use and uses visual lightning plus 5 direct damage instead of real lightning.
- Summon Undead: spawned through the spawn event, only targets hostile monsters, and drops no items or XP. Wall spells no longer delete arrows or tridents; they stop them. Spell knockback respects claims.
- Aurelian discovery and collection saves only write the profile when something new was discovered.
- New optional soft dependency on GriefPrevention (`compatibility.griefprevention`, default `true`).

### Spell and wagon fixes

- Aimed spells (Call Lightning, Fire Bolt, Frostbite, Umbral Drain and the other direct spells) can now hit players where PvP is allowed: world PvP on and, with GriefPrevention, neither player fresh-spawn immune nor standing in a PvP safe-zone claim. Players in creative or spectator mode are never targeted. Gust and Force Tap knockback on players follows the same rule. Area spells stay hostile-only.
- Area, beam, wall and field spells, Bound Dead and the Obsidian Messenger now treat every hostile mob as an enemy, including slimes, magma cubes, phantoms, ghasts, hoglins, shulkers and the Ender Dragon. Neutral endermen, zombified piglins and piglins are only hit once they are targeting a player, so spells no longer anger a peaceful piglin group.
- Breach Sentinel conduits are valid targets for area, beam, wall and field spells and for Bound Dead, so staff casters can help break the shield. Every finale actor counts as hostile regardless of the entity type that carries it.
- Lightwell, Healing Circle, Sanctuary and the Aurelian Sunrise aura heal only allies: the caster, scoreboard teammates, and players the caster could not fight under the PvP rules. With PvP off, everyone nearby is still healed; with PvP on, opponents are not.
- Summon Undead works everywhere again; the GriefPrevention PvP gate is gone because Bound Dead can never target players. Damage from Bound Dead and their arrows is cancelled unless it hits a hostile, so stray skeleton arrows no longer hurt players, villagers, animals or NPCs.
- Focuses no longer show a dead Wand/Staff Initiate lock. Open progression already lets every wand and staff cast without those skills, so the "Unlock … Initiate" messages and locked menu text are gone, and the skill descriptions now say they open the advanced wand or staff skills.
- Spell recasts respect vanilla hit protection: no cast recovers faster than the 10-tick hurt cooldown, so a recast never lands inside a target's protection window and wastes mana. The default `magic.spell-cooldown-ticks` rises from 8 to 16 so Quickcasting, Quick Channel and Stable Channel still shorten casts down to that floor. Existing configs keep their value; the 10-tick floor applies regardless.
- Spell descriptions match what the spells do: Ice Wall and Wind Wall describe their projectile-stopping barrier instead of a Resistance buff, Tempest is a damaging, slowing storm rather than a ward, Frostbind no longer promises Weakness, the healing fields no longer promise Regeneration, and Cataclysm no longer promises knockback.
- Umbral Drain damage scales with Potency and spell-power gear, like its self-heal already did.
- Spell knockback (Gust, Force Tap, Repulse, Shockwave, Frost Nova, Updraft, Ice/Wind Wall) follows the same protection rules as a melee attack by the caster: the plugin fires a synthetic attack, so GriefPrevention judges it with the caster's claim trust instead of the old "despawnable or container trust" shortcut. The Breach Sentinel and its conduits are never moved, so the boss cannot be pushed out of its arena; hostiles that cannot be moved still take the spell's damage and slowness.
- Wagon unloading checks claim trust at the drop point. Villagers and other non-player passengers stay aboard when the owner lacks container trust in the claim they would be dropped into, matching the trust already required to load them.

### Packaging

- The datapack is now bundled in the plugin JAR and registered through Paper's datapack discovery (`PluginBootstrap`, `paper-plugin.yml`). The standalone `forager-datapack-*.zip` is no longer built or installed; delete any copy left in `WORLD/datapacks/`.
- The plugin descriptor moved from `plugin.yml` to `paper-plugin.yml`, which Paper requires for a bootstrapper. `/forager` (alias `/fla`) is now registered through Paper's command lifecycle event instead of `plugin.yml`.
- The resource pack is still a separate ZIP at a direct HTTPS URL; Paper only sends clients a URL and SHA-1.

### 26.3 data and resource pack migration

- Targets Paper 26.3 (data pack format 121.0, resource pack format 97.1). `paperVersion` is `26.3.build.253-stable` and `api-version` is `26.3`.
- `trim_material`: `asset_name` replaced by `palette_id` (`forager:trim/<material>`).
- `worldgen/configured_feature` renamed to `worldgen/feature`; the ore `config` wrapper is flattened.
- Block states use `"minecraft:id"` strings or `{id, properties}` instead of `{Name, Properties}`.
- Structure `spawn_overrides` use `count` instead of `minCount`/`maxCount`.
- Loot table `functions` became `modifier`, and each `function` key became `type`.
- The root advancement `chapter1/awaken_the_forge` now declares a `background`, which 26.3 requires for visible roots.
- Resource pack: `assets/minecraft/atlases/armor_trims.json` is gone. Material palettes moved from `textures/trims/color_palettes/` to `textures/palettes/trim/`, and the trim item atlas uses `palette_key: minecraft:trim_base`.
- Runebound and Stargazer trims declare `forager:trim_base` as their base palette in `*.png.mcmeta`. It is an 8-color palette with white at index 2, so they take color 3 of every material palette, which is the old flat color for the Forager materials. The old `*_flat` palettes and `white_key.png` are removed. The eight Forager palettes also remain in `textures/trims/color_palettes/` because `assets/minecraft/atlases/items.json` still references them for trim item sprites. Vanilla materials now show their own palette color 3 on these two patterns instead of the former custom flat colors.

### Runtime

- Finale health is clamped to the server attribute cap.
- Failed finale starts clean up spawned actors and keep deposited Sigils.
- Station migration backs up carrier data and preserves unrelated blocks and occupied lecterns.
- Survival station pickup is sneak + left-click.
- Five runtime classes (DeploymentDiagnostics, MenuService, FinaleService, WagonService, PlacedVisualService) were reconstructed from the stationfix JAR.

### Repository cleanup

- Config: `magic.regeneration-per-second` and `magic.spell-cooldown-ticks` now live under a top-level `magic:` section in `config.yml`. The code always read them there; the former copies under `campaign:` were silently ignored. Servers that edited the `campaign.*` copies must re-enter the values under `magic.*`. Existing server `config.yml` files are not migrated.
- Config: `finale.minimum-participation-damage` (10) and `finale.minimum-participation-healing` (5) are now documented in the shipped `config.yml`; the code already read them with these defaults.
- `/forager build` reads the release, state schema and clothing revision from `release.json` instead of hardcoded text.
- Bedrock clothing companion manifest version is `0.16.11`; `tools/validate_distribution.py` now fails when it drifts from `release.json`.
- The resource pack's `forager-release.json` is generated from `release.json` during the build instead of being a committed copy.
- Removed stale release snapshots (`artifacts/`, `validation/`, checksum and manifest files, the alpha.9-era start notes) and `tools/prepare_entity_models.py`, which could not run against the current model layout. The server-level probe `validation/PatchProbe.java` and the older evidence are recoverable from git history.
- Removed the unused `offlinePaperApi` / `../manual-deps` Gradle branch.
- Removed unreferenced resource-pack files: the `*_flat` trim palettes, `white_key.png` and two orphaned scroll item models. Five oversized (1254x1254) item icons and `pack.png` were downscaled to 256x256, making the resource pack about 6 MB smaller (16.6 MB to 10.5 MB).
- Decompiler-style Java (`WagonService`, `FinaleService`, `MenuService`, `DeploymentDiagnostics`) was cleaned: redundant casts, `this.` prefixes and numbered locals are gone, and fully qualified names became imports across the plugin. The compiler now runs with `-Xlint:cast,unchecked,deprecation`.
- `tools/validate_open_progression.py` and `tools/validate_entity_patch.py` were reformatted and use explicit failures instead of `assert`. `tools/requirements-assets.txt` lists the optional asset-generator dependencies.
- Documentation consolidated: release and patch notes live in `CHANGELOG.md`, client checks in `docs/CLIENT_ACCEPTANCE.md`, and stale progression, compatibility and build statements were corrected.

## 0.16.0-alpha.11

### Frontier NPCs

All six NPCs use original player-proportioned Java item display models with a shared body design and separate role-specific texture atlases. The Stable Keeper prototype informed the common design. Orin wears an explorer coat, hat and satchel; the Foreman has a lamp helmet and overalls; the Blacksmith has a heavy apron, gloves and hammer; the Arcanist has a blue scholarly outfit, cap, glasses and book; the Spellweaver wears purple/gold robes and an open-face hood; the Stable Keeper wears a Western vest, bandana and cowboy hat. The actor, role IDs, merchant menus, dialogue and progression remain the existing system. Existing tagged NPCs display the new model on resource-pack update; no respawn or world migration required. Models are static item displays, not animated player entities.

The generator `tools/prepare_player_npcs.py` produces these models, texture atlases, item definitions and the cowboy hat. It uses Pillow and NumPy and is optional for contributors editing the artwork. Checked-in output is part of the normal Gradle build; Python dependencies are not required for ordinary asset validation. Existing Sentinel model and all legacy non-NPC assets remain in place.

### Cowboy Hat

A new cosmetic item `forager:cowboy_hat` is crafted from four ordinary leather in a crafting table. Put one leather in the center of the top row and three leather across the row directly under it. Recipe discovery occurs on login. Equip with right-click or place it in the helmet slot. It occupies the helmet slot (it cannot be worn with another helmet), gives no armor bonus, does not take armor damage, and can be swapped normally. It uses a non-armor item with a native head-slot equippable component and a 3D item model, based on the Stable Keeper hat. No custom client mod is required.

Admin test command: `/forager give <player> cowboy_hat 1`. This is a Java visual feature. Bedrock companion remains experimental and does not implement the new NPC/hat visuals.

### Release scope

This pass updates NPC presentation and adds the wearable item. Alpha 10 gameplay and campaign behavior remain the baseline. The previously documented wagon rollback-veto edge case, robe dye rendering, and automatic wagon camera switching remain outstanding. No production world or remote Git repository was modified.

### Install

Stop server and back up existing world/plugin data. Replace the old JAR with the Alpha 11 JAR, keeping exactly one FORAGER plugin in the plugins folder. Datapack is embedded. Update the Java resource ZIP and, if hosted, its SHA-1 and URL. Remove test overlay packs from the client so they cannot override the new models. Run `/forager build` and `/forager doctor`.

## 0.16.0-alpha.10

### Wagons

The reference minecart is now hidden using server entity visibility, including viewers who are already connected. The wagon model, interaction box and dedicated player seats remain separate visible/interactable entities. The carrier also has physics disabled; terrain clearance is controlled by the wagon movement code.

A hitched horse has its original AI and gravity recorded before both are temporarily disabled. Both destinations are checked before each drive step. The horse moves first; if the wagon teleport is cancelled, the horse is rolled back. If a horse teleport is cancelled, the wagon does not move. A clear supported hitch point is required for new harnesses. The tick loop repairs a displaced horse's position when the hitch point is clear, and reapplying the same harness no longer requires clearing the link first. Another horse cannot silently replace a still-linked horse. Explicit unhitch and plugin shutdown restore original AI and gravity. Horse load recovery also releases leftover state when its wagon link has been removed.

The wagon is authoritative: if terrain does not accommodate both bodies, movement stops rather than letting the horse independently walk away. Reconnect the same loaded horse using the harness, or use the owner's Unhitch control if necessary. An unloaded/dead horse is not replaced automatically.

Rear third person cannot be selected through a normal Paper server-side perspective API for vanilla Java clients. Boarding the driver seat shows the Toggle Perspective hint (F5 by default). Automatic camera selection remains unimplemented; a cooperating client mod would be needed for a reliable perspective change. No spectator-mode workaround is used.

### NPCs and Sentinel

All seven baked item models referenced `forager:visual/materials`, while the item atlas registered `forager:item/visual/materials`. Both PNG copies exist, which is why the former file-existence validator missed it. The models and their generator now use the registered item sprite. No replacement artwork was necessary. The new validator verifies the registered sprite, actual PNG and face references as well as geometry.

NPC and Sentinel displays follow actor position and yaw with pitch forced to zero. NPCs can no longer tip forward when the underlying villager looks down.

### Spells

Aimed direct-damage spells can target ordinary passive, neutral and hostile living mobs. Players, armor stands, invulnerable actors, FORAGER NPCs and bound summons are excluded. This deliberately does not enable spell PvP. Area effects retain their existing hostile-only selection.

Direct spells validate one ray-traced aim before mana or cooldown is spent. A miss does not spend mana. The same target is used for execution, and block collisions still prevent targeting through walls.

Call Lightning accepts either a creature or a block hit. It displays a lightning effect at the hit point and damages a directly targeted creature. A block-targeted strike is visual; it does not ignite terrain or damage every creature nearby. Lightning now also applies the existing spell-power multiplier. Aiming into empty air returns failure without a mana charge.

### Evertorch

Alpha 9 still contained the Evertorch item, recipe, held light and placement logic. Its Ember was behind the Mine Foreman's tier-one stock, making access easy to miss. Alpha 10 adds:

- A Mine Foreman Evertorch assembly offer at the same tier as the Ember, after the first excavation stage. It costs one Ember, one Blaze Rod and one Stick, exactly like crafting.
- A player-accessible `/forager evertorch` guide describing acquisition, crafting, held light and charges. It also reports when held light is disabled by the server's automatic-world-edits setting.
- Clearer item lore describing main-hand placement and light in either hand.

The crafting-table recipe remains a vertical Ember, Blaze Rod and Stick. An Evertorch has 64 placement charges. Held light does not spend those charges. Admin test command: `/forager give <player> evertorch 1`.

### Robes and future dye support

Current purple-and-gold artwork is preserved. The item is leather and can hold a color value, but its equipment layers lack `dyeable` definitions and the artwork is precolored. Changing item data alone therefore does not recolor the visible robe. Lore now identifies the current fixed-color behavior.

The implementation path is to separate neutral cloth shading into a dyeable base layer, preserve gold/details in a fixed overlay, add `dyeable` metadata to each worn layer and a matching dye tint to the inventory item, then test vanilla dye mixing, washing, trims and metadata preservation. Keep the present purple as the default and retain existing saved dye values. See docs/DYE_AND_CAMERA.md. Dye rendering is deferred, not claimed fixed in this patch.

### Validation

The Java 25 build and all required Gradle checks pass. There are 32 passing JUnit tests. The real headless Paper 26.3 lab passes 75 main checks and 6 restart checks, plus the plugin's 259 self-test checks. Live checks include passive-mob lightning, block lightning, miss/no-mana behavior, upright NPCs, held Evertorch light, torch placement and charges, wagon step ascent/descent, recovery from horse displacement, both cancelled-teleport paths, carrier visibility state, seat/cargo recovery, and restart persistence.

These are server and artifact checks. A real client has not rendered Alpha 10 here, so verify NPC/Sentinel textures, minecart visibility and pose in-game. Bedrock clothing remains experimental. Existing world/progression requirements are unchanged.

## 0.16.0-alpha.9

### Wagon persistence and recovery

Wagon seats are persistent entities so their villager passengers survive chunk saves. Passenger assignments remain recorded when entity handles are unloaded. Startup loads the nearby assembly chunks before replacing old parts and reattaching passengers. Missing seats and displays can be repaired when their chunk entities are loaded. Wagon YAML saves now use an atomic replacement where supported. Stationary parts no longer receive redundant teleport requests, and recovery checks avoid loading an absent chunk just to inspect its entities.

A hitched horse cannot be mounted directly. The owner can select Unhitch horse in the wagon controls while the driver seat is empty. Dismount an occupied horse before hitching it. Other players cannot unhitch another owner's wagon.

Existing wagon records and cargo are retained. Back up the server world and plugin data before replacing the JAR. This patch cannot reconstruct villagers already lost by alpha.8's nonpersistent seats.

### Scroll study and rewards

The study view lists each owned spell once, shows quantity and learned state, and paginates 18 unique spells per page. Study and equipped-focus page selections are separate. Learning consumes one scroll; known spells retain the scroll.

Affinity starter staff rewards now include the matching rank-one staff spell. New staffs already have the needed affinity rank, so study and equip the scroll to begin casting. Rewards already delivered are not replaced or granted again.

Three trader upgrades have been corrected: Blast offers Repulse, Strike offers Fire Strike, and Darkness offers Umbral Drain. All eight affinity upgrade offers now use wand spells with their named affinity. Mixed-affinity rank requirements still apply and appear on the scroll tooltip. Offer IDs and purchase receipts are preserved.

### Release identity

The Java pack, bundled datapack, and experimental Bedrock companion identify alpha.9. The Java pack includes forager-release.json. Distribution validation checks the JAR, source, resource pack, and datapack semantic labels, including builds whose artifact version is a Git commit hash.

The alpha.8 clothing art, matching leggings, NPC geometry, Sentinel model, dialogue, and native trading interface are retained. Clothing revision remains 8 because the textures and equipment definitions are unchanged.

Excavation thresholds, required contributors, independent discovery progress, production finale requirements, and Ancient Forge gating are unchanged.

### Installation

1. Stop the server and back up its world and plugins/ForagerLostAges data.
2. Replace the existing ForagerLostAges JAR with the alpha.9 JAR. Keep exactly one version of this plugin in plugins. Preserve other plugins.
3. Keep the embedded datapack installation managed by the plugin. Do not add a second external copy of the supplied datapack ZIP.
4. Start the server. Run /forager build and /forager doctor.
5. Activate forager-resource-pack-0.16.0-alpha.9.zip in the Java client above older FORAGER packs. Its pack.mcmeta must be at the ZIP root. The full Java ZIP is approximately 23 MiB; the small experimental Bedrock companion is not interchangeable.
6. If the owner hosts the pack, update both the pack URL and SHA-1 from this release's checksums, then reconnect clients.

### Verification limits

Automated verification uses the real headless Paper server and simulated players. It does not establish real-client rendering on desktop Java, MJLauncher, or Bedrock. Bedrock clothing remains experimental. A full live multiplayer progression and production reward acceptance pass is still required; this is an alpha test patch.

## 0.16.0-alpha.8

- Reassemble Sentinel and NPC model parts using their original pivots. Models are
  normalized to a feet origin. NPCs are 1.95 blocks tall and Sentinel 3.2 blocks.
- Follow invisible actors directly, rather than mounting visuals above their heads.
  NPC displays are repaired after loading. Sentinel collision scale is adjusted.
- A dedicated front driver seat replaces mounting the minecart at floor level.
  Seven rear seats support players and adult vanilla villagers. Named story NPCs
  are excluded from loading. Boarding is explicit through wagon controls or
  /forager wagon load. Owner-only unloading finds solid, clear nearby ground.
- Harnessed movement checks both horse and wagon clearance and grounded surfaces.
  Short authoritative movement steps replace derailed cart physics. One-block
  rises and drops are allowed; water, hazardous blocks, deep gaps and narrow
  corridors are rejected. This is not unrestricted horse jumping or pathfinding.
- Persist villager passenger IDs across ordinary server restarts; restore to seats.
- NPC greetings and role-specific lore are in chat with clickable topics, shared
  story, rewards, services and trading. Public commands recheck NPC proximity.
- Native villager merchant screen replaces the shop chest menu. Existing shared
  progression tiers, daily/lifetime limits and journaled purchases are retained.
  Each result click buys one bundle, including shift-click. Vanilla's two visible
  ingredient slots cannot show three-cost offers: their result tooltip lists the
  full price; extra reagents are charged from inventory. The screen refreshes after
  each successful purchase. Stock remains per player.
- The Spellweaver shares scholar stock; Stable Keeper sells harnesses and leads.
- Restore the ORIGINAL illustrated hood and robe item icons from alpha.1. Retain
  corrected transparent wearable UV layers and the matching leggings. The original
  alpha.1 wearable sheet was a placeholder, so it is deliberately not restored over
  the repaired armor sheet. No client renderer can directly wear an inventory icon.
- Scrolls show focus type, tier, mana cost and every required affinity rank.
  Existing scroll lore and clothing components migrate on reconnect without
  discarding names, enchantments or focus state.
- Workbench accepts studying from a scroll list, distinguishes learned, missing
  affinity, ready, equipped and active spells, and explains learning versus equipping.
  It lists exact missing ranks. Known spells can be removed without meeting their
  original affinity prerequisites. Equipping never consumes another scroll.
- Replace outdated linear quest directions in the legacy journal.

Shared campaign schema remains 2. No progress resets or automatic boss unlocks.
The existing isolated /forager finale test start|stop remains the solo test path.

Client checks remain necessary: armor appearance with your skin, eye position while
riding, model alignment while moving, and merchant behavior with other server plugins.
Bedrock clothing remains experimental; this patch targets the reported Java problems.

## 0.16.0-alpha.7

- Open progression: basic equipment upgrades, exploration, crafting and four village service roles are available without the old Orin/forge/casting sequence. One mine discoverer opens excavation. The first verified generated FORAGER structure discovery awakens magic for everyone.
- Four excavation projects retain their previous material quantities. Default participation is three distinct UUIDs with at least 10% normalized credit each. Reserved credit prevents a single donor from consuming all qualification opportunities. Completed shares and receipts persist. Project rewards have confirmed, one-time choices.
- Nineteen personal advancements, public Story/Rewards menus, 69 trader offers and independent shared structure/antiquity discoveries. Prices and reward definitions are in `traders.json` and `advancement-rewards.json`.
- Six Beacons can be prepared by any eligible explorer. The sixth does not auto-start the encounter. The Plinth shows readiness and starts a ten-second countdown, with a second eligibility check at commitment. Production party size remains separately configurable, default six. Six Beacons are always required.
- Explicit boss tests start and stop independently of production deposits, victory, campaign rewards and Forge doors. Production victory unlocks Ancient Forge crafting. First-victory bundles are once per player; already-rewarded combat participants can receive one repeat Sentinel Shard per UTC day.
- Wagon WASD driving uses a persistent heading and correct off-rail movement, with whole-hull obstruction checks, reverse, braking, a missing-horse stop, passenger seats and 108 cargo slots.
- Open-face hood, detailed purple/gold robe, matching Arcane Leggings, equipment-slot metadata migration, Java pack and experimental Geyser clothing companion. This artwork has a fixed purple/gold appearance; the retained leather dye metadata does not tint the new cloth layers.
- Surveyor, Excavator, Fortune/Silk Delver and Ancient Forge picks. Tier II staff rewards now include Strike's Force Lance and Darkness's Umbral Snare. There are 44 spells in the catalog.
- Write-ahead inventory payments and durable parcel receipts protect contributions, trades, Forge crafting and Beacon deposits against retries and restart interruption. Conflicting unpaid inventory snapshots pause recovery rather than overwriting a player's changed inventory.

## 0.14.0-alpha.2 — Paper audit release

- Rebuilt Chapter I as a Paper 26.2 plugin using Java 25.
- Converted approved assets to a required vanilla-client resource pack.
- Converted Aurelian ruins and Deepvaults to a Paper-safe datapack.
- Reimplemented persistence, progression, skills, magic, equipment, trims, Evertorch, community campaign, NPCs, wagon, finale, rewards, and Forge Doors through the Paper API.
- Added automatic campaign milestones and minimal one-time admin setup.
- Added GitHub Actions, server install scripts, release validation, compatibility documentation, and a full staging checklist.

This is an alpha intended for a complete staging playtest before use on the live server.

### Complete-system audit changes

- Fixed wagon storage serialization and open-inventory shutdown saves.
- Added real biome-specific shard ore generation for new Paper chunks and corrected configured-feature references.
- Added enforced campaign gates for Orin, the Forge, magic, the Ledger, and the finale.
- Added natural Knowledge, Artisan Point, and Mastery discovery rewards.
- Made all six launch skills functional and preserved Resonant Mind's Mana bonus.
- Added effective physical, defensive, and five magic equipment-rank paths.
- Added initial shard affinity to crafted wands and staffs, spell unloading, and maximum-rank protection.
- Corrected spell behavior and descriptions, plus Bound Dead targeting.
- Made finale rewards safe for offline players and full inventories.
- Added stale-finale recovery, persistent Forge Door opening, and properly timed Sentinel abilities.
- Prevented avoidable Obsidian Messenger loss on logout or clean shutdown.
- Reduced dynamic-light disk writes and protected pre-existing light blocks.
- Expanded release validation to cover runtime spell effects, loot item models, worldgen references, and critical regressions.
