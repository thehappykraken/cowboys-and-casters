package com.skyborn.forager.paper.world;

import com.skyborn.forager.paper.item.ForagerItems;
import java.util.ArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Light;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Places a tracked, temporary vanilla light block for held Evertorches. */
public final class DynamicLightService implements Listener {
    private final Plugin plugin;
    private final ForagerItems items;
    private final File recoveryFile;
    private final Map<UUID, Location> active = new LinkedHashMap<>();
    // Marks live in the same chunk data as the light block, so a crash can never leave a light without its mark.
    private final ChunkBlockMarker marks;

    public DynamicLightService(Plugin plugin, ForagerItems items) {
        this.plugin = plugin;
        this.items = items;
        marks = new ChunkBlockMarker(plugin, "dynamic_lights");
        recoveryFile = new File(plugin.getDataFolder(), "dynamic-lights.yml");
        recoverAfterUncleanShutdown();
        for (World world : Bukkit.getWorlds()) for (Chunk chunk : world.getLoadedChunks()) clearStale(chunk);
    }

    public void tick() {
        if (plugin.getConfig().getBoolean("compatibility.disable-automatic-world-edits",false)) { if (!active.isEmpty()) close(); return; }
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean holding = items.is(player.getInventory().getItemInMainHand(), "evertorch")
                    || items.is(player.getInventory().getItemInOffHand(), "evertorch");
            Location desired = holding ? choose(player) : null;
            Location previous = active.get(player.getUniqueId());
            if (sameBlock(previous, desired)) continue;
            active.remove(player.getUniqueId());
            remove(previous);
            if (desired != null && desired.getBlock().isEmpty()) {
                active.put(player.getUniqueId(),desired.getBlock().getLocation());
                if (!place(desired)) active.remove(player.getUniqueId());
            }
        }
        active.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    public void remove(Player player) {
        remove(active.remove(player.getUniqueId()));
    }

    public void close() {
        var previous=new ArrayList<>(active.values()); active.clear();
        previous.forEach(this::remove);
    }

    /** Removes lights left behind by a crash: marked blocks that no online player is currently holding up. */
    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) { clearStale(event.getChunk()); }

    private void clearStale(Chunk chunk) {
        for (Block block : marks.blocks(chunk)) {
            if (active.values().stream().anyMatch(other -> sameBlock(other, block.getLocation()))) continue;
            if (block.getType() == Material.LIGHT) block.setType(Material.AIR, false);
            marks.take(block);
        }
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
        marks.mark(block);
        return true;
    }

    private void remove(Location location) {
        if (location == null || location.getWorld() == null) return;
        if (active.values().stream().anyMatch(other -> sameBlock(other,location))) return;
        Block block = location.getBlock();
        if (block.getType() == Material.LIGHT) block.setType(Material.AIR, false);
        marks.take(block);
    }

    private boolean sameBlock(Location a, Location b) {
        return a != null && b != null && a.getWorld() == b.getWorld()
                && a.getBlockX() == b.getBlockX() && a.getBlockY() == b.getBlockY() && a.getBlockZ() == b.getBlockZ();
    }

    /** Older versions listed live lights in dynamic-lights.yml; clear those once, then drop the file. */
    private void recoverAfterUncleanShutdown() {
        if (!recoveryFile.isFile()) return;
        var yaml = YamlConfiguration.loadConfiguration(recoveryFile);
        for (String serialized : yaml.getStringList("blocks")) {
            String[] values = serialized.split(":", 4);
            if (values.length != 4 || Bukkit.getWorld(values[0]) == null) continue;
            try { remove(new Location(Bukkit.getWorld(values[0]), Integer.parseInt(values[1]), Integer.parseInt(values[2]), Integer.parseInt(values[3]))); }
            catch (NumberFormatException ignored) { }
        }
        if (!recoveryFile.delete()) plugin.getLogger().warning("Could not delete legacy dynamic-lights.yml");
    }
}
