# Alpha 11 client acceptance

1. Install matching Alpha 11 JAR and full Java resource pack. Remove both Stable Keeper prototype overlays to avoid stale texture/model overrides.
2. Visit or admin-spawn all six roles with `/forager npc spawn <role>` (`orin`, `mine_foreman`, `blacksmith`, `arcanist`, `spellweaver`, `stable_keeper`). Inspect the front, back and sides. Check grounding, click alignment, name tags, texture visibility, no missing sprites, and pose while villagers change orientation. Open dialogue, services and merchant GUI.
3. Craft the cowboy hat with four leather (one centered above three across). Confirm recipe book listing, inventory icon, held item and ground item.
4. Right-click to equip, check placement on the head from third person and another player's view, check the front badge faces forward, test walking and turning, and swap to a different helmet. Confirm no armor points. Check slim and standard player models; hat fit, badge orientation and rendering require real-client validation.
5. Restart and check NPCs and worn hats remain. No manual migration should be necessary.
