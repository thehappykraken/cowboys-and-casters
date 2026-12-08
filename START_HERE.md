# Start here: alpha.9

Read [ALPHA9_PATCH_NOTES.md](ALPHA9_PATCH_NOTES.md) and [ALPHA9_TEST_PLAN.md](ALPHA9_TEST_PLAN.md).

This is the full Paper plugin source. Put this folder's contents at the root of thehappykraken/cowboys-and-casters. Do not upload the enclosing delivery folder or the artifacts directory as source. Use the separate phone package to apply only the alpha.8 to alpha.9 delta safely from Termux.

Build with Java 25: `./gradlew clean build`. The existing workflow may use a commit hash as the JAR filename and plugin version; `/forager build` also reports the semantic release, alpha.9.

The datapack is embedded in the regular plugin JAR. The Java resource pack is a separate ZIP. The experimental Bedrock clothing companion is a different file and is not the Java pack.
