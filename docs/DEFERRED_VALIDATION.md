# Deferred server and client validation

These checks were intentionally not run for this release. Use a staging copy when ready.

1. Boot the exact plugin, datapack and resource pack on Paper 26.2 with Java 25. Check registry and load errors; run `/forager doctor` and `/forager selftest`.
2. Confirm the hosted pack's exact SHA-1 and client `SUCCESSFULLY_LOADED`. Inspect themed menus at several GUI scales, held gear, armor, stations, filled Beacons, wagon and boss displays. Set `ui.themed-menus: false` if needed while diagnosing font alignment.
3. Generate two Deepvaults in new terrain. Walk every mandatory bridge and stair; collect three Sigils in each reliquary. Test naturally generated Evertorches and player-built froglights separately.
4. Play the opening route with non-operator accounts. Verify discovery-gated trade offers, exact recipes using natural loot, all 36 skills, Initiate gates, inscriptions and mastery sources.
5. Open the same wagon page with multiple users, transfer cargo and switch pages repeatedly. Restart and cross chunk boundaries. Verify held-input steering, slopes, living-horse checks and all occupied seats.
6. Try menu shift, double, number-key and drag inputs, and a renamed vanilla chest with a menu title. Verify no menu-item extraction or forged action.
7. Test placement and combat in protected regions, piston/explosion behavior, spell ray obstruction, allied summons and temporary barriers. Inspect held-light cleanup after unclean shutdown.
8. Test Soul Bound death plus logout, full inventories, hammer removal/timeout, restart during return, and offline finale rewards. Test hard process crashes at each inventory/YAML delivery boundary.
9. Fill six in-arena Beacons with six Survival/Adventure players. Reject duplicate, seventh, distant and wrong-world deposits; gather the sixth living player later and verify automatic start. Defeat conduits and Sentinel, restart, claim rewards once and inspect opened doors.
10. Start and finish each weekly contribution event. Restart mid-round, test score caps and tied winners, and verify manual finish cannot reopen a completed automatic week.

Configuration defaults and scope limits are documented in the release notes. Passing these checks is the next step toward production readiness.
