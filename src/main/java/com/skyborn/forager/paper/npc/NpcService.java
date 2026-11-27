package com.skyborn.forager.paper.npc;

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
    private final java.util.Map<Integer,Offer> offers=new java.util.LinkedHashMap<>();
    public NpcService(Plugin plugin, Keys keys, ForagerItems items, ProfileRepository profiles, MenuService menus, CampaignService campaign) { this.plugin = plugin; this.keys = keys; this.items = items; this.profiles = profiles; this.menus = menus; this.campaign = campaign;
        try (var stream = getClass().getResourceAsStream("/orin-trades.json")) {
            if (stream==null) throw new IllegalStateException("Missing merchant catalog");
            for (var element : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray()) {
                var stage=element.getAsJsonObject();
                for (var entry : stage.getAsJsonArray("offers")) {
                    var o=entry.getAsJsonObject(); var offer=new Offer(o.get("id").getAsString(),stage.get("stage").getAsString(),o.get("slot").getAsInt(),
                            o.get("result").getAsString(),o.get("result_count").getAsInt(),o.get("cost").getAsString(),o.get("cost_count").getAsInt(),o.get("unique").getAsBoolean(),o.get("required_discovery").getAsString());
                    if (offers.putIfAbsent(offer.slot(),offer)!=null || !items.hasModel(offer.result()) || !items.hasModel(offer.cost()) || offer.resultCount()<1 || offer.costCount()<1) throw new IllegalStateException("Invalid merchant offer " + offer.id());
                }
            }
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    public Villager spawn(Location location, String rawType) {
        String type = rawType.toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type)) throw new IllegalArgumentException("Unknown NPC type: " + rawType);
        Villager villager = location.getWorld().spawn(location, Villager.class, npc -> {
            npc.setAI(false); npc.setInvulnerable(true); npc.setSilent(true); npc.setPersistent(true); npc.setInvisible(true);
            npc.customName(Component.text(displayName(type), NamedTextColor.GOLD)); npc.setCustomNameVisible(true);
            npc.getPersistentDataContainer().set(keys.npcType, PersistentDataType.STRING, type);
        });
        ItemDisplay visual = location.getWorld().spawn(location, ItemDisplay.class, display -> {
            String id = "npc_" + type;
            ItemStack stack; try { stack = items.create(id); } catch (IllegalArgumentException ignored) { stack = new ItemStack(org.bukkit.Material.PLAYER_HEAD); }
            display.setItemStack(stack); display.setPersistent(true); display.setTransformation(new Transformation(new Vector3f(0, -0.15f, 0), new Quaternionf(), new Vector3f(1, 1, 1), new Quaternionf()));
            display.getPersistentDataContainer().set(keys.npcType, PersistentDataType.STRING, "visual:" + type);
        });
        villager.addPassenger(visual); return villager;
    }

    @EventHandler(ignoreCancelled=true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand()!=org.bukkit.inventory.EquipmentSlot.HAND) return;
        String type = event.getRightClicked().getPersistentDataContainer().get(keys.npcType, PersistentDataType.STRING);
        if (type == null || type.startsWith("visual:")) return;
        event.setCancelled(true); Player player = event.getPlayer(); var profile = profiles.get(player.getUniqueId());
        switch (type) {
            case "orin" -> openOrin(player);
            case "blacksmith" -> { if (require(player, "orin_arrives", "The forge remains cold until Orin's work establishes the relic trade.")) menus.openForge(player); }
            case "arcanist" -> { if (require(player, "forge_restored", "The Arcanist is still waiting for the town forge to stabilize the relic tools.")) { if (profile.discoveries().add("chapter1:magic_awakened")) { profile.grantKnowledge(4); profile.grantMastery("arcanum",10); }
                profile.magicAwakened(true); profiles.save(profile); player.sendMessage(Component.text("The Arcanist awakens your mana.", NamedTextColor.LIGHT_PURPLE)); menus.openSkills(player); } }
            case "spellweaver" -> {
                if (!profile.magicAwakened()) {
                    player.sendMessage(Component.text("Have the Arcanist awaken your mana first.", NamedTextColor.GRAY));
                } else if (profile.discoveries().add("chapter1:spellweaver_first_scroll")) {
                    var deliveries=((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).deliveries();
                    deliveries.enqueue("spellweaver-"+player.getUniqueId(),player.getUniqueId(),items.create("scroll_ember_spark"));
                    profiles.save(profile);deliveries.claim(player);
                    player.sendMessage(Component.text("Here is Ember Spark. Mine a Flame Shard, craft a wand with a stick, then study this scroll at the Arcane Workbench.", NamedTextColor.LIGHT_PURPLE));
                } else player.sendMessage(Component.text("Study new scrolls at the Arcane Workbench, then load them into a matching focus.", NamedTextColor.LIGHT_PURPLE));
            }
            case "stable_keeper" -> player.sendMessage(Component.text("Place a wagon, then use a Horse Harness on a nearby horse. Right-click the wagon to choose Drive, Rear Seat, or Cargo.", NamedTextColor.GOLD));
            case "mine_foreman" -> {
                if (!campaign.has("mine_opened")) {
                    player.sendMessage(Component.text("We need three explorers to inspect the marked breach before I can release a relic sample.", NamedTextColor.GOLD));
                } else if (profile.discoveries().add("chapter1:foreman_relic_sample")) {
                    var deliveries=((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).deliveries();
                    deliveries.enqueue("foreman-"+player.getUniqueId(),player.getUniqueId(),items.create("relic_shard",12));
                    profiles.save(profile);deliveries.claim(player);
                    player.sendMessage(Component.text("Take this relic sample back to the marked mine. The other explorers must do the same.", NamedTextColor.GOLD));
                } else player.sendMessage(Component.text("Bring your relic sample to the marked breach in the mine.", NamedTextColor.GOLD));
            }
            default -> { }
        }
    }

    public void openOrin(Player player) {
        if (!require(player,"ancient_breach","Bring the Foreman’s relic shards back to the marked mine with three explorers first.")) return;
        var inventory=com.skyborn.forager.paper.ui.ForagerMenu.create("Orin the Antiquarian",27);
        var profile=profiles.get(player.getUniqueId());
        for (Offer offer : offers.values()) {
            if (!campaign.has(offer.stage()) || !offer.discovery().isEmpty() && !profile.discoveries().contains(offer.discovery())) continue;
            ItemStack item=items.create(offer.result(),offer.resultCount()); var meta=item.getItemMeta();
            meta.lore(java.util.List.of(Component.text("Cost: " + offer.costCount()+" "+offer.cost().replace('_',' '),NamedTextColor.GOLD),
                    Component.text(offer.unique() ? "Once per explorer" : "Click to trade",NamedTextColor.GRAY)));
            item.setItemMeta(meta); inventory.setItem(offer.slot(),item);
            com.skyborn.forager.paper.ui.ForagerMenu.bind(inventory,offer.slot(),offer.id());
        }
        inventory.setItem(26, menus.icon(Material.ARROW, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 26, "back");
        player.openInventory(inventory);
    }
    public void trade(Player player,int slot) {
        Offer offer=offers.get(slot); if (offer==null || !campaign.has(offer.stage())) return;
        var profile=profiles.get(player.getUniqueId());
        if (!offer.discovery().isEmpty() && !profile.discoveries().contains(offer.discovery())) return;
        String receipt="orin_trade:"+offer.id();
        if (offer.unique() && profile.rewards().contains(receipt)) return;
        if (!items.consume(player.getInventory(),offer.cost(),offer.costCount())) { player.sendMessage(Component.text("You need "+offer.costCount()+" "+offer.cost().replace('_',' '),NamedTextColor.RED)); return; }
        var deliveries=((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).deliveries();
        deliveries.enqueue(offer.unique() ? "trade-"+player.getUniqueId()+"-"+slot : "trade-"+java.util.UUID.randomUUID(),player.getUniqueId(),items.create(offer.result(),offer.resultCount()));
        if (offer.unique()) { profile.rewards().add(receipt); profiles.save(profile); }
        deliveries.claim(player);
        campaign.record("meet_orin",player.getUniqueId());
        if (offer.result().equals("honed_runic_edge")) ((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).progression().discover(player,"chapter1:orin_forge_lesson","forge",2,10,4);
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
            case "blacksmith" -> "Town Blacksmith";
            case "arcanist" -> "Frontier Arcanist";
            case "spellweaver" -> "Spellweaver";
            case "stable_keeper" -> "Stable Keeper";
            default -> type;
        };
    }
}
