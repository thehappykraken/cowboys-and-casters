package com.skyborn.forager.paper.npc;

import com.google.gson.JsonParser;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import java.util.List;
import com.skyborn.forager.paper.ui.ForagerMenu;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.campaign.CampaignService;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.ui.MenuService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.Set;

public final class NpcService implements Listener {
    public static final Set<String> TYPES = Set.of("orin", "mine_foreman", "blacksmith", "arcanist", "spellweaver", "stable_keeper");
    private final Plugin plugin;
    private final Keys keys;
    private final ForagerItems items;
    private final ProfileRepository profiles;
    private final MenuService menus;
    private final CampaignService campaign;

    private record Offer(String id,String stage,int slot,String result,int resultCount,String cost,int costCount,boolean unique,String discovery) { }
    private final Map<Integer,Offer> offers=new LinkedHashMap<>();
    public NpcService(Plugin plugin, Keys keys, ForagerItems items, ProfileRepository profiles, MenuService menus, CampaignService campaign) { this.plugin = plugin; this.keys = keys; this.items = items; this.profiles = profiles; this.menus = menus; this.campaign = campaign;
        try (var stream = getClass().getResourceAsStream("/orin-trades.json")) {
            if (stream==null) throw new IllegalStateException("Missing merchant catalog");
            for (var element : JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonArray()) {
                var stage=element.getAsJsonObject();
                for (var entry : stage.getAsJsonArray("offers")) {
                    var o=entry.getAsJsonObject(); var offer=new Offer(o.get("id").getAsString(),stage.get("stage").getAsString(),o.get("slot").getAsInt(),
                            o.get("result").getAsString(),o.get("result_count").getAsInt(),o.get("cost").getAsString(),o.get("cost_count").getAsInt(),o.get("unique").getAsBoolean(),o.get("required_discovery").getAsString());
                    if (offers.putIfAbsent(offer.slot(),offer)!=null || !items.hasModel(offer.result()) || !items.hasModel(offer.cost()) || offer.resultCount()<1 || offer.costCount()<1) throw new IllegalStateException("Invalid merchant offer " + offer.id());
                }
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    public Villager spawn(Location location, String rawType) {
        String type = rawType.toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type)) throw new IllegalArgumentException("Unknown NPC type: " + rawType);
        Villager villager = location.getWorld().spawn(location, Villager.class, npc -> {
            npc.setAI(false); npc.setInvulnerable(true); npc.setSilent(true); npc.setPersistent(true); npc.setInvisible(true);
            npc.customName(Component.text(displayName(type), NamedTextColor.GOLD)); npc.setCustomNameVisible(true);
            npc.getPersistentDataContainer().set(keys.npcType, PersistentDataType.STRING, type);
        });
        attachVisual(villager, type);
        return villager;
    }

    private final Map<UUID, ItemDisplay> visuals = new HashMap<>();
    private void attachVisual(Villager npc, String type) {
        ItemDisplay visual = npc.getWorld().spawn(upright(npc.getLocation()), ItemDisplay.class, display -> {
            display.setItemStack(items.create("npc_" + type));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setTeleportDuration(1);
            display.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(1.3f),new Quaternionf()));
            display.setPersistent(false);
            display.setInvulnerable(true);
            display.getPersistentDataContainer().set(keys.npcType, PersistentDataType.STRING, "visual:" + type);
        });
        visuals.put(npc.getUniqueId(), visual);
    }
    private static Location upright(Location location) { location.setPitch(0); return location; }
    private int scanTick;
    public void tick() {
        visuals.entrySet().removeIf(entry -> {
            var npc=Bukkit.getEntity(entry.getKey());
            if(npc==null || !npc.isValid()) { entry.getValue().remove(); return true; }
            if(!entry.getValue().isValid())return true;
            entry.getValue().teleport(upright(npc.getLocation()));
            return false;
        });
        if(scanTick++%20!=0)return;
        for(var world:Bukkit.getWorlds())for(Villager npc:world.getEntitiesByClass(Villager.class)) {
            String type=npc.getPersistentDataContainer().get(keys.npcType,PersistentDataType.STRING);
            if(type==null || !TYPES.contains(type))continue;
            npc.setAdult(); npc.setInvisible(true); npc.setCollidable(false);
            for(var passenger:new ArrayList<>(npc.getPassengers()))if(passenger instanceof ItemDisplay) { npc.removePassenger(passenger); passenger.remove(); }
            if(!visuals.containsKey(npc.getUniqueId()))attachVisual(npc,type);
        }
    }
    public void close() { visuals.values().forEach(ItemDisplay::remove); visuals.clear(); }

    @EventHandler(ignoreCancelled=true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand()!=EquipmentSlot.HAND) return;
        String type = event.getRightClicked().getPersistentDataContainer().get(keys.npcType, PersistentDataType.STRING);
        if (type == null || type.startsWith("visual:")) return;
        event.setCancelled(true); Player player = event.getPlayer(); var profile = profiles.get(player.getUniqueId());
        ((ForagerPaperPlugin)plugin).openProgression().openRole(player,type);
    }

    public void openOrin(Player player) { ((ForagerPaperPlugin)plugin).openProgression().openRole(player,"orin"); }
    public void trade(Player player,int slot) {
        Offer offer=offers.get(slot); if (offer==null || !campaign.has(offer.stage())) return;
        var profile=profiles.get(player.getUniqueId());
        if (!offer.discovery().isEmpty() && !profile.discoveries().contains(offer.discovery())) return;
        String receipt="orin_trade:"+offer.id();
        if (offer.unique() && profile.rewards().contains(receipt)) return;
        if (!items.consume(player.getInventory(),offer.cost(),offer.costCount())) { player.sendMessage(Component.text("You need "+offer.costCount()+" "+offer.cost().replace('_',' '),NamedTextColor.RED)); return; }
        var deliveries=((ForagerPaperPlugin)plugin).deliveries();
        deliveries.enqueue(offer.unique() ? "trade-"+player.getUniqueId()+"-"+slot : "trade-"+UUID.randomUUID(),player.getUniqueId(),items.create(offer.result(),offer.resultCount()));
        if (offer.unique()) { profile.rewards().add(receipt); profiles.save(profile); }
        deliveries.claim(player);
        campaign.record("meet_orin",player.getUniqueId());
        if (offer.result().equals("honed_runic_edge")) ((ForagerPaperPlugin)plugin).progression().discover(player,"chapter1:orin_forge_lesson","forge",2,10,4);
        openOrin(player);
    }

    private boolean require(Player player, String milestone, String message) {
        if (campaign.has(milestone)) return true;
        player.sendMessage(Component.text(message, NamedTextColor.GRAY)); return false;
    }

    private String displayName(String type) {
        return switch (type) {
            case "orin" -> "Orin the Antiquarian";
            case "mine_foreman" -> "Mine Foreman";
            case "blacksmith" -> "Combat Quartermaster";
            case "arcanist" -> "Arcane Scholar";
            case "spellweaver" -> "Spellweaver";
            case "stable_keeper" -> "Stable Keeper";
            default -> type;
        };
    }
}
