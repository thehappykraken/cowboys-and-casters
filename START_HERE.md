# Start here: alpha.11

Read ALPHA11_PATCH_NOTES.md and ALPHA11_TEST_PLAN.md.

The source ZIP has build.gradle.kts, gradle.properties, src and tools at its root. Extract its contents directly into the root of thehappykraken/cowboys-and-casters. Keep the clone's .git folder. Do not add another enclosing cowboys-and-casters directory.

Build with Java 25: `./gradlew clean build` (PowerShell: `.\gradlew.bat clean build`). CI may use a commit hash for the artifact/plugin version; `/forager build` reports the semantic release as alpha.11.

Install the normal plugin JAR, not the sources JAR. The datapack is embedded. The matching Java resource pack ZIP must also be updated on clients or their pack host. The experimental Bedrock companion is separate.
