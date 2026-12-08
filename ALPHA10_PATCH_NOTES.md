# FORAGER 0.16.0-alpha.10

This patch is based on the exact Alpha 9 source delivered in this conversation. The connected GitHub account could not read thehappykraken/cowboys-and-casters (404), so these files have not been pushed to that repository or compared with later remote changes.

## Wagons

The reference minecart is now hidden using server entity visibility, including viewers who are already connected. The wagon model, interaction box and dedicated player seats remain separate visible/interactable entities. The carrier also has physics disabled; terrain clearance is controlled by the wagon movement code.

A hitched horse has its original AI and gravity recorded before both are temporarily disabled. Both destinations are checked before each drive step. The horse moves first; if the wagon teleport is cancelled, the horse is rolled back. If a horse teleport is cancelled, the wagon does not move. A clear supported hitch point is required for new harnesses. The tick loop repairs a displaced horse's position when the hitch point is clear, and reapplying the same harness no longer requires clearing the link first. Another horse cannot silently replace a still-linked horse. Explicit unhitch and plugin shutdown restore original AI and gravity. Horse load recovery also releases leftover state when its wagon link has been removed.

The wagon is authoritative: if terrain does not accommodate both bodies, movement stops rather than letting the horse independently walk away. Reconnect the same loaded horse using the harness, or use the owner's Unhitch control if necessary. An unloaded/dead horse is not replaced automatically.

Rear third person cannot be selected through a normal Paper server-side perspective API for vanilla Java clients. Boarding the driver seat shows the Toggle Perspective hint (F5 by default). Automatic camera selection remains unimplemented; a cooperating client mod would be needed for a reliable perspective change. No spectator-mode workaround is used.

## NPCs and Sentinel

All seven baked item models referenced `forager:visual/materials`, while the item atlas registered `forager:item/visual/materials`. Both PNG copies exist, which is why the former file-existence validator missed it. The models and their generator now use the registered item sprite. No replacement artwork was necessary. The new validator verifies the registered sprite, actual PNG and face references as well as geometry.

NPC and Sentinel displays follow actor position and yaw with pitch forced to zero. NPCs can no longer tip forward when the underlying villager looks down.

## Spells

Aimed direct-damage spells can target ordinary passive, neutral and hostile living mobs. Players, armor stands, invulnerable actors, FORAGER NPCs and bound summons are excluded. This deliberately does not enable spell PvP. Area effects retain their existing hostile-only selection.

Direct spells validate one ray-traced aim before mana or cooldown is spent. A miss does not spend mana. The same target is used for execution, and block collisions still prevent targeting through walls.

Call Lightning accepts either a creature or a block hit. It displays a lightning effect at the hit point and damages a directly targeted creature. A block-targeted strike is visual; it does not ignite terrain or damage every creature nearby. Lightning now also applies the existing spell-power multiplier. Aiming into empty air returns failure without a mana charge.

## Evertorch

Alpha 9 still contained the Evertorch item, recipe, held light and placement logic. Its Ember was behind the Mine Foreman's tier-one stock, making access easy to miss. Alpha 10 adds:

- A Mine Foreman Evertorch assembly offer at the same tier as the Ember, after the first excavation stage. It costs one Ember, one Blaze Rod and one Stick, exactly like crafting.
- A player-accessible `/forager evertorch` guide describing acquisition, crafting, held light and charges. It also reports when held light is disabled by the server's automatic-world-edits setting.
- Clearer item lore describing main-hand placement and light in either hand.

The crafting-table recipe remains a vertical Ember, Blaze Rod and Stick. An Evertorch has 64 placement charges. Held light does not spend those charges. Admin test command: `/forager give <player> evertorch 1`.

## Robes and future dye support

Current purple-and-gold artwork is preserved. The item is leather and can hold a color value, but its equipment layers lack `dyeable` definitions and the artwork is precolored. Changing item data alone therefore does not recolor the visible robe. Lore now identifies the current fixed-color behavior.

The implementation path is to separate neutral cloth shading into a dyeable base layer, preserve gold/details in a fixed overlay, add `dyeable` metadata to each worn layer and a matching dye tint to the inventory item, then test vanilla dye mixing, washing, trims and metadata preservation. Keep the present purple as the default and retain existing saved dye values. See docs/ALPHA10_DYE_AND_CAMERA.md. Dye rendering is deferred, not claimed fixed in this patch.

## Validation

The Java 25 build and all required Gradle checks pass. There are 32 passing JUnit tests. The real headless Paper 26.3 lab passes 75 main checks and 6 restart checks, plus the plugin's 259 self-test checks. Live checks include passive-mob lightning, block lightning, miss/no-mana behavior, upright NPCs, held Evertorch light, torch placement and charges, wagon step ascent/descent, recovery from horse displacement, both cancelled-teleport paths, carrier visibility state, seat/cargo recovery, and restart persistence.

These are server and artifact checks. A real client has not rendered Alpha 10 here, so verify NPC/Sentinel textures, minecart visibility and pose in-game. Bedrock clothing remains experimental. Existing world/progression requirements are unchanged.
