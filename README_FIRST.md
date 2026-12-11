# FORAGER alpha.9 test release

The cowboys-and-casters folder is the complete source for thehappykraken/cowboys-and-casters. Upload its contents to the repository root. The separate phone source package applies the 17 changed source files to an alpha.8 main baseline with conflict checks.

artifacts/forager-paper-0.16.0-alpha.9.jar is the plugin. It embeds the datapack. Keep only one ForagerLostAges JAR installed. Preserve server worlds and plugins/ForagerLostAges data and back them up before replacement. See ALPHA9_PATCH_NOTES.md for migration details.

artifacts/forager-resource-pack-0.16.0-alpha.9.zip is the full Java resource pack. Activate it above older FORAGER packs. It is approximately 23 MiB and labels itself alpha.9. The small .mcpack is the separate experimental Bedrock clothing companion. The standalone datapack ZIP is provided for inspection and manual deployment needs; do not install a duplicate alongside the managed embedded copy.

For hosted Java pack delivery, the exact SHA-1 is 98b40b40947197c9a05d47647ce976c58da74b20.

Verified: 32 JUnit tests, 54 Paper main checks, 6 Paper restart checks, 5 phone helper fixtures, and 39 distribution checks passed. Paper tests used the final bundled JAR, including real chunk unload/reload and shutdown with an unloaded villager wagon. Read VALIDATION.json for details and limits. Actual client rendering remains an acceptance check.

After deployment run /forager build. Expect semantic release 0.16.0-alpha.9; a GitHub-built JAR may still report a commit hash as its plugin artifact version.
