# FORAGER 0.16.0-alpha.6 integration

Target: Minecraft/Paper 26.3 build 253, Java 25.

## What changed

The owner-maintained source still produced 0.14.0-alpha.2, while the deployed station fix was 0.16.0-alpha.5-stationfix.1. This update brings the newer runtime and artwork into the source build and preserves the owner's Paper datapack bootstrap and lifecycle command registration. Five runtime classes were reconstructed from the delivered stationfix JAR where a corresponding full source release was unavailable: DeploymentDiagnostics, MenuService, FinaleService, WagonService and PlacedVisualService. Unchanged methods were retained from the newer source where practical. The station migration policy is included as source. Review these recovered changes alongside the runtime test evidence.

The plugin now builds one JAR containing `datapack/pack.mcmeta` and `datapack/data/`. Only `paper-plugin.yml` is included. Do not install the earlier Bukkit JAR alongside it, and remove standalone FORAGER datapacks from the world before starting the combined build. Preserve the existing world and plugin data with a backup first.

The 26.3 datapack migration includes:

- Modern metadata with min/max format [121, 0].
- Trim material `palette_id` entries.
- Processor output block states using `id` and `properties`.
- Structure spawn overrides using `count` providers.
- Ore definitions moved from `worldgen/configured_feature` to `worldgen/feature`, with flattened configuration and updated block states.
- A background for the visible advancement root.
- Corrected Deepvault connectors and bridges, and removal of references to unregistered custom block IDs in block tags.

The separate resource pack targets [97, 1]. The tested station and armor artwork is retained. Custom trim masks now declare palette metadata and use `textures/palettes/`; the obsolete armor trim atlas is removed. NPC and wagon models, display alignment, hidden minecart and wagon controls are retained.

Finale health is clamped to the actual server limit. Failed starts clean up spawned actors while retaining deposited Sigils. Station migration backs up carrier data and preserves unrelated blocks and occupied lecterns. Survival station pickup uses sneak + left-click.

## Repository responsibilities

| Repository | Install/change |
| --- | --- |
| cowboys-and-casters | Apply the source patch; `./gradlew build` produces the combined JAR and separate client ZIP. |
| forager-mc-server | Replace the existing FORAGER JAR in `plugins/` with `forager-paper-0.16.0-alpha.6.jar`. The existing Dockerfile already copies this folder. A small test guard now requires the runtime self-test and embedded datapack to pass. |
| forager-charts | No change needed for the plugin or embedded datapack. Its existing preview workflow deploys the server PR image. |

The Docker build, runners, preview dispatch, Kubernetes slot lock, Discord linking and production settings are unchanged. A failed preview lock or offline ARC runner still requires the owner to address that infrastructure problem.

For manual visual testing, place `forager-resource-pack-0.16.0-alpha.6.zip` in the client's `.minecraft/resourcepacks` directory and enable it. Automatic delivery requires hosting that exact ZIP and configuring its direct HTTPS URL and SHA-1. Uploading a ZIP to a repository folder does not itself serve it to clients.

## Validation

- Gradle build on Java 25 with the normal Maven dependency path: 17 JUnit tests pass. An additional build using API/dependency JARs from the owner's exact Paper 26.3 build 253 also passed.
- Static content validation: 132 item models, 42 spells, 529 JSON files, 20 structure templates.
- 124 Deepvault/catalog checks, including 1,090 reachable walking positions.
- Distribution validation checks embedded datapack bytes, descriptor/bootstrap, separate resource ZIP bytes and new palette references.
- Isolated Paper startup and restart: embedded pack enabled, all four structure registries and both trim patterns present, `/forager selftest` passes 247 checks on both starts.
- 77 in-process integration assertions plus 13 restart assertions: station migration, menus, placement, protected pickup, NPC transforms, hidden wagon actor/interaction, unique-player progression thresholds, boss start, six conduits, health cap and reset/deposit behavior.
- Natural generation found shrine (1 piece), watchpost (1), burial vault (3), Deepvault (11).

The lab used loopback-only networking and simulated players. It did not perform a graphical 26.3 client inspection, a full six-player campaign playthrough, Discord authentication, or the owner's complete Docker/Kubernetes plugin stack. The resource pack still needs a visual check in a real client. Blank resource-pack hosting was an expected warning; external authentication/version-check requests were unavailable in the lab. No preview deployment was initiated by this package.
