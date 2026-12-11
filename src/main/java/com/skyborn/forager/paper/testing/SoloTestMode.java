package com.skyborn.forager.paper.testing;

import org.bukkit.plugin.Plugin;

/** Explicit opt-in for testing real campaign actions with one account. */
public final class SoloTestMode {
    private SoloTestMode() { }
    public static boolean enabled(Plugin plugin) {
        return plugin.getConfig().getBoolean("testing.solo-progression", false);
    }
    public static int requiredPlayers(boolean solo, int normal) { return solo ? 1 : normal; }
    public static int requiredPlayers(Plugin plugin, int normal) {
        return requiredPlayers(enabled(plugin), normal);
    }
    public static boolean canDeposit(boolean solo, boolean playerAlreadyDeposited, boolean beaconAlreadyFilled) {
        return !beaconAlreadyFilled && (solo || !playerAlreadyDeposited);
    }
}
