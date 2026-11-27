package com.skyborn.forager.paper.world;

import com.skyborn.forager.paper.item.ForagerItems;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Light;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Places a tracked, temporary vanilla light block for held Evertorches. */
public final class DynamicLightService {
    private final Plugin plugin;
    private final ForagerItems items;
    private final File recoveryFile;
    private final Map<UUID, Location> active = new LinkedHashMap<>();
    private boolean recoveryDirty;
    private long lastRecoverySave;

    public DynamicLightService(Plugin plugin, ForagerItems items) {
        this.plugin = plugin;
        this.items = items;
        recoveryFile = new File(plugin.getDataFolder(), "dynamic-lights.yml");
        recoverAfterUncleanShutdown();
    }

    public void tick() {
        if (plugin.getConfig().getBoolean("compatibility.disable-automatic-world-edits",false)) { if (!active.isEmpty()) close(); return; }
        boolean changed = false;
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean holding = items.is(player.getInventory().getItemInMainHand(), "evertorch")
                    || items.is(player.getInventory().getItemInOffHand(), "evertorch");
            Location desired = holding ? choose(player) : null;
            Location previous = active.get(player.getUniqueId());
            if (sameBlock(previous, desired)) continue;
            active.remove(player.getUniqueId());
            remove(previous);
            if (desired != null && desired.getBlock().isEmpty()) {
                active.put(player.getUniqueId(),desired.getBlock().getLocation()); saveRecoveryList();
                if (!place(desired)) active.remove(player.getUniqueId());
            }
            changed = true;
        }
        if (active.keySet().removeIf(id -> Bukkit.getPlayer(id) == null)) changed = true;
        if (changed) recoveryDirty = true;
        if (recoveryDirty && System.currentTimeMillis() - lastRecoverySave >= 5000L) saveRecoveryList();
    }

    public void remove(Player player) {
        remove(active.remove(player.getUniqueId()));
        saveRecoveryList();
    }

    public void close() {
        var previous=new java.util.ArrayList<>(active.values()); active.clear();
        previous.forEach(this::remove);
        saveRecoveryList();
    }

    private Location choose(Player player) {
        Location feet = player.getLocation().getBlock().getLocation();
        if (feet.getBlock().isEmpty() || feet.getBlock().getType() == Material.LIGHT) return feet;
        Location head = feet.clone().add(0, 1, 0);
        return head.getBlock().isEmpty() || head.getBlock().getType() == Material.LIGHT ? head : null;
    }

    private boolean place(Location location) {
        Block block = location.getBlock();
        // Never claim an existing light block because removing it later would damage a map build.
        if (!block.isEmpty()) return false;
        block.setType(Material.LIGHT, false);
        Light data = (Light) block.getBlockData();
        data.setLevel(13);
        block.setBlockData(data, false);
        return true;
    }

    private void remove(Location location) {
        if (active.values().stream().anyMatch(other -> sameBlock(other,location))) return;
        if (location != null && location.getWorld() != null && location.getBlock().getType() == Material.LIGHT) {
            location.getBlock().setType(Material.AIR, false);
        }
    }

    private boolean sameBlock(Location a, Location b) {
        return a != null && b != null && a.getWorld() == b.getWorld()
                && a.getBlockX() == b.getBlockX() && a.getBlockY() == b.getBlockY() && a.getBlockZ() == b.getBlockZ();
    }

    private void recoverAfterUncleanShutdown() {
        if (!recoveryFile.isFile()) return;
        var yaml = YamlConfiguration.loadConfiguration(recoveryFile);
        for (String serialized : yaml.getStringList("blocks")) {
            String[] values = serialized.split(":", 4);
            if (values.length != 4 || Bukkit.getWorld(values[0]) == null) continue;
            remove(new Location(Bukkit.getWorld(values[0]), Integer.parseInt(values[1]), Integer.parseInt(values[2]), Integer.parseInt(values[3])));
        }
        saveRecoveryList();
    }

    private void saveRecoveryList() {
        var yaml = new YamlConfiguration();
        yaml.set("blocks", active.values().stream().map(location -> location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ()).toList());
        try { yaml.save(recoveryFile); recoveryDirty = false; lastRecoverySave = System.currentTimeMillis(); }
        catch (IOException exception) { plugin.getLogger().warning("Could not save dynamic light recovery list: " + exception.getMessage()); }
    }
}
