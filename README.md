# Cowboys & Casters: FORAGER Paper

FORAGER is a Paper 26.3 plugin (Java 25) that adds an open-progression frontier campaign: exploration, excavation, magic, equipment, wagons, role NPCs and a Sentinel finale. It ships its datapack embedded in the plugin JAR and a separate Java resource pack for vanilla clients. The current version is in `gradle.properties`.

```sh
./gradlew clean build
```

Outputs:

- `build/libs/forager-paper-<version>.jar`: the installable plugin, with the datapack embedded. Do not install the `-sources` JAR.
- `build/distributions/`: the Java resource-pack ZIP and the experimental Bedrock clothing `.mcpack`.

## Documentation

- [Paper server install](docs/PAPER_SERVER_INSTALL.md)
- [Admin setup](docs/ADMIN_SETUP.md)
- [Player progression](docs/PLAYER_PROGRESSION.md)
- [Compatibility and known limits](docs/COMPATIBILITY.md)
- [Builds, artifacts and releases](docs/BUILD_AND_RELEASE.md)
- [Real-client acceptance checks](docs/CLIENT_ACCEPTANCE.md)
- [Playtest checklist](docs/PLAYTEST_CHECKLIST.md)
- [Art assets and generators](docs/ART_ASSETS.md)
- [Dye and camera notes](docs/DYE_AND_CAMERA.md)
- [Migration from the Fabric version](docs/MIGRATION_FROM_FABRIC.md)
- [Geyser clothing mappings](geyser/README.md)
- [Changelog](CHANGELOG.md)

Definitions: `src/main/resources/advancement-rewards.json` and `src/main/resources/traders.json`. Paper source, unpacked datapack, Java pack source, Bedrock clothing source and Geyser mappings are included.

## License

Released under the [MIT License](LICENSE). The files under `src/main/resources/resource-pack/assets/minecraft/` override vanilla Minecraft assets and are not covered by this license; Minecraft is a trademark of Mojang AB and this project is not affiliated with Mojang or Microsoft.
