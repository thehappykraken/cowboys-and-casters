package com.skyborn.forager.paper.community;

import com.skyborn.forager.paper.campaign.CampaignService;
import com.skyborn.forager.paper.item.ForagerItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class CommunityService {
    public record Stage(String id, String title, Map<String, Integer> requirements) { }
    private final Plugin plugin;
    private final ForagerItems items;
    private final CampaignService campaign;
    private final File file;
    private final List<Stage> stages = new ArrayList<>();
    private final Map<String, Integer> totals = new LinkedHashMap<>();
    private final Set<UUID> contributors = new LinkedHashSet<>();
    private int stageIndex;

    public CommunityService(Plugin plugin, ForagerItems items, CampaignService campaign) {
        this.plugin = plugin; this.items = items; this.campaign = campaign; this.file = new File(plugin.getDataFolder(), "community.yml");
        stages.add(new Stage("survey", "Survey the Ancient Breach", Map.of("minecraft:paper", 256, "minecraft:compass", 32, "forager:relic_shard", 128, "minecraft:copper_ingot", 512)));
        stages.add(new Stage("supports", "Raise the Excavation Supports", Map.of("minecraft:oak_log", 1024, "minecraft:iron_ingot", 512, "minecraft:iron_chain", 128, "minecraft:deepslate_tiles", 768)));
        stages.add(new Stage("stabilize", "Stabilize the Arcane Seam", Map.of("minecraft:amethyst_shard", 384, "forager:arcane_fabric", 64, "forager:light_shard", 128, "forager:defense_shard", 128)));
        stages.add(new Stage("depths", "Open the Sealed Depths", Map.of("forager:relic_shard", 512, "forager:flame_shard", 64, "forager:frost_shard", 64, "forager:wind_shard", 64, "forager:light_shard", 64, "forager:defense_shard", 64, "forager:blast_shard", 64, "forager:strike_shard", 64, "forager:darkness_shard", 64)));
        load();
    }

    public List<Stage> stages() { return List.copyOf(stages); }

    public Stage current() { return stageIndex >= stages.size() ? null : stages.get(stageIndex); }
    public Map<String, Integer> totals() { return Map.copyOf(totals); }
    public int contributors() { return contributors.size(); }

    public boolean contribute(Player player, String rawId, int requested) {
        if (!campaign.has("frontier_expeditions")) { player.sendMessage(Component.text("The Excavation Ledger has not opened for contributions yet.", NamedTextColor.GRAY)); return false; }
        Stage stage = current(); if (stage == null) { player.sendMessage(Component.text("The sealed depths are already open.", NamedTextColor.GOLD)); return false; }
        String normalized = rawId.toLowerCase(java.util.Locale.ROOT).trim();
        String id = normalized.contains(":") ? normalized : items.hasModel(normalized) ? "forager:" + normalized : "minecraft:" + normalized;
        if (id.equals("minecraft:chain")) id = "minecraft:iron_chain";
        int required = stage.requirements().getOrDefault(id, 0); if (required == 0) { player.sendMessage(Component.text("That material is not needed for this stage.", NamedTextColor.RED)); return false; }
        int remaining = required - totals.getOrDefault(id, 0);
        // A player can finish the distinct-contributor requirement even after
        // earlier players have supplied every listed material.
        boolean witness = remaining <= 0 && ready() && contributors.size() < 3 && !contributors.contains(player.getUniqueId());
        int amount = witness ? 1 : Math.min(Math.max(1, requested), remaining);
        if (amount <= 0) { player.sendMessage(Component.text("That requirement is complete.", NamedTextColor.GRAY)); return false; }
        int available = count(player, id); amount = Math.min(amount, available);
        if (amount <= 0) { player.sendMessage(Component.text("You do not have that material.", NamedTextColor.RED)); return false; }
        campaign.advance("excavation_begins");
        consume(player, id, amount); totals.merge(id, amount, Integer::sum); contributors.add(player.getUniqueId());
        player.sendMessage(Component.text("Contributed " + amount + " " + id + " (" + totals.get(id) + "/" + required + ").", NamedTextColor.GOLD));
        if (ready() && contributors.size() >= 3) complete(); else if (ready()) Bukkit.broadcast(Component.text("Materials are complete, but three distinct contributors are required (" + contributors.size() + "/3).", NamedTextColor.YELLOW));
        save(); return true;
    }

    private boolean ready() { Stage stage = current(); return stage != null && stage.requirements().entrySet().stream().allMatch(entry -> totals.getOrDefault(entry.getKey(), 0) >= entry.getValue()); }
    private void complete() {
        Stage completed = current(); Bukkit.broadcast(Component.text("Community objective complete: " + completed.title() + ".", NamedTextColor.GOLD));
        stageIndex++; totals.clear(); contributors.clear();
        if (stageIndex >= stages.size()) campaign.advance("sealed_depths");
    }

    private int count(Player player, String id) {
        if (id.startsWith("forager:")) return items.count(player.getInventory(), id.substring(8));
        Material material = Material.matchMaterial(id); if (material == null) return 0;
        return java.util.Arrays.stream(player.getInventory().getStorageContents()).filter(stack -> stack != null && items.id(stack).isEmpty() && stack.getType() == material).mapToInt(ItemStack::getAmount).sum();
    }

    private void consume(Player player, String id, int amount) {
        if (id.startsWith("forager:")) { items.consume(player.getInventory(), id.substring(8), amount); return; }
        Material material = Material.matchMaterial(id); int left = amount;
        for (ItemStack stack : player.getInventory().getStorageContents()) { if (left <= 0) break; if (stack == null || items.id(stack).isPresent() || stack.getType() != material) continue; int take = Math.min(left, stack.getAmount()); stack.setAmount(stack.getAmount() - take); left -= take; }
    }

    public String status() {
        Stage stage = current(); if (stage == null) return "All excavation stages complete.";
        StringBuilder result = new StringBuilder(stage.title()).append(" | contributors ").append(contributors.size()).append("/3");
        stage.requirements().forEach((id, required) -> result.append(" | ").append(id.substring(id.indexOf(':') + 1)).append(' ').append(totals.getOrDefault(id, 0)).append('/').append(required));
        return result.toString();
    }

    private void load() {
        if (!file.isFile()) return; var yaml = YamlConfiguration.loadConfiguration(file); stageIndex = yaml.getInt("stage", 0);
        var totalsSection = yaml.getConfigurationSection("totals"); if (totalsSection != null) for (String key : totalsSection.getKeys(false)) totals.put(key.replace('|', ':'), totalsSection.getInt(key));
        Integer oldChain = totals.remove("minecraft:chain");
        if (current() != null && current().id().equals("supports") && oldChain != null && oldChain > 0) totals.merge("minecraft:iron_chain", Math.min(128, oldChain), Math::max);
        for (String id : yaml.getStringList("contributors")) try { contributors.add(UUID.fromString(id)); } catch (IllegalArgumentException ignored) { }
    }
    public void save() {
        var yaml = new YamlConfiguration(); yaml.set("schema", 1); yaml.set("stage", stageIndex); totals.forEach((id, value) -> yaml.set("totals." + id.replace(':', '|'), value)); yaml.set("contributors", contributors.stream().map(UUID::toString).toList());
        try { yaml.save(file); } catch (IOException exception) { plugin.getLogger().severe("Could not save community data: " + exception.getMessage()); }
    }
}
