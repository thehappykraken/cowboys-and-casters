# Alpha 10 client acceptance

Use the Alpha 10 JAR and matching Java resource pack together. These checks require a real client; automated headless results do not substitute for them.

1. NPCs: inspect all six roles from multiple angles and while looking up/down. Confirm material textures rather than magenta/black, feet grounded and bodies upright. Open dialogue and trade screens.
2. Sentinel: start an isolated boss test, inspect all body pieces and the feet anchor while it moves. Stop the test afterwards.
3. Wagons: verify no vanilla minecart body appears for the driver, passengers or a second player joining later. Drive on flat ground, one-block steps and slopes. Try a wall or unsupported edge; horse and wagon should stop together. Re-harness a displaced linked horse, then unhitch and verify normal horse movement. Check passengers and cargo across a restart. F5 selects rear third person manually.
4. Spells: cast a direct spell at a cow and hostile mob, then aim at air and at a creature behind a wall. Misses should preserve mana and cooldown. Cast Call Lightning at a creature and a block. The latter is a visual strike, not terrain ignition or area damage. Protected NPCs and players should not be damaged.
5. Evertorch: run `/forager evertorch`; obtain an Ember from tier-one Mine Foreman stock, craft the vertical recipe or use his assembly offer. Test light from either hand at night, cleanup after moving/swapping/logging out and one-charge consumption per valid placement. Blocked placement must not consume a charge. Test the guide's disabled-light notice with the compatibility setting enabled.
6. Robes: verify the present purple/gold art and trims remain intact. Visible recoloring is intentionally deferred. Any stored dye values should remain on existing items.
