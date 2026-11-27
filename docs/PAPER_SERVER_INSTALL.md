# Paper server installation

## Requirements

- Paper 26.3
- Java 25
- A full server backup
- A direct HTTPS host for the resource-pack ZIP
- A staging copy of the existing Paper server for the first test

No Fabric loader or client mod is needed.

## 1. Build the release

From this repository:

```powershell
.\gradlew.bat clean build
```

```bash
./gradlew clean build
```

Do not continue if the command reports `BUILD FAILED`.

## 2. Install the plugin

Stop the server cleanly. Copy:

```text
build/libs/forager-paper-<version>.jar
    -> SERVER/plugins/
```

`<version>` is `version` in `gradle.properties` for local builds, or the CI build id (see [BUILD_AND_RELEASE.md](BUILD_AND_RELEASE.md)).

The datapack is bundled inside the JAR. Paper registers it at startup as `ForagerLostAges/provided` and force-enables it on every start, so nothing goes in `SERVER/WORLD/datapacks/`.

**If FORAGER was installed before, delete the old standalone datapack** (`SERVER/WORLD/datapacks/forager-datapack-*.zip`). Leaving it in place loads the same `forager:*` registries twice. The install scripts move it to `SERVER/backups/` for you.

The supplied scripts copy the JAR and back up an older FORAGER JAR and standalone datapack:

```powershell
.\scripts\install-to-paper.ps1 -ServerRoot "D:\Minecraft\Server" -WorldName "world"
```

```bash
./scripts/install-to-paper.sh /path/to/server world
```

## 3. Configure the resource pack

Upload `forager-resource-pack-<version>.zip` to a direct HTTPS URL. A GitHub Release asset works. Do not use a GitHub HTML page URL.

Calculate its SHA-1:

```powershell
Get-FileHash .\build\distributions\forager-resource-pack-<version>.zip -Algorithm SHA1
```

Start the server once, then edit `plugins/ForagerLostAges/config.yml`:

```yaml
resource-pack:
  url: 'https://your-direct-download/forager-resource-pack-<version>.zip'
  sha1: '40-lowercase-hex-characters'
  required: true
```

Restart after editing. Players will receive the pack when they join.

## 4. Verify installation

Run from the server console or as an operator:

```text
plugins
datapack list enabled
forager status
forager help
```

Confirm that `ForagerLostAges` is green, `ForagerLostAges/provided` appears in the enabled datapack list, and no datapack registry error appears in `logs/latest.log`.

The structures generate only in newly generated chunks. Existing chunks are not rewritten.

## 5. Preserve Paper behavior

The plugin does not replace Paper's tick loop, redstone engine, chunk system, or vanilla recipes. Test the server's existing redstone machines and plugin integrations in staging because any plugin combination can expose event conflicts. The wagon, temporary Evertorch light blocks, custom carrier blocks, and structure generation are the primary areas to load-test.

## Update procedure

1. Stop the server.
2. Back up the world and `plugins/ForagerLostAges`.
3. Remove the old FORAGER JAR. Never keep two versions in `plugins`.
4. Delete any standalone `forager-datapack-*.zip` left in `WORLD/datapacks/` from an earlier install, then replace the JAR. The datapack updates with it.
5. Replace the hosted resource pack and update its SHA-1.
6. Restart and review `latest.log`.
