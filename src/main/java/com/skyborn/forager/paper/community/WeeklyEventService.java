package com.skyborn.forager.paper.community;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.ui.ForagerMenu;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Persisted weekly donation competitions with bounded scores and reward receipts. */
public final class WeeklyEventService {
    public static final String MENU="Weekly Frontier Event";
    private static final String[] TYPES={"provisions","arcane","defense","relics"};
    private final ForagerPaperPlugin plugin;
    private final File file;
    private final Map<UUID,Integer> scores=new LinkedHashMap<>();
    private final Set<String> completed=new HashSet<>();
    private String round="",type="provisions",lastResult="No completed events.";
    private long ends;
    public WeeklyEventService(ForagerPaperPlugin plugin) {
        this.plugin=plugin;file=new File(plugin.getDataFolder(),"weekly-events.yml");
        var yaml=YamlConfiguration.loadConfiguration(file);
        round=yaml.getString("round","");type=yaml.getString("type","provisions");ends=yaml.getLong("ends");lastResult=yaml.getString("last-result",lastResult);
        completed.addAll(yaml.getStringList("completed"));
        var section=yaml.getConfigurationSection("scores");
        if (section!=null) for (String id:section.getKeys(false)) scores.put(UUID.fromString(id),section.getInt(id));
    }
    public void tick() {
        if (!plugin.getConfig().getBoolean("events.enabled",true) || !plugin.campaign().has("frontier_expeditions")) return;
        long now=System.currentTimeMillis();
        if (!round.isEmpty() && now>=ends) finish();
        if (round.isEmpty()) {
            // Monday 00:00 UTC, stable across restarts and daylight saving changes.
            long week=Math.floorDiv(now-345600000L,604800000L);
            if (completed.contains("week-"+week)) return;
            round="week-"+week;type=TYPES[Math.floorMod(week,TYPES.length)];ends=345600000L+(week+1)*604800000L;scores.clear();save();
        }
    }
    public void start(String type) {
        if (!List.of(TYPES).contains(type)) throw new IllegalArgumentException("Event types: provisions, arcane, defense, relics");
        if (!round.isEmpty()) finish();
        this.type=type;round="manual-"+UUID.randomUUID();ends=System.currentTimeMillis()+604800000L;scores.clear();save();
    }
    private String material() { return switch(type) { case "arcane" -> "forager:flame_shard";case "defense" -> "forager:defense_shard";case "relics" -> "forager:relic_shard";default -> "minecraft:bread"; }; }
    public boolean contribute(Player player,int requested) {
        tick(); if (round.isEmpty() || !plugin.getConfig().getBoolean("events.enabled",true) || !plugin.campaign().has("frontier_expeditions")) return false;
        String material=material();
        int limit=Math.max(1,plugin.getConfig().getInt("events.score-cap-per-player",1024));
        int available=material.startsWith("forager:") ? plugin.items().count(player.getInventory(),material) : Arrays.stream(player.getInventory().getStorageContents()).filter(item -> item!=null && item.getType()==Material.BREAD && plugin.items().id(item).isEmpty()).mapToInt(ItemStack::getAmount).sum();
        int amount=Math.min(Math.min(Math.max(1,requested),available),limit-scores.getOrDefault(player.getUniqueId(),0));if (amount<=0) return false;
        if (material.startsWith("forager:")) { if (!plugin.items().consume(player.getInventory(),material,amount)) return false; }
        else { int left=amount;for (ItemStack item:player.getInventory().getStorageContents()) if (item!=null && item.getType()==Material.BREAD && plugin.items().id(item).isEmpty()) { int take=Math.min(left,item.getAmount());item.setAmount(item.getAmount()-take);left-=take;if (left==0) break; } }
        scores.merge(player.getUniqueId(),amount,Integer::sum);save();return true;
    }
    public void finish() {
        if (round.isEmpty()) return;
        int best=scores.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        for (var entry:scores.entrySet()) {
            var profile=plugin.profiles().get(entry.getKey());
            if (!profile.rewards().add("event:"+round)) continue;
            boolean leader=entry.getValue()==best;
            profile.grantKnowledge(leader ? Math.max(0,plugin.getConfig().getInt("events.leader-knowledge",3)) : 1);
            profile.grantArtisanPoints(leader ? 2 : 1);plugin.profiles().save(profile);
        }
        completed.add(round);
        lastResult=type+": "+scores.size()+" participants; winning score "+best+". Tied leaders share rewards.";
        round="";scores.clear();save();
    }
    public void open(Player player) {
        tick();var menu=ForagerMenu.create(MENU,54);
        menu.setItem(4,plugin.menus().icon(Material.CLOCK,type+" competition",List.of(round.isEmpty() ? "Opens with Frontier Expeditions" : "Ends: "+Instant.ofEpochMilli(ends),lastResult)));
        menu.setItem(10,plugin.menus().icon(Material.CHEST,"Contribute "+material().replace('_',' '),List.of("Click: up to 64; shift-click: all","Your score: "+scores.getOrDefault(player.getUniqueId(),0),"Cap: "+plugin.getConfig().getInt("events.score-cap-per-player",1024))));ForagerMenu.bind(menu,10,"contribute");
        int slot=19;
        for (var entry:scores.entrySet().stream().sorted(Map.Entry.<UUID,Integer>comparingByValue().reversed()).limit(7).toList()) {
            String name=Bukkit.getOfflinePlayer(entry.getKey()).getName();
            menu.setItem(slot++,plugin.menus().icon(Material.GOLD_NUGGET,name==null ? entry.getKey().toString().substring(0,8) : name,List.of("Score: "+entry.getValue())));
        }
        menu.setItem(49,plugin.menus().icon(Material.ARROW,"Back to Chapter",List.of()));ForagerMenu.bind(menu,49,"back");player.openInventory(menu);
    }
    public void save() {
        var yaml=new YamlConfiguration();yaml.set("completed",new ArrayList<>(completed));yaml.set("round",round);yaml.set("type",type);yaml.set("ends",ends);yaml.set("last-result",lastResult);scores.forEach((id,value)->yaml.set("scores."+id,value));
        try { yaml.save(file); } catch (IOException exception) { throw new IllegalStateException("Cannot save weekly event",exception); }
    }
}
