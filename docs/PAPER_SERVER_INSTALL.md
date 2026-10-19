# Paper server installation

## Requirements

- Paper 26.2
- Java 25
- A full server backup
- A direct HTTPS host for the resource-pack ZIP
- A staging copy of the existing Paper server for the first test

No Fabric loader or client mod is needed.

## 1. Build the release

From this repository:

```powershell
.\gradlew.bat validateForagerContent
.\gradlew.bat clean build
```

Do not continue if either command reports `BUILD FAILED`.

## 2. Install the plugin and datapack

Stop the server cleanly. Copy:

```text
build/libs/forager-paper-0.16.0-alpha.1.jar
    -> SERVER/plugins/

build/distributions/forager-datapack-0.16.0-alpha.1.zip
    -> SERVER/WORLD/datapacks/
```

`WORLD` is the folder named by `level-name` in `server.properties`, usually `world`.

The supplied PowerShell installer can perform those two copies and back up an older FORAGER JAR:

```powershell
.\scripts\install-to-paper.ps1 -ServerRoot "D:\Minecraft\Server" -WorldName "world"
```

## 3. Configure the resource pack

Upload `forager-resource-pack-0.16.0-alpha.1.zip` to a direct HTTPS URL. A GitHub Release asset works. Do not use a GitHub HTML page URL. The plugin cannot send the artwork until this URL and the matching SHA-1 are configured.

Calculate its SHA-1:

```powershell
Get-FileHash .\build\distributions\forager-resource-pack-0.16.0-alpha.1.zip -Algorithm SHA1
```

Start the server once, then edit `plugins/ForagerLostAges/config.yml`:

```yaml
resource-pack:
  url: 'https://your-direct-download/forager-resource-pack-0.16.0-alpha.1.zip'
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
forager doctor
```

Confirm that `ForagerLostAges` is green, the FORAGER datapack is enabled, `/forager doctor` reports all four structures and two trim patterns as OK, and no pack metadata or tag errors appear in `logs/latest.log`.

As an operator in the Overworld, run:

```text
/locate structure forager:aurelian_sunroad_shrine
/locate structure forager:grand_arcanum_deepvault
/forager doctor worldgen
```

Both `/locate` calls should return coordinates. The optional admin diagnostic searches within 192 chunks, loads each structure's start chunk, and reports the assembled piece count. Travel to the coordinates in staging and verify the rooms, doors, chests, and passages in a client. A loaded registry entry alone does not prove that rooms generated. Set `generate-structures=true` in `server.properties`; the FORAGER datapack must be enabled when new chunks are generated.

The structures generate only in newly generated chunks. Existing chunks are not rewritten. A pre-existing world often requires exploring beyond its previously generated map border. Keep backups of the world and plugin data before installing the release.

## 5. Preserve Paper behavior

The plugin does not replace Paper's tick loop, redstone engine, chunk system, or vanilla recipes. Test the server's existing redstone machines and plugin integrations in staging because any plugin combination can expose event conflicts. The wagon, temporary Evertorch light blocks, custom carrier blocks, and structure generation are the primary areas to load-test.

## Update procedure

1. Stop the server.
2. Back up the world and `plugins/ForagerLostAges`.
3. Remove the old FORAGER JAR. Never keep two versions in `plugins`.
4. Replace the JAR and, when supplied, the datapack ZIP.
5. Replace the hosted resource pack and update its SHA-1.
6. Restart and review `latest.log`.
