package com.skyborn.forager.paper.data;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Durable owner mailbox. Full inventories and offline owners keep their items queued. */
public final class DeliveryService {
    private record Delivery(UUID owner, ItemStack item) { }
    private final Map<String, Delivery> pending = new LinkedHashMap<>();
    private final Set<String> held = new HashSet<>();
    public void hold(String id) { held.add(id); }
    public void release(String id) { held.remove(id); }
    private final Set<String> completed = new LinkedHashSet<>();
    private final File file;
    private final NamespacedKey receipt;
    public DeliveryService(Plugin plugin) {
        file = new File(plugin.getDataFolder(), "deliveries.yml");
        receipt = new NamespacedKey(plugin, "delivery_receipt");
        var yaml = YamlConfiguration.loadConfiguration(file);
        completed.addAll(yaml.getStringList("completed"));
        var section = yaml.getConfigurationSection("pending");
        if (section != null) for (String id : section.getKeys(false)) {
            ItemStack item = section.getItemStack(id + ".item");
            if (item != null) pending.put(id, new Delivery(UUID.fromString(section.getString(id + ".owner")), item));
        }
    }
    public void enqueue(String id, UUID owner, ItemStack item) {
        if (pending.containsKey(id) || completed.contains(id)) return;
        pending.put(id, new Delivery(owner, item.clone())); save();
    }
    public boolean has(String id) { return pending.containsKey(id); }
    public void claim(Player player) {
        if (!player.isOnline() || player.isDead()) return;
        for (var entry : new LinkedHashMap<>(pending).entrySet()) {
            if (held.contains(entry.getKey())) continue;
            if (!entry.getValue().owner().equals(player.getUniqueId())) continue;
            String id = entry.getKey();
            boolean delivered = Arrays.stream(player.getInventory().getStorageContents())
                    .anyMatch(item -> item != null && item.hasItemMeta() && id.equals(item.getItemMeta().getPersistentDataContainer().get(receipt, PersistentDataType.STRING)));
            if (!delivered) {
                // Keep a whole delivery queued instead of scattering overflow on the ground.
                if (player.getInventory().firstEmpty() < 0) continue;
                ItemStack item = entry.getValue().item().clone(); var meta = item.getItemMeta();
                meta.getPersistentDataContainer().set(receipt, PersistentDataType.STRING, id); item.setItemMeta(meta);
                var leftovers = player.getInventory().addItem(item);
                if (!leftovers.isEmpty()) throw new IllegalStateException("Delivery exceeded item stack capacity: " + id);
                player.saveData();
            }
            pending.remove(id); completed.add(id); save();
            for (ItemStack item : player.getInventory().getStorageContents()) if (item != null && item.hasItemMeta()) {
                var meta = item.getItemMeta();
                if (id.equals(meta.getPersistentDataContainer().get(receipt, PersistentDataType.STRING))) {
                    meta.getPersistentDataContainer().remove(receipt); item.setItemMeta(meta);
                }
            }
            player.saveData();
        }
    }
    private void save() {
        var yaml = new YamlConfiguration();
        yaml.set("completed", new ArrayList<>(completed));
        pending.forEach((id, delivery) -> { yaml.set("pending." + id + ".owner", delivery.owner().toString()); yaml.set("pending." + id + ".item", delivery.item()); });
        try {
            File temp = new File(file.getParentFile(), file.getName() + ".tmp"); yaml.save(temp);
            try { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException exception) { throw new IllegalStateException("Could not persist item delivery", exception); }
    }
}
