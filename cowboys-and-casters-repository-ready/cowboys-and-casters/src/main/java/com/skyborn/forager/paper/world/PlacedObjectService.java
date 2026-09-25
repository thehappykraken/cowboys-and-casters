package com.skyborn.forager.paper.world;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PlacedObjectService {
    private final Plugin plugin;
    private final File file;
    private final Map<String, String> objects = new LinkedHashMap<>();

    public PlacedObjectService(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "placed-objects.yml");
        load();
    }

    public void put(Location location, String type) { objects.put(key(location), type); save(); }
    public String get(Location location) { return objects.get(key(location)); }
    public String remove(Location location) { var value = objects.remove(key(location)); if (value != null) save(); return value; }
    public Map<String, String> all() { return Map.copyOf(objects); }

    public Material blockMaterial(String id) {
        return switch (id) {
            case "arcane_workbench" -> Material.ENCHANTING_TABLE;
            case "equipment_forge" -> Material.SMITHING_TABLE;
            case "excavation_ledger" -> Material.LECTERN;
            case "ancient_evertorch" -> Material.PEARLESCENT_FROGLIGHT;
            case "sigil_beacon" -> Material.BEACON;
            case "breach_plinth" -> Material.CRYING_OBSIDIAN;
            default -> Material.BARRIER;
        };
    }

    private String key(Location location) { return location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ(); }

    private void load() {
        if (!file.isFile()) return;
        var yaml = YamlConfiguration.loadConfiguration(file);
        var section = yaml.getConfigurationSection("objects");
        if (section != null) for (String key : section.getKeys(false)) objects.put(key, section.getString(key, ""));
    }

    public void save() {
        var yaml = new YamlConfiguration();
        objects.forEach((key, value) -> yaml.set("objects." + key, value));
        try { yaml.save(file); }
        catch (IOException exception) { plugin.getLogger().severe("Could not save placed objects: " + exception.getMessage()); }
    }
}

