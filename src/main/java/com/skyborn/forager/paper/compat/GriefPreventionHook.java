package com.skyborn.forager.paper.compat;

import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.events.PreventPvPEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** The only class that touches GriefPrevention types; only loaded when GriefPrevention is enabled. */
final class GriefPreventionHook {
    private final GriefPrevention gp = GriefPrevention.instance;

    private Claim claimAt(Location location) {
        return gp.claimsEnabledForWorld(location.getWorld()) ? gp.dataStore.getClaimAt(location, false, null) : null;
    }

    boolean hasContainerTrust(Player player, Location location) {
        Claim claim = claimAt(location);
        return claim == null || claim.checkPermission(player, ClaimPermission.Container, null) == null;
    }

    boolean allowsHostileSummons(Player caster, Location location) {
        Claim claim = claimAt(location);
        if (claim == null) return true; // wilderness
        if (!gp.pvpRulesApply(location.getWorld())) return false; // world PvP off => claim PvP off
        if (!gp.claimIsPvPSafeZone(claim)) return true;
        PreventPvPEvent event = new PreventPvPEvent(claim, caster, caster); // addons such as GPFlags AllowPvP cancel this to permit PvP
        Bukkit.getPluginManager().callEvent(event);
        return event.isCancelled();
    }

    /** GriefPrevention's own PvP rules: fresh-spawn immunity, then PvP safe-zone claims at either player (addons such as GPFlags AllowPvP cancel PreventPvPEvent to permit PvP). */
    boolean allowsPvP(Player attacker, Player defender) {
        if (!gp.pvpRulesApply(defender.getWorld())) return true; // GriefPrevention leaves PvP in this world to vanilla
        if (gp.dataStore.getPlayerData(attacker.getUniqueId()).pvpImmune || gp.dataStore.getPlayerData(defender.getUniqueId()).pvpImmune) return false;
        for (Player standing : new Player[]{attacker, defender}) {
            Claim claim = claimAt(standing.getLocation());
            if (claim == null || !gp.claimIsPvPSafeZone(claim)) continue;
            PreventPvPEvent event = new PreventPvPEvent(claim, attacker, defender);
            Bukkit.getPluginManager().callEvent(event);
            if (!event.isCancelled()) return false;
        }
        return true;
    }
}
