package com.skyborn.forager.paper.campaign;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.Location;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class CampaignService {
    private final Plugin plugin;
    private final File file;
    private final Map<String, Set<UUID>> accomplishments = new LinkedHashMap<>();
    private final Set<String> milestones = new LinkedHashSet<>();
    private Location mine;

    public CampaignService(Plugin plugin) { this.plugin = plugin; this.file = new File(plugin.getDataFolder(), "campaign.yml"); load(); }

    public void record(String event, UUID player) {
        if (!accomplishments.computeIfAbsent(event, ignored -> new LinkedHashSet<>()).add(player)) return;
        evaluate(); save();
    }

    public boolean has(String milestone) { return milestones.contains(milestone); }
    public int count(String event) { return accomplishments.getOrDefault(event, Set.of()).size(); }
    public Set<String> milestones() { return Set.copyOf(milestones); }
    public void setMine(Location location) { mine = location.getBlock().getLocation(); save(); }
    public Location mine() { return mine; }

    public void tick() {
        if (mine == null || mine.getWorld() == null) return;
        for (var player : mine.getWorld().getNearbyEntitiesByType(org.bukkit.entity.Player.class, mine, 18)) {
            record("mine_visit", player.getUniqueId());
            boolean carryingRelic = java.util.Arrays.stream(player.getInventory().getStorageContents()).anyMatch(stack -> {
                if (stack == null || !stack.hasItemMeta()) return false;
                String model = stack.getItemMeta().getItemModel() == null ? "" : stack.getItemMeta().getItemModel().toString();
                return model.equals("forager:relic_shard") || model.equals("forager:aurelian_tablet");
            });
            if (carryingRelic) record("mine_relic", player.getUniqueId());
        }
    }

    private void evaluate() {
        if (!plugin.getConfig().getBoolean("campaign.automatic-progression",true)) return;
        advance("mine_opened", count("mine_visit") >= 3);
        advance("ancient_breach", has("mine_opened") && count("mine_relic") >= 3);
        advance("orin_arrives", has("ancient_breach") && count("meet_orin") >= 2);
        advance("forge_restored", has("orin_arrives") && count("upgrade") >= 2);
        advance("magic_awakened", has("forge_restored") && count("cast") >= 2);
        advance("frontier_expeditions", has("magic_awakened") && count("ruin") >= 3);
    }

    public void advance(String milestone) { advance(milestone, true); save(); }
    private void advance(String milestone, boolean condition) {
        if (!condition || !milestones.add(milestone)) return;
        Bukkit.broadcast(Component.text("Chapter I: " + milestone.replace('_', ' ') + ".", NamedTextColor.GOLD));
    }

    public String objective() {
        if (this.has("complete")) {
            return "Chapter I complete: the ancient forge is open.";
        }
        if (this.has("finale")) {
            return "Destroy the conduits and defeat the Breach Sentinel.";
        }
        if (!this.has("mine_opened")) {
            return "Visit the marked mine: " + this.count("mine_visit") + "/3 explorers." + this.mineDirections();
        }
        if (!this.has("ancient_breach")) {
            return "Get relic shards from the Mine Foreman and bring them to the mine: " + this.count("mine_relic") + "/3 explorers." + this.mineDirections();
        }
        if (!this.has("orin_arrives")) {
            return "Two explorers must each buy an item from Orin: " + this.count("meet_orin") + "/2.";
        }
        if (!this.has("forge_restored")) {
            return "Two explorers must each upgrade FORAGER gear at the Forge: " + this.count("upgrade") + "/2.";
        }
        if (!this.has("magic_awakened")) {
            return "Learn and cast a spell after visiting the Arcanist: " + this.count("cast") + "/2 explorers.";
        }
        if (!this.has("frontier_expeditions")) {
            return "Find Aurelian ruins: " + this.count("ruin") + "/3 players.";
        }
        if (!this.has("sealed_depths")) {
            return "Complete the four shared excavation projects at the Ledger.";
        }
        return "Recover six Deepvault Sigils and fill the six Sigil Beacons.";
    }

    public String mineDirections() {
        if (this.mine == null || !this.mine.isWorldLoaded()) {
            return " Ask an admin to mark the mine.";
        }
        return " Mine: " + this.mine.getWorld().getName() + " (" + this.mine.getBlockX() + ", " + this.mine.getBlockY() + ", " + this.mine.getBlockZ() + ").";
    }

    private void load() {
        if (!file.isFile()) return; var yaml = YamlConfiguration.loadConfiguration(file); milestones.addAll(yaml.getStringList("milestones")); mine = yaml.getLocation("mine");
        var section = yaml.getConfigurationSection("accomplishments"); if (section != null) for (String key : section.getKeys(false)) {
            var set = accomplishments.computeIfAbsent(key, ignored -> new LinkedHashSet<>());
            for (String id : section.getStringList(key)) try { set.add(UUID.fromString(id)); } catch (IllegalArgumentException ignored) { }
        }
    }

    public void save() {
        var yaml = new YamlConfiguration(); yaml.set("schema", 1); yaml.set("milestones", milestones.stream().toList()); yaml.set("mine", mine);
        accomplishments.forEach((key, value) -> yaml.set("accomplishments." + key, value.stream().map(UUID::toString).toList()));
        try { yaml.save(file); } catch (IOException exception) { plugin.getLogger().severe("Could not save campaign: " + exception.getMessage()); }
    }
}
