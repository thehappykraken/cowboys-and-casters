# FORAGER Paper 0.16.0-alpha.5

The Aurelian Burial Vault now generates a surface stair, entrance, descending corridor, and burial chamber. The entrance connector was inside the template footprint, where the corridor could not attach. It now sits on the template boundary, with open seams between the pieces. The corridor descends to the original chest-bearing chamber layouts. Five Aurelian templates also had non-Paper marker blocks; their palettes now use chiseled sandstone in those positions.

The alpha.4 Java behavior and resource assets carry forward, including upright NPCs, the upright four-wheel wagon with an enclosed carrier, and the wagon chunk reload repair. The JAR, resource pack, and datapack now share the alpha.5 release version. Existing worlds only see the new vault design in newly generated terrain.

| Area | Audit finding and disposition |
| --- | --- |
| Uploaded plugin | The uploaded alpha.2 JAR did not match its alpha.1 manifest. The release preserves the tested alpha.4 classes and updates deployment metadata. |
| Resource pack | The upload had the older alpha.1 visuals and a stale hash. The alpha.4 client assets are retained and versioned; the hash and example config match the packaged ZIP. |
| Datapack | Fixed Burial Vault assembly and access; removed Fabric-only block IDs in Aurelian templates. The Shrine, Watchpost, and Deepvault were retested. |
| Example settings | Replaced the stale 1600-health boss example with the tested 1024-health default and added the exact new pack hash. |
| Release files | Replaced obsolete installation, validation, and checksum material with one matching set. The ZIP contains the deployment tree without the uploaded Git metadata or obsolete binaries. |

See the final results in [validation](validation/README.md). The packaged deployment retains the prior release's notice in `LICENSE` and preserves the different notice from the uploaded repository in `docs/UPLOADED_REPOSITORY_LICENSE.txt`. No license determination was made.
