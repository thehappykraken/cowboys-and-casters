# Reproduce the alpha.5 release

These scripts require Python 3. Supply the exact previously tested alpha.4 deployment folder as the base, including its unchanged alpha.1 datapack. Base SHA-256 hashes are pinned in the rebuild scripts.

```sh
python3 development/rebuild_release.py /path/to/extracted-alpha.4 /path/to/output
python3 development/validate_release.py /path/to/output
```

The rebuild preserves all compiled alpha.4 plugin classes and resource assets, updates version and pack metadata, and repairs the datapack's Burial Vault and Aurelian marker palettes. The output ZIPs use fixed entry timestamps. This is a build of the attached deployment artifacts; the attached folder did not contain a matching alpha.4 Java source tree. The older Java snapshot in its Git history is not the source of these classes.

`check_generated_world.py` validates the actual saved overworld region for the structures in `validation/structure-locations.json`. See the test notes for the seed and runtime. The server-side test probe source is under `validation/test-probe/` and is for a disposable lab only.
