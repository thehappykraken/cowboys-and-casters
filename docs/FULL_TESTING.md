# Full automated test environment

The normal build validates static content and compiles the plugin. The full test additionally boots a disposable Paper 26.2 server, installs the built plugin and datapack, creates a fresh world, runs more than 200 live registry checks, saves, and shuts down cleanly.

## Requirements

- Java 25
- Internet access to Gradle, Maven Central, the Paper Maven repository, and Paper's official downloads service
- About 3 GB of free memory during the temporary server run
- Python 3.10 or newer

## Run the entire suite locally

Windows PowerShell:

```powershell
py -3 tools/full_test.py
```

Linux or macOS:

```bash
python3 tools/full_test.py
```

The script performs these gates in order:

1. Confirms Java 25 or newer.
2. Runs the static FORAGER content validator.
3. Runs a clean Gradle build and the JUnit suite.
4. Checks the plugin JAR, resource-pack ZIP, and datapack ZIP.
5. Downloads the latest official stable Paper 26.2 build and verifies its SHA-256.
6. Builds an isolated server under `build/paper-smoke`.
7. Installs the plugin and datapack before first world creation.
8. Waits for both Paper and FORAGER to enable.
9. Runs `/forager selftest` from the server console.
10. Requires a passing result, saves the world, and requires a clean shutdown without a crash report.

Use a previously downloaded Paper JAR when working offline:

```powershell
py -3 tools/full_test.py --paper-jar C:\path\to\paper-26.2.jar
```

Use already-built FORAGER artifacts:

```powershell
py -3 tools/full_test.py --skip-build --paper-jar C:\path\to\paper-26.2.jar
```

The live self-test can also be run on a staging server by an operator or the console:

```text
/forager selftest
```

A passing terminal line resembles:

```text
FORAGER_SELFTEST_RESULT=PASS checks=222 failures=0 warnings=1
```

The blank resource-pack URL is the expected warning in the isolated server. On staging and production, the URL and SHA-1 must be configured and tested with a real client.

## What remains a human playtest

Server automation can prove compilation, loading, registry wiring, persistence files, recipes, datapack loading, and clean lifecycle behavior. It cannot judge visual quality or fully emulate six real players. The staging checklist remains required for:

- Resource-pack acceptance and every first-person and third-person model
- GUI clarity at multiple window sizes and UI scales
- Wagon driving, passenger loading, one-block slopes, and recovery after restart
- Spell aim, particles, sound, combat feel, and multiplayer latency
- Deepvault corridor generation across multiple seeds
- Six-player Sigil Beacon activation and Breach Sentinel encounter balance
- Finale rewards, Forge Door reveal, and rollback from a real backup

See `docs/PLAYTEST_CHECKLIST.md` for that final launch gate.
