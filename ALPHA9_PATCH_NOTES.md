# FORAGER 0.16.0-alpha.9

## Wagon persistence and recovery

Wagon seats are persistent entities so their villager passengers survive chunk saves. Passenger assignments remain recorded when entity handles are unloaded. Startup loads the nearby assembly chunks before replacing old parts and reattaching passengers. Missing seats and displays can be repaired when their chunk entities are loaded. Wagon YAML saves now use an atomic replacement where supported. Stationary parts no longer receive redundant teleport requests, and recovery checks avoid loading an absent chunk just to inspect its entities.

A hitched horse cannot be mounted directly. The owner can select Unhitch horse in the wagon controls while the driver seat is empty. Dismount an occupied horse before hitching it. Other players cannot unhitch another owner's wagon.

Existing wagon records and cargo are retained. Back up the server world and plugin data before replacing the JAR. This patch cannot reconstruct villagers already lost by alpha.8's nonpersistent seats.

## Scroll study and rewards

The study view lists each owned spell once, shows quantity and learned state, and paginates 18 unique spells per page. Study and equipped-focus page selections are separate. Learning consumes one scroll; known spells retain the scroll.

Affinity starter staff rewards now include the matching rank-one staff spell. New staffs already have the needed affinity rank, so study and equip the scroll to begin casting. Rewards already delivered are not replaced or granted again.

Three trader upgrades have been corrected: Blast offers Repulse, Strike offers Fire Strike, and Darkness offers Umbral Drain. All eight affinity upgrade offers now use wand spells with their named affinity. Mixed-affinity rank requirements still apply and appear on the scroll tooltip. Offer IDs and purchase receipts are preserved.

## Release identity

The Java pack, bundled datapack, and experimental Bedrock companion identify alpha.9. The Java pack includes forager-release.json. Distribution validation checks the JAR, source, resource pack, and datapack semantic labels, including builds whose artifact version is a Git commit hash.

The alpha.8 clothing art, matching leggings, NPC geometry, Sentinel model, dialogue, and native trading interface are retained. Clothing revision remains 8 because the textures and equipment definitions are unchanged.

Excavation thresholds, required contributors, independent discovery progress, production finale requirements, and Ancient Forge gating are unchanged.

## Installation

1. Stop the server and back up its world and plugins/ForagerLostAges data.
2. Replace the existing ForagerLostAges JAR with the alpha.9 JAR. Keep exactly one version of this plugin in plugins. Preserve other plugins.
3. Keep the embedded datapack installation managed by the plugin. Do not add a second external copy of the supplied datapack ZIP.
4. Start the server. Run /forager build and /forager doctor.
5. Activate forager-resource-pack-0.16.0-alpha.9.zip in the Java client above older FORAGER packs. Its pack.mcmeta must be at the ZIP root. The full Java ZIP is approximately 23 MiB; the small experimental Bedrock companion is not interchangeable.
6. If the owner hosts the pack, update both the pack URL and SHA-1 from this release's checksums, then reconnect clients.

## Verification limits

Automated verification uses the real headless Paper server and simulated players. It does not establish real-client rendering on desktop Java, MJLauncher, or Bedrock. Bedrock clothing remains experimental. A full live multiplayer progression and production reward acceptance pass is still required; this is an alpha test patch.
