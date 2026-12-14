package com.skyborn.forager.paper.compat;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.google.common.base.Function;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.persistence.PersistentDataType;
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

    public boolean canHandleEntity(Player player, Entity entity) { return canHandleAt(player, entity.getLocation()); }

    public boolean canHandleAt(Player player, Location location) { return hook == null || hook.hasContainerTrust(player, location); }

    /** Players follow PvP rules and finale actors never move; any other entity moves only where the player could attack it. */
    public boolean canDisplace(Player player, LivingEntity entity) {
        if (entity instanceof Player target) return allowsPvP(player, target);
        if (entity.getPersistentDataContainer().has(plugin.keys().finaleActor, PersistentDataType.STRING)) return false; // keep the Sentinel and conduits in their arena
        return canAttack(player, entity);
    }

    /** Asks every protection plugin whether the player could hit this entity, without hurting it: GriefPrevention applies its own attack rules with the player's claim trust. */
    public boolean canAttack(Player player, LivingEntity entity) {
        DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).withDirectEntity(player).build();
        Map<EntityDamageEvent.DamageModifier, Double> modifiers = new EnumMap<>(EntityDamageEvent.DamageModifier.class);
        modifiers.put(EntityDamageEvent.DamageModifier.BASE, 0.0);
        Map<EntityDamageEvent.DamageModifier, Function<? super Double, Double>> functions = new EnumMap<>(EntityDamageEvent.DamageModifier.class);
        functions.put(EntityDamageEvent.DamageModifier.BASE, damage -> 0.0);
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(player, entity, EntityDamageEvent.DamageCause.ENTITY_ATTACK, source, modifiers, functions, false);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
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
}
