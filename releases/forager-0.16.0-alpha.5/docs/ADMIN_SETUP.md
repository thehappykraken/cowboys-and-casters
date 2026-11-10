# Set up a fresh FORAGER world

On an existing FORAGER world, keep the markers, NPCs, plugin data, and installed stations. Use this guide when starting a new campaign.

1. At your Chapter I mine entrance, run `/forager campaign setmine`.
2. At suitable player-accessible locations, spawn the six actors: `/forager npc spawn mine_foreman`, `orin`, `blacksmith`, `arcanist`, `spellweaver`, and `stable_keeper`. Use the full command for each ID.
3. Obtain and place the five stations with `/forager give YOUR_PLAYER <item>`: `excavation_ledger`, `arcane_workbench`, `equipment_forge`, `breach_plinth`, and `forge_doors`. Keep player approach and interaction space clear. The Forge Doors' registered placement controls their scripted opening.
4. Set the finale arena from its center with `/forager finale setarena`. Give yourself six `sigil_beacon` items and place them in the arena. The defaults require six distinct players and six Sigils. The tested Deepvault reliquary has three chests, so plan for multiple vault expeditions.
5. Check `/forager status`, `/forager campaign objective`, `/forager finale status`, and `/forager doctor`. Test the opening progression as a regular player.

For a wagon, right-click the Freight Wagon for Drive, Rear Seat, and two cargo pages. Use the Horse Harness on a horse near the wagon before driving if `wagons.require-horse` is enabled. Both cargo pages share the same wagon inventory for players with access.
