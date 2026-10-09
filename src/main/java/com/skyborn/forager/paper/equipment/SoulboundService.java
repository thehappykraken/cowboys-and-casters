package com.skyborn.forager.paper.equipment;

import com.skyborn.forager.paper.Keys;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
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
    private final Map<UUID, List<ItemStack>> pending = new HashMap<>();
    public SoulboundService(Keys keys) { this.keys = keys; }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        List<ItemStack> retained = new ArrayList<>();
        event.getDrops().removeIf(item -> {
            boolean registered = item.getEnchantments().keySet().stream().anyMatch(enchantment -> enchantment.getKey().getNamespace().equals("forager") && enchantment.getKey().getKey().equals("soul_bound"));
            if (!item.hasItemMeta() || (!item.getItemMeta().getPersistentDataContainer().has(keys.soulbound, PersistentDataType.BYTE) && !registered)) return false;
            retained.add(item.clone()); return true;
        });
        if (!retained.isEmpty()) pending.put(event.getPlayer().getUniqueId(), retained);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        List<ItemStack> retained = pending.remove(event.getPlayer().getUniqueId());
        if (retained == null) return;
        for (ItemStack item : retained) event.getPlayer().getInventory().addItem(item).values().forEach(left -> event.getPlayer().getWorld().dropItemNaturally(event.getPlayer().getLocation(), left));
    }

    public void recoverAll() {
        for (var entry : new ArrayList<>(pending.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey()); if (player == null) continue;
            for (ItemStack item : entry.getValue()) player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            pending.remove(entry.getKey());
        }
    }
}
