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
    private int requiredContributors() {
        return plugin.getConfig().getInt("excavation.minimum-contributors",3);
    }
    private int minimumPercent() {
        return plugin.getConfig().getInt("excavation.minimum-credit-percent",10);
    }
    private final Map<UUID,Map<String,Integer>> credited = new LinkedHashMap<>();
    private boolean migrationBlocked;
    private final Map<String,Map<String,Map<String,Integer>>> history=new LinkedHashMap<>();
    private final Set<String> applied = new LinkedHashSet<>();
    public int completedStages() {
        return stageIndex;
    }
    public boolean migrationBlocked() {
        return migrationBlocked;
    }
    public double creditPercent(UUID player) {
        return current()==null?0:100.0*ContributionPolicy.credit(current().requirements(),credited.getOrDefault(player,Map.of()))/(ContributionPolicy.scale(current().requirements())*current().requirements().size());
    }
    public int preview(UUID player,String id,int amount) {
        return current()==null || migrationBlocked ? 0 : ContributionPolicy.accepted(current().requirements(),totals,credited.getOrDefault(player,Map.of()),contributors.size(),requiredContributors(),minimumPercent(),id,amount);
    }
    /** Deliberate admin repair returns recorded totals, never fabricates old per-player shares. */
    public void returnLegacy(org.bukkit.entity.Player recipient) {
        if (!migrationBlocked) throw new IllegalArgumentException("No unattributed legacy deposits to repair");
        var main=(com.skyborn.forager.paper.ForagerPaperPlugin)plugin;
        for (var e:totals.entrySet()) for(int offset=0;offset<e.getValue();offset+=64) {
            int n=Math.min(64,e.getValue()-offset);
            main.deliveries().enqueue("legacy-excavation-"+stageIndex+"-"+e.getKey().replace(':','_')+"-"+offset,recipient.getUniqueId(),e.getKey().startsWith("forager:")?items.create(e.getKey(),n):new ItemStack(Material.matchMaterial(e.getKey()),n));
        }
        totals.clear();
        contributors.clear();
        credited.clear();
        migrationBlocked=false;
        save();
        main.deliveries().claim(recipient);
    }
    public void reevaluate() {
        if (!migrationBlocked && ready() && contributors.size() >= requiredContributors()) complete();
        save();
    }
    public record Stage(String id, String title, Map<String, Integer> requirements) {
    }
    private final Plugin plugin;
    private final ForagerItems items;
    private final CampaignService campaign;
    private final File file;
    private final List<Stage> stages = new ArrayList<>();
    private final Map<String, Integer> totals = new LinkedHashMap<>();
    private final Set<UUID> contributors = new LinkedHashSet<>();
    private int stageIndex;
    public CommunityService(Plugin plugin, ForagerItems items, CampaignService campaign) {
        this.plugin = plugin;
        this.items = items;
        this.campaign = campaign;
        this.file = new File(plugin.getDataFolder(), "community.yml");
        stages.add(new Stage("survey", "Survey the Ancient Breach", Map.of("minecraft:paper", 256, "minecraft:compass", 32, "forager:relic_shard", 128, "minecraft:copper_ingot", 512)));
        stages.add(new Stage("supports", "Raise the Excavation Supports", Map.of("minecraft:oak_log", 1024, "minecraft:iron_ingot", 512, "minecraft:iron_chain", 128, "minecraft:deepslate_tiles", 768)));
        stages.add(new Stage("stabilize", "Stabilize the Arcane Seam", Map.of("minecraft:amethyst_shard", 384, "forager:arcane_fabric", 64, "forager:light_shard", 128, "forager:defense_shard", 128)));
        stages.add(new Stage("depths", "Open the Sealed Depths", Map.of("forager:relic_shard", 512, "forager:flame_shard", 64, "forager:frost_shard", 64, "forager:wind_shard", 64, "forager:light_shard", 64, "forager:defense_shard", 64, "forager:blast_shard", 64, "forager:strike_shard", 64, "forager:darkness_shard", 64)));
        if (requiredContributors()<1 || minimumPercent()<1 || requiredContributors()*minimumPercent()>100) throw new IllegalArgumentException("Invalid excavation participant/credit configuration");
        load();
        ((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).transactions().register("excavation",(tx,payload)-> {
            if(applied.contains(tx))return;
            String[] parts=payload.split(";",4);
            UUID owner=UUID.fromString(parts[0]);
            String stageId=parts[1], material=parts[2];
            int n=Integer.parseInt(parts[3]);
            if(current()==null||!current().id().equals(stageId))throw new IllegalStateException("Project changed during pending contribution");
            totals.merge(material,n,Integer::sum);
            var personal=credited.computeIfAbsent(owner,u->new LinkedHashMap<>());
            personal.merge(material,n,Integer::sum);
            if(ContributionPolicy.credit(current().requirements(),personal)>=ContributionPolicy.threshold(current().requirements(),minimumPercent()))contributors.add(owner);
            if(ready() && contributors.size()>=requiredContributors())complete();
            applied.add(tx);
            save();
        }
        );
    }
    public List<Stage> stages() {
        return List.copyOf(stages);
    }
    public Stage current() {
        return stageIndex >= stages.size() ? null : stages.get(stageIndex);
    }
    public Map<String, Integer> totals() {
        return Map.copyOf(totals);
    }
    public int contributors() {
        return contributors.size();
    }
    public boolean contribute(Player player, String rawId, int requested) {
        if (!campaign.has("mine_opened")) {
            player.sendMessage(Component.text("The Excavation Ledger has not opened for contributions yet.", NamedTextColor.GRAY));
            return false;
        }
        Stage stage = current();
        if (stage == null) {
            player.sendMessage(Component.text("The sealed depths are already open.", NamedTextColor.GOLD));
            return false;
        }
        String normalized = rawId.toLowerCase(java.util.Locale.ROOT).trim();
        String id = normalized.contains(":") ? normalized : items.hasModel(normalized) ? "forager:" + normalized : "minecraft:" + normalized;
        if (id.equals("minecraft:chain")) id = "minecraft:iron_chain";
        int required = stage.requirements().getOrDefault(id, 0);
        if (required == 0) {
            player.sendMessage(Component.text("That material is not needed for this stage.", NamedTextColor.RED));
            return false;
        }
        if(migrationBlocked) {
            player.sendMessage("Legacy project totals lack individual donation records. An admin must run /forager excavation returnlegacy <recipient> before this project resumes.");
            return false;
        }
        int amount=preview(player.getUniqueId(),id,requested);
        if(amount<=0) {
            player.sendMessage("This material is complete or its remaining credit is reserved for other contributors. Your items were kept.");
            return false;
        }
        int available = count(player, id);
        amount = Math.min(amount, available);
        if (amount <= 0) {
            player.sendMessage(Component.text("You do not have that material.", NamedTextColor.RED));
            return false;
        }
        campaign.advance("excavation_begins");
        boolean paid=((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).transactions().execute(player,Map.of(id,amount),List.of(),"excavation",player.getUniqueId()+";"+stage.id()+";"+id+";"+amount);
        if(paid)player.sendMessage("Accepted "+amount+" "+id+". "+status());
        return paid;
    }
    private boolean ready() {
        Stage stage = current();
        return stage != null && stage.requirements().entrySet().stream().allMatch(entry -> totals.getOrDefault(entry.getKey(), 0) >= entry.getValue());
    }
    private void complete() {
        Stage completed = current();
        Bukkit.broadcast(Component.text("Community objective complete: " + completed.title() + ".", NamedTextColor.GOLD));
        for(UUID owner:contributors) ((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).openProgression().project(owner, completed.id());
        campaign.advance("project_"+completed.id());
        Map<String,Map<String,Integer>> archived=new LinkedHashMap<>();
        credited.forEach((owner,amounts)->archived.put(owner.toString(),new LinkedHashMap<>(amounts)));
        history.put(completed.id(),archived);
        stageIndex++;
        totals.clear();
        contributors.clear();
        credited.clear();
        if (stageIndex >= stages.size()) campaign.advance("sealed_depths");
    }
    private int count(Player player, String id) {
        if (id.startsWith("forager:")) return items.count(player.getInventory(), id.substring(8));
        Material material = Material.matchMaterial(id);
        if (material == null) return 0;
        return java.util.Arrays.stream(player.getInventory().getStorageContents()).filter(stack -> stack != null && items.id(stack).isEmpty() && stack.getType() == material).mapToInt(ItemStack::getAmount).sum();
    }
    private void consume(Player player, String id, int amount) {
        if (id.startsWith("forager:")) {
            items.consume(player.getInventory(), id.substring(8), amount);
            return;
        }
        Material material = Material.matchMaterial(id);
        int left = amount;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (left <= 0) break;
            if (stack == null || items.id(stack).isPresent() || stack.getType() != material) continue;
            int take = Math.min(left, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            left -= take;
        }
    }
    public String status() {
        Stage stage = current();
        if (stage == null) return "All excavation stages complete.";
        StringBuilder result = new StringBuilder(migrationBlocked?"MIGRATION PAUSED: "+stage.title():stage.title()).append(" | contributors ").append(contributors.size()).append("/").append(requiredContributors());
        stage.requirements().forEach((id, required) -> result.append(" | ").append(id.substring(id.indexOf(':') + 1)).append(' ').append(totals.getOrDefault(id, 0)).append('/').append(required));
        return result.toString();
    }
    private void load() {
        if (!file.isFile()) return;
        var yaml = YamlConfiguration.loadConfiguration(file);
        applied.addAll(yaml.getStringList("applied"));
        stageIndex = yaml.getInt("stage", 0);
        var totalsSection = yaml.getConfigurationSection("totals");
        if (totalsSection != null) for (String key : totalsSection.getKeys(false)) totals.put(key.replace('|', ':'), totalsSection.getInt(key));
        Integer oldChain = totals.remove("minecraft:chain");
        if (current() != null && current().id().equals("supports") && oldChain != null && oldChain > 0) totals.merge("minecraft:iron_chain", Math.min(128, oldChain), Math::max);
        var records=yaml.getConfigurationSection("credit");
        if(records!=null) for(String owner:records.getKeys(false)) {
            Map<String,Integer> amounts=new LinkedHashMap<>();
            var section=records.getConfigurationSection(owner);
            for(String material:section.getKeys(false)) amounts.put(material.replace('|',':'),section.getInt(material));
            credited.put(UUID.fromString(owner),amounts);
        }
        migrationBlocked=yaml.getBoolean("migration-blocked") || yaml.getInt("schema",1)<2 && !totals.isEmpty();
        if(current()!=null) credited.forEach((owner,amounts)-> {
            if(ContributionPolicy.credit(current().requirements(),amounts)>=ContributionPolicy.threshold(current().requirements(),minimumPercent())) contributors.add(owner);
        }
        );
        var archived=yaml.getConfigurationSection("history");
        if(archived!=null)for(String project:archived.getKeys(false)) {
            var participants=archived.getConfigurationSection(project);
            Map<String,Map<String,Integer>> rows=new LinkedHashMap<>();
            for(String owner:participants.getKeys(false)) {
                var values=participants.getConfigurationSection(owner);
                Map<String,Integer> amounts=new LinkedHashMap<>();
                for(String material:values.getKeys(false))amounts.put(material.replace('|',':'),values.getInt(material));
                rows.put(owner,amounts);
            }
            history.put(project,rows);
        }
        if(migrationBlocked) plugin.getLogger().warning("EXCAVATION MIGRATION REQUIRED: preserved unattributed totals; contributions paused. Use /forager excavation returnlegacy <recipient> to refund these materials and restart only the current project.");
    }
    public void save() {
        var yaml = new YamlConfiguration();
        yaml.set("schema", 2);
        yaml.set("stage", stageIndex);
        totals.forEach((id, value) -> yaml.set("totals." + id.replace(':', '|'), value));
        yaml.set("contributors", contributors.stream().map(UUID::toString).toList());
        yaml.set("applied",new ArrayList<>(applied));
        yaml.set("migration-blocked",migrationBlocked);
        credited.forEach((owner,amounts)->amounts.forEach((material,amount)->yaml.set("credit."+owner+"."+material.replace(':','|'),amount)));
        history.forEach((project,players)->players.forEach((owner,amounts)->amounts.forEach((material,n)->yaml.set("history."+project+"."+owner+"."+material.replace(':','|'),n))));
        com.skyborn.forager.paper.data.YamlFiles.save(yaml,file);
    }
}
