# FORAGER 0.16.0-alpha.7 test patch

This is the next integrated test candidate, based on the audited alpha.6 Paper source. It is not a claim of completed Survival balance testing or complete Java/Bedrock rendering parity. Install the matching plugin and Java resource pack together.

## What changed

- Open progression: basic equipment upgrades, exploration, crafting and four village service roles are available without the old Orin/forge/casting sequence. One mine discoverer opens excavation. The first verified generated FORAGER structure discovery awakens magic for everyone.
- Four excavation projects retain their previous material quantities. Default participation is three distinct UUIDs with at least 10% normalized credit each. Reserved credit prevents a single donor from consuming all qualification opportunities. Completed shares and receipts persist. Project rewards have confirmed, one-time choices.
- Nineteen personal advancements, public Story/Rewards menus, 69 trader offers and independent shared structure/antiquity discoveries. Prices and reward definitions are in `traders.json` and `advancement-rewards.json`.
- Six Beacons can be prepared by any eligible explorer. The sixth does not auto-start the encounter. The Plinth shows readiness and starts a ten-second countdown, with a second eligibility check at commitment. Production party size remains separately configurable, default six. Six Beacons are always required.
- Explicit boss tests start and stop independently of production deposits, victory, campaign rewards and Forge doors. Production victory unlocks Ancient Forge crafting. First-victory bundles are once per player; already-rewarded combat participants can receive one repeat Sentinel Shard per UTC day.
- Wagon WASD driving uses a persistent heading and correct off-rail movement, with whole-hull obstruction checks, reverse, braking, a missing-horse stop, passenger seats and 108 cargo slots.
- Open-face hood, detailed purple/gold robe, matching Arcane Leggings, equipment-slot metadata migration, Java pack and experimental Geyser clothing companion. This artwork has a fixed purple/gold appearance; the retained leather dye metadata does not tint the new cloth layers.
- Surveyor, Excavator, Fortune/Silk Delver and Ancient Forge picks. Tier II staff rewards now include Strike's Force Lance and Darkness's Umbral Snare. There are 44 spells in the catalog.
- Write-ahead inventory payments and durable parcel receipts protect contributions, trades, Forge crafting and Beacon deposits against retries and restart interruption. Conflicting unpaid inventory snapshots pause recovery rather than overwriting a player's changed inventory.

## Package layout

- `cowboys-and-casters/`: complete source, unpacked embedded datapack, Java resource-pack source, Geyser clothing source, wrapper and build workflow. No Git metadata.
- `artifacts/forager-paper-0.16.0-alpha.7.jar`: installable Paper plugin. This is NOT the sources JAR.
- `artifacts/forager-resource-pack-0.16.0-alpha.7.zip`: matching Java client pack. Keep this ZIP zipped.
- `artifacts/forager-bedrock-clothing-0.16.0-alpha.7.mcpack`: experimental clothing-only Bedrock companion.
- `artifacts/forager-clothing-v2.json`: matching Geyser item mappings.
- `artifacts/forager-datapack-0.16.0-alpha.7.zip`: reference copy of exactly the embedded datapack. Do not also install it alongside the plugin-provided pack.
- `Apply-Source.ps1`: applies source to a clean Cowboys & Casters checkout on a new feature branch with an external backup. It does not commit, push, merge or deploy.
- `validation/`: build, runtime, restart and migration evidence. The probe source is for an isolated lab, not a plugin to install on your real server.

## Push the full source from Windows

Extract the package. Open PowerShell in its outer folder containing `Apply-Source.ps1`.

If you need a fresh checkout:

```powershell
git clone https://github.com/thehappykraken/cowboys-and-casters.git "$env:USERPROFILE\Downloads\cowboys-and-casters"
```

Apply to that clean checkout:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\Apply-Source.ps1 -RepoPath "$env:USERPROFILE\Downloads\cowboys-and-casters"
Set-Location "$env:USERPROFILE\Downloads\cowboys-and-casters"
.\gradlew.bat clean build
git status --short --branch
git diff --stat
```

Review the diff against the current owner source, particularly if it has advanced since the audited alpha.6 baseline. The helper creates a feature branch from fetched `origin/main`; it never pushes main. When ready:

```powershell
git add .
git commit -m "Add open progression and alpha.7 gameplay fixes"
git push -u origin HEAD
```

Open a PR in `thehappykraken/cowboys-and-casters`. Its existing build workflow remains on the owner's ARC runner, builds the embedded datapack from source and produces the matching packs. The artifact glob now excludes the sources JAR from installable uploads. CI may name the JAR with a short commit hash. `/forager build` separately reports semantic release alpha.7.

## Install on the test server

1. Stop the preview/test server and back up its worlds, player data, the entire `plugins/ForagerLostAges` folder and relevant Geyser settings/packs together.
2. Replace the old FORAGER plugin JAR in the existing server plugin location with the regular alpha.7 JAR, or use the owner's established server-repo image/preview workflow with the new CI artifact. Keep only one FORAGER plugin JAR. This package does not replace the server Dockerfile, Helm chart or preview infrastructure.
3. The plugin embeds and registers its datapack. Remove old separately installed FORAGER datapack copies from the test world's datapacks folder to avoid duplicates. Preserve unrelated packs.
4. Replace the Java pack in your local `.minecraft/resourcepacks` folder, enable it above conflicting packs, and disable old FORAGER copies. Rejoin or reload resources. Hosting is optional for this local test. If the owner hosts it, the configured SHA-1 must match the new exact ZIP; hashes are supplied in `SHA256SUMS.txt` and `RESOURCE_PACK_SHA1.txt`.
5. Restart Paper 26.3 on Java 25. Use `/forager build`, `/version ForagerLostAges`, `/datapack list enabled` and `/forager doctor`. The enabled provider should include `ForagerLostAges/provided`. A missing hosting URL says automatic delivery is unavailable; it does not diagnose a missing local client pack.
6. Review migration messages and the setup check. Do not delete the plugin data folder just to silence a warning. Old partial excavation totals have no per-player attribution; they are paused with their materials preserved. An admin can explicitly return those totals to a named recipient with `/forager excavation returnlegacy PlayerName`, then redistribute them. Completed stages stay completed. Legacy discoveries, currencies, skills, spells and victory are retained without retroactive project claims.
7. Test the role NPCs and stations in the village. Existing stable IDs are `mine_foreman`, `blacksmith`, `orin`, `arcanist`, `spellweaver`, `stable_keeper`. New labels identify the Combat Quartermaster and Arcane Scholar. Existing `/forager npc spawn <id>`, `/forager campaign setmine` and `/forager finale setarena` remain available to admins. Place the registered FORAGER station/door items rather than ordinary renamed blocks.

The default production encounter requires six living Survival/Adventure players inside the arena. If the preview has fewer than six slots, the owner must deliberately configure a feasible multiplayer count of at least two using `campaign.minimum-finale-players`. This setting is independent of the three excavation contributors and six Beacon count. Do not merge main just to launch a preview.

## Quick test commands

```text
/forager build
/forager doctor
/forager selftest
/forager story
/forager rewards
/forager status
```

For the clothing and gear, replace `PlayerName` with the exact player name:

```text
/forager give PlayerName arcane_hood
/forager give PlayerName arcane_robe
/forager give PlayerName arcane_leggings
/forager give PlayerName surveyor_pick
/forager give PlayerName excavator_pick
/forager give PlayerName delver_pick
/forager give PlayerName delver_silk_pick
```

Equip the hood, chest piece and leggings in their corresponding armor slots. Hold an item and use `/forager inspect` to check its carrier, model, revision and equipment asset. `/forager give` is an admin inventory grant, not a progression trigger.

For an isolated fight, stand in a clear test area with room for the Sentinel and six conduits:

```text
/forager finale test start
/forager finale status
/forager finale test stop
```

The temporary arena is eight blocks in front of the administrator. It uses the real boss mechanics and can hurt players. It does not consume prepared production Sigils, grant FORAGER victory rewards, advance the campaign or open the Ancient Forge. The boss bar is labeled TEST. Defeating it cleans up the test session. Legacy `/forager testmode solo on` is retired to avoid accidentally advancing real shared progress. These commands do not roll back inventory use, ordinary world damage or vanilla achievements. Use a disposable staging snapshot for a full replay.

For normal progression, explore genuine generated structures, recover the four antiquities, discover the marked mine, and contribute through the Ledger with three meaningful contributors. `/forager story` lists all missing finale discoveries. Fill six separate registered Beacons, then use the nearby Plinth's readiness/activation menu. Legendary crafting is in `/forager ancientforge` and requires production victory plus proximity to the registered Ancient Forge doors.

## Known limits before production

- Java worn appearance, custom trims, model layering, wagon slopes/slabs and Bedrock client rendering still need human client checks. Automated server assertions do not prove visual quality or balanced Survival pacing.
- Geyser companion covers Hood/Robe/Leggings only. It is not a complete port of station, wagon, NPC, boss, GUI or custom-trim visuals. See `cowboys-and-casters/geyser/README.md` for the v2 mapping and `.mcpack` placement. Until a complete Bedrock GUI pack is tested, `ui.themed-menus: false` avoids Java custom-font decorations for mixed-client testing.
- Source remains Paper 26.3/Java 25. A different deployed server/API version needs a separate compatibility build.
- Historical project donations cannot be assigned to individuals when older files never recorded that detail. The refund workflow is deliberate and retains an administrator-visible audit boundary.
- There is no partial YAML-only checkpoint restore command. Use a stopped server/world snapshot for a coherent replay of inventories, entities, blocks and plugin receipts.

Read `validation/RESULTS.md` for the exact verified scenarios and `cowboys-and-casters/docs/ART_ASSETS.md` for asset source paths and generation notes.
