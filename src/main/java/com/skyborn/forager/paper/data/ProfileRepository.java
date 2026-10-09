package com.skyborn.forager.paper.data;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ProfileRepository {
    private final Plugin plugin;
    private final File folder;
    private final Map<UUID, PlayerProfile> cache = new HashMap<>();

    public ProfileRepository(Plugin plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "playerdata");
        if (!folder.exists() && !folder.mkdirs()) plugin.getLogger().warning("Could not create playerdata folder.");
    }

    public PlayerProfile get(UUID id) { return cache.computeIfAbsent(id, this::load); }

    private PlayerProfile load(UUID id) {
        var profile = new PlayerProfile(id);
        var file = new File(folder, id + ".yml");
        if (!file.isFile()) return profile;
        var yaml = YamlConfiguration.loadConfiguration(file);
        profile.knowledge(yaml.getInt("knowledge"));
        profile.artisanPoints(yaml.getInt("artisan-points"));
        profile.maximumMana(yaml.getDouble("mana.maximum", 100));
        profile.mana(yaml.getDouble("mana.current", profile.maximumMana()));
        profile.magicAwakened(yaml.getBoolean("magic-awakened"));
        var mastery = yaml.getConfigurationSection("mastery");
        if (mastery != null) for (String key : mastery.getKeys(false)) profile.mastery().put(key, mastery.getInt(key));
        profile.skills().addAll(yaml.getStringList("skills"));
        profile.spells().addAll(yaml.getStringList("spells"));
        profile.discoveries().addAll(yaml.getStringList("discoveries"));
        profile.rewards().addAll(yaml.getStringList("claimed-rewards"));
        profile.sigilsPlaced().addAll(yaml.getStringList("sigils-placed"));
        return profile;
    }

    public void save(PlayerProfile profile) {
        var yaml = new YamlConfiguration();
        yaml.set("schema", PlayerProfile.SCHEMA);
        yaml.set("knowledge", profile.knowledge());
        yaml.set("artisan-points", profile.artisanPoints());
        yaml.set("mana.current", profile.mana());
        yaml.set("mana.maximum", profile.maximumMana());
        yaml.set("magic-awakened", profile.magicAwakened());
        yaml.set("mastery", profile.mastery());
        yaml.set("skills", new ArrayList<>(profile.skills()));
        yaml.set("spells", new ArrayList<>(profile.spells()));
        yaml.set("discoveries", new ArrayList<>(profile.discoveries()));
        yaml.set("claimed-rewards", new ArrayList<>(profile.rewards()));
        yaml.set("sigils-placed", new ArrayList<>(profile.sigilsPlaced()));
        try { yaml.save(new File(folder, profile.playerId() + ".yml")); }
        catch (IOException exception) { plugin.getLogger().severe("Could not save " + profile.playerId() + ": " + exception.getMessage()); }
    }

    public void unload(UUID id) { var value = cache.remove(id); if (value != null) save(value); }
    public void saveAll() { cache.values().forEach(this::save); }
}

