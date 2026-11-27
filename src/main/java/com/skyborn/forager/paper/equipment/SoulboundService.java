package com.skyborn.forager.paper.equipment;

import com.skyborn.forager.paper.Keys;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SoulboundService implements Listener {
    private final Keys keys;
    private final org.bukkit.plugin.Plugin plugin;
    private final com.skyborn.forager.paper.data.DeliveryService deliveries;
    public SoulboundService(org.bukkit.plugin.Plugin plugin,Keys keys,com.skyborn.forager.paper.data.DeliveryService deliveries) { this.plugin=plugin;this.keys=keys;this.deliveries=deliveries; }

    // MONITOR: keepInventory is final only after every other plugin has run; enqueueing earlier duplicates items when a later plugin keeps the inventory.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (event.getKeepInventory()) return;
        event.getDrops().removeIf(item -> {
            boolean registered = item.getEnchantments().keySet().stream().anyMatch(enchantment -> enchantment.getKey().getNamespace().equals("forager") && enchantment.getKey().getKey().equals("soul_bound"));
            if (!item.hasItemMeta() || (!item.getItemMeta().getPersistentDataContainer().has(keys.soulbound, PersistentDataType.BYTE) && !registered)) return false;
            deliveries.enqueue(UUID.randomUUID().toString(),event.getPlayer().getUniqueId(),item); return true;
        });

    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        plugin.getServer().getScheduler().runTask(plugin,() -> deliveries.claim(event.getPlayer()));
    }
    public void recoverAll() { for (Player player : Bukkit.getOnlinePlayers()) deliveries.claim(player); }
}
