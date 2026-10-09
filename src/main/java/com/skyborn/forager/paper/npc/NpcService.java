package com.skyborn.forager.paper.npc;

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

    public NpcService(Plugin plugin, Keys keys, ForagerItems items, ProfileRepository profiles, MenuService menus, CampaignService campaign) { this.plugin = plugin; this.keys = keys; this.items = items; this.profiles = profiles; this.menus = menus; this.campaign = campaign; }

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

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        String type = event.getRightClicked().getPersistentDataContainer().get(keys.npcType, PersistentDataType.STRING);
        if (type == null || type.startsWith("visual:")) return;
        event.setCancelled(true); Player player = event.getPlayer(); var profile = profiles.get(player.getUniqueId());
        switch (type) {
            case "orin" -> openOrin(player);
            case "blacksmith" -> { if (require(player, "orin_arrives", "The forge remains cold until Orin's work establishes the relic trade.")) menus.openForge(player); }
            case "arcanist" -> { if (require(player, "forge_restored", "The Arcanist is still waiting for the town forge to stabilize the relic tools.")) { profile.magicAwakened(true); profile.discoveries().add("chapter1:magic_awakened"); profiles.save(profile); player.sendMessage(Component.text("The Arcanist awakens your mana.", NamedTextColor.LIGHT_PURPLE)); menus.openArcane(player); } }
            case "spellweaver" -> { if (require(player, "magic_awakened", "The old script remains unreadable until the town witnesses working magic.")) player.sendMessage(Component.text("Bring spell scrolls to an Arcane Workbench. I can teach you what the old ink remembers.", NamedTextColor.LIGHT_PURPLE)); }
            case "stable_keeper" -> player.sendMessage(Component.text("Place a wagon, then use a Horse Harness on a nearby horse. Only a player can take the front bench.", NamedTextColor.GOLD));
            case "mine_foreman" -> { profile.discoveries().add("chapter1:mine_opened"); profiles.save(profile); player.sendMessage(Component.text("The old mine broke into worked stone. Whatever is below was here first.", NamedTextColor.GOLD)); }
            default -> { }
        }
    }

    private void openOrin(Player player) {
        if (!require(player, "ancient_breach", "Orin will not reveal his collection until the mine relics are returned.")) return;
        var inventory = org.bukkit.Bukkit.createInventory(null, 27, Component.text("Orin the Antiquarian"));
        inventory.setItem(10, items.create("aurelian_tablet"));
        inventory.setItem(16, items.create("arcane_fabric", 4));
        if (campaign.has("orin_arrives")) {
            inventory.setItem(11, items.create("sunforged_blade"));
            inventory.setItem(12, items.create("honed_runic_edge"));
            inventory.setItem(13, items.create("aurelian_fieldplate"));
        }
        if (campaign.has("frontier_expeditions")) inventory.setItem(14, items.create("deepvault_survey"));
        player.openInventory(inventory);
        player.sendMessage(Component.text("Orin accepts Relic Shards. Tablet 8, Blade 12, Runic Edge 5, Fieldplate 16, Survey 24, Fabric bundle 6.", NamedTextColor.GOLD));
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
