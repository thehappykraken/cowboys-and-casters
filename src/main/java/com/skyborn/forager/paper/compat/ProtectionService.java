package com.skyborn.forager.paper.compat;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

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

    public boolean griefPreventionActive() { return hook != null; }

    /** Asks every protection plugin whether the player could place this item at target, without changing the block. */
    public boolean canPlace(Player player, Block target, Block against, ItemStack item) {
        BlockPlaceEvent event = new BlockPlaceEvent(target, target.getState(), against, item.clone(), player, true, EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled() && event.canBuild();
    }

    public boolean canOpenContainer(Player player, Location location) { return hook == null || hook.hasContainerTrust(player, location); }

    public boolean canHandleEntity(Player player, Entity entity) { return hook == null || hook.hasContainerTrust(player, entity.getLocation()); }

    /** Wild, despawnable mobs are always affected; named, persistent or kept mobs need trust. */
    public boolean canDisplace(Player player, LivingEntity entity) { return entity.getRemoveWhenFarAway() || canHandleEntity(player, entity); }

    public boolean allowsHostileSummons(Player caster, Location location) { return hook == null || hook.allowsHostileSummons(caster, location); }
}
