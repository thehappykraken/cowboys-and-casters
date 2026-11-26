# Migration from the Fabric development build

This Paper edition reuses the approved artwork, structures, progression design, spells, equipment, wagon, NPCs, and finale, but it is a new server implementation.

- Remove all FORAGER Fabric JARs from the server. Do not attempt to load both editions.
- Back up the world before installing the plugin. The converted datapack is bundled inside the plugin JAR.
- Existing ordinary vanilla blocks, builds, inventories, and redstone remain in the world.
- Fabric custom registry items stored in old inventories are not automatically portable. Use the Paper admin give commands to replace test items.
- Fabric-specific player progression does not automatically migrate. This alpha starts Paper profiles in `plugins/ForagerLostAges/players`.
- Development worlds containing Fabric-only custom blocks should be treated as test worlds. Production installation should use the current Paper world plus the plugin, which supplies the converted datapack.

