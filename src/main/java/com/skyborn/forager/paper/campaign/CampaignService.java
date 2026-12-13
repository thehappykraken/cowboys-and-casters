package com.skyborn.forager.paper.campaign;

import com.skyborn.forager.paper.data.YamlFiles;
import com.skyborn.forager.paper.testing.SoloTestMode;
import java.util.Arrays;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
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
    private int requiredPlayers(int normal) { return SoloTestMode.requiredPlayers(plugin, normal); }
    public void reevaluate() { evaluate(); save(); }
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
        for (var player : mine.getWorld().getNearbyEntitiesByType(Player.class, mine, 18)) {
            if(player.isDead() || player.getGameMode()==GameMode.SPECTATOR)continue;
            record("mine_visit", player.getUniqueId());
            boolean carryingRelic = Arrays.stream(player.getInventory().getStorageContents()).anyMatch(stack -> {
                if (stack == null || !stack.hasItemMeta()) return false;
                String model = stack.getItemMeta().getItemModel() == null ? "" : stack.getItemMeta().getItemModel().toString();
                return model.equals("forager:relic_shard") || model.equals("forager:aurelian_tablet");
            });
            if (carryingRelic) record("mine_relic", player.getUniqueId());
        }
    }

    private void evaluate() {
        if (!plugin.getConfig().getBoolean("campaign.automatic-progression",true)) return;
        advance("mine_opened", count("mine_visit") >= 1);
        advance("magic_awakened", count("ruin") >= 1);
        // Legacy flags remain readable for migrated saves; no social-action chain.
        advance("ancient_breach", has("mine_opened"));
        advance("frontier_expeditions", has("mine_opened"));
    }

    public void advance(String milestone) { advance(milestone, true); save(); }
    private void advance(String milestone, boolean condition) {
        if (!condition || !milestones.add(milestone)) return;
        Bukkit.broadcast(Component.text("Chapter I: " + milestone.replace('_', ' ') + ".", NamedTextColor.GOLD));
    }

    public String objective() {
        if (has("complete")) return "Ancient Forge unlocked. Explore, claim rewards and prepare repeat encounters.";
        if (!has("mine_opened")) return "One explorer must discover the marked mine." + mineDirections();
        if (!has("sealed_depths")) return "Complete the four excavation projects. /forager story lists materials and discoveries.";
        return "Complete the discovery checklist, fill six Beacons, then activate the Breach Plinth with your party.";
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
        var yaml = new YamlConfiguration(); yaml.set("schema", 2); yaml.set("milestones", milestones.stream().toList()); yaml.set("mine", mine);
        accomplishments.forEach((key, value) -> yaml.set("accomplishments." + key, value.stream().map(UUID::toString).toList()));
        YamlFiles.save(yaml,file);
    }
}
