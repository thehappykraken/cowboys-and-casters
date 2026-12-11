# Cowboys & Casters: FORAGER Paper

Release candidate `0.16.0-alpha.11`, targeting Paper 26.3 and Java 25.

See [START_HERE.md](START_HERE.md) and [ALPHA11_PATCH_NOTES.md](ALPHA11_PATCH_NOTES.md) for the current behavior and migration guide. Older design documents describe their historical releases.

```sh
./gradlew clean build
```

Install the regular JAR in `build/libs`, not the sources JAR. Its datapack is embedded. Matching Java and experimental Bedrock clothing packs are in `build/distributions`.

Definitions: `src/main/resources/advancement-rewards.json` and `src/main/resources/traders.json`. Paper source, unpacked datapack, Java pack source, Bedrock clothing source and Geyser mappings are included.

## License

Released under the [MIT License](LICENSE). The files under `src/main/resources/resource-pack/assets/minecraft/` override vanilla Minecraft assets and are not covered by this license; Minecraft is a trademark of Mojang AB and this project is not affiliated with Mojang or Microsoft.
