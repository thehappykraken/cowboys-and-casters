package com.skyborn.forager.paper.compat;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scoreboard.Team;

/** Single entry point for land-protection checks. GriefPrevention types never leak out of {@link GriefPreventionHook}. */
public final class ProtectionService {
    private final ForagerPaperPlugin plugin;
    private GriefPreventionHook hook;

    public ProtectionService(ForagerPaperPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        hook = plugin.getConfig().getBoolean("compatibility.griefprevention", true)
            && Bukkit.getPluginManager().isPluginEnabled("GriefPrevention") ? new GriefPreventionHook() : null;
    }

    /** Asks every protection plugin whether the player could place this item at target, without changing the block. */
    public boolean canPlace(Player player, Block target, Block against, ItemStack item) {
        BlockPlaceEvent event = new BlockPlaceEvent(target, target.getState(), against, item.clone(), player, true, EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled() && event.canBuild();
    }

    public boolean canHandleEntity(Player player, Entity entity) { return hook == null || hook.hasContainerTrust(player, entity.getLocation()); }

    /** Wild, despawnable mobs are always affected; named, persistent or kept mobs need trust; players follow PvP rules. */
    public boolean canDisplace(Player player, LivingEntity entity) {
        if (entity instanceof Player target) return allowsPvP(player, target);
        return entity.getRemoveWhenFarAway() || canHandleEntity(player, entity);
    }

    /** Whether attacker may harm defender: world PvP, then GriefPrevention spawn immunity and claim PvP rules when active. */
    public boolean allowsPvP(Player attacker, Player defender) {
        return !attacker.equals(defender) && Boolean.TRUE.equals(defender.getWorld().getGameRuleValue(GameRules.PVP)) && (hook == null || hook.allowsPvP(attacker, defender));
    }

    /** Healing and support recipients: yourself, a scoreboard teammate, or anyone you could not fight under the PvP rules. */
    public boolean allies(Player player, Player other) {
        if (player.equals(other)) return true;
        Team team = player.getScoreboard().getEntryTeam(player.getName());
        return team != null && team.hasEntry(other.getName()) || !allowsPvP(player, other);
    }

    public boolean allowsHostileSummons(Player caster, Location location) { return hook == null || hook.allowsHostileSummons(caster, location); }
}
