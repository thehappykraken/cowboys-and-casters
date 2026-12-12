package com.skyborn.forager.paper.world;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class PlacedObjectService {
    private final Plugin plugin;
    private final File file;
    private static final String LEGACY_EVERTORCH = "evertorch_flame";
    private final Map<String, String> objects = new LinkedHashMap<>();
    private final Map<String, Set<String>> chunkIndex = new HashMap<>();

    public PlacedObjectService(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "placed-objects.yml");
        load();
    }

    public void put(Location location, String type) { String key = key(location); objects.put(key, type); index(key); save(); }
    public Location anchor(Location location) {
        if (objects.containsKey(key(location))) return location.getBlock().getLocation();
        for (var entry : objects.entrySet()) if (entry.getValue().equals("forge_doors")) {
            String[] parts=entry.getKey().split(":");
            if (parts.length!=4 || !parts[0].equals(location.getWorld().getName())) continue;
            int x=Integer.parseInt(parts[1]),y=Integer.parseInt(parts[2]),z=Integer.parseInt(parts[3]);
            if (location.getBlockX()>=x-2 && location.getBlockX()<=x+1 && location.getBlockY()>=y && location.getBlockY()<y+6 && location.getBlockZ()==z)
                return new Location(location.getWorld(),x,y,z);
        }
        return location.getBlock().getLocation();
    }
    public String get(Location location) { return objects.get(key(anchor(location))); }
    public String remove(Location location) { String key = key(location); var value = objects.remove(key); if (value != null) { unindex(key); save(); } return value; }
    public Map<String, String> all() { return Map.copyOf(objects); }

    /** Objects whose block lies in the given chunk, keyed like {@link #all()}. */
    public Map<String, String> inChunk(Chunk chunk) {
        var keys = chunkIndex.get(chunk.getWorld().getName() + ":" + chunk.getX() + ":" + chunk.getZ());
        if (keys == null) return Map.of();
        Map<String, String> result = new LinkedHashMap<>();
        for (String key : keys) result.put(key, objects.get(key));
        return result;
    }

    public Material blockMaterial(String id) {
        return StationCarrierPolicy.carrier(switch (id) {
            case "arcane_workbench" -> Material.ENCHANTING_TABLE;
            case "equipment_forge" -> Material.SMITHING_TABLE;
            case "excavation_ledger" -> Material.LECTERN;
            case "ancient_evertorch" -> Material.PEARLESCENT_FROGLIGHT;
            case "sigil_beacon" -> Material.BEACON;
            case "breach_plinth" -> Material.CRYING_OBSIDIAN;
            default -> Material.BARRIER;
        }, id);
    }

    private String key(Location location) { return location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ(); }

    private void load() {
        if (!file.isFile()) return;
        var yaml = YamlConfiguration.loadConfiguration(file);
        var section = yaml.getConfigurationSection("objects");
        int legacy = 0;
        if (section != null) for (String key : section.getKeys(false)) {
            String value = section.getString(key, "");
            if (value.equals(LEGACY_EVERTORCH)) { legacy++; continue; }
            objects.put(key, value);
            if (!index(key)) plugin.getLogger().warning("Placed object key is not world:x:y:z and will not be restored per chunk: " + key);
        }
        if (legacy > 0) {
            save();
            plugin.getLogger().info("Removed " + legacy + " legacy Evertorch entries from placed-objects.yml; existing Evertorch torches now behave as ordinary torches.");
        }
    }

    public void save() {
        var yaml = new YamlConfiguration();
        objects.forEach((key, value) -> yaml.set("objects." + key, value));
        try { yaml.save(file); }
        catch (IOException exception) { plugin.getLogger().severe("Could not save placed objects: " + exception.getMessage()); }
    }

    /** Chunk-index key for a world:x:y:z object key, or null when the key is malformed. */
    private static String chunkOf(String key) {
        String[] parts = key.split(":", 4);
        if (parts.length != 4) return null;
        try { return parts[0] + ":" + (Integer.parseInt(parts[1]) >> 4) + ":" + (Integer.parseInt(parts[3]) >> 4); }
        catch (NumberFormatException exception) { return null; }
    }

    private boolean index(String key) {
        String chunk = chunkOf(key);
        if (chunk == null) return false;
        chunkIndex.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(key);
        return true;
    }

    private void unindex(String key) {
        String chunk = chunkOf(key);
        if (chunk == null) return;
        var keys = chunkIndex.get(chunk);
        if (keys != null && keys.remove(key) && keys.isEmpty()) chunkIndex.remove(chunk);
    }
}

