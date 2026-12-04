# alpha.8 changes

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
