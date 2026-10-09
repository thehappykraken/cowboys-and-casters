package com.skyborn.forager.paper.ui;

import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.magic.FocusData;
import com.skyborn.forager.paper.magic.MagicAffinity;
import com.skyborn.forager.paper.magic.MagicService;
import com.skyborn.forager.paper.magic.SpellCatalog;
import com.skyborn.forager.paper.progression.ProgressionService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class MenuService {
    public static final String CHAPTER = "FORAGER Chapter I";
    public static final String ARCANE = "Arcane Workbench";
    public static final String SKILLS = "Civilization Skills";
    public static final String FORGE = "Equipment Forge";
    private final ProfileRepository profiles;
    private final ForagerItems items;
    private final MagicService magic;
    private final ProgressionService progression;

    public MenuService(ProfileRepository profiles, ForagerItems items, MagicService magic, ProgressionService progression) {
        this.profiles = profiles; this.items = items; this.magic = magic; this.progression = progression;
    }

    public void openChapter(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, Component.text(CHAPTER));
        var profile = profiles.get(player.getUniqueId());
        menu.setItem(10, icon(Material.BOOK, "Chapter I: Echoes of the Old World", List.of("Ancient Knowledge: " + profile.knowledge(), "Artisan Points: " + profile.artisanPoints())));
        menu.setItem(12, icon(Material.NETHER_STAR, "Civilization Skills", List.of("Click to view and unlock skills.")));
        menu.setItem(14, icon(Material.AMETHYST_SHARD, "Magic", List.of(profile.magicAwakened() ? "Awakened" : "Dormant", "Use an Arcane Workbench to configure a focus.")));
        menu.setItem(16, icon(Material.ENDER_EYE, "Discoveries", new ArrayList<>(profile.discoveries())));
        player.openInventory(menu);
    }

    public void openSkills(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, Component.text(SKILLS));
        int slot = 10;
        var profile = profiles.get(player.getUniqueId());
        for (var skill : progression.skills().values()) {
            boolean unlocked = profile.skills().contains(skill.id());
            menu.setItem(slot++, icon(unlocked ? Material.LIME_DYE : Material.GRAY_DYE, skill.name(), List.of(skill.description(), "Cost: " + skill.knowledge() + " Knowledge", "Requires: " + skill.mastery() + " " + skill.culture() + " Mastery", unlocked ? "Unlocked" : "Click to unlock", "ID: " + skill.id())));
        }
        player.openInventory(menu);
    }

    public void openArcane(Player player) {
        ItemStack focusStack = player.getInventory().getItemInMainHand();
        if (!magic.isFocus(focusStack)) { player.sendMessage(Component.text("Hold a wand or staff in your main hand.", NamedTextColor.RED)); return; }
        FocusData focus = magic.focus(focusStack);
        Inventory menu = Bukkit.createInventory(null, 54, Component.text(ARCANE));
        menu.setItem(4, focusStack.clone());
        int slot = 10;
        for (var affinity : MagicAffinity.values()) {
            int cost = focus.nextShardCost(affinity);
            menu.setItem(slot++, icon(Material.AMETHYST_SHARD, affinity.name() + " " + focus.level(affinity), List.of("Next level costs " + cost + " " + affinity.id() + " shards.", "Click to contribute.")));
            if (slot == 17) slot = 19;
        }
        slot = 28;
        boolean staff = items.id(focusStack).orElse("").contains("staff");
        for (String spellId : profiles.get(player.getUniqueId()).spells()) {
            var spell = SpellCatalog.get(spellId);
            if (spell == null || (spell.focusType().name().equals("STAFF") != staff) || slot >= 54) continue;
            boolean loaded = focus.loadedSpells().contains(spellId);
            menu.setItem(slot++, icon(loaded ? Material.ENCHANTED_BOOK : Material.BOOK, spell.name(), List.of(SpellCatalog.summary(spellId), "Mana: " + spell.manaCost(), loaded ? "Left-click to select. Right-click to unload." : "Click to load.", "Spell: " + spell.id())));
        }
        player.openInventory(menu);
    }

    public void openForge(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, Component.text(FORGE));
        menu.setItem(10, icon(Material.ANVIL, "Damage Rank", List.of("FORAGER weapons", "+0.75 melee damage per rank", "2 Artisan Points + Honed Runic Edge")));
        menu.setItem(11, icon(Material.SHIELD, "Defense Rank", List.of("FORAGER armor", "4% damage reduction per rank", "2 Artisan Points")));
        menu.setItem(12, icon(Material.BLAZE_POWDER, "Spell Power Rank", List.of("Focuses, Robes, and Hoods", "+5% spell damage/healing per rank", "2 Artisan Points")));
        menu.setItem(13, icon(Material.LAPIS_LAZULI, "Mana Efficiency Rank", List.of("Focuses, Robes, and Hoods", "-3% mana cost per rank", "2 Artisan Points")));
        menu.setItem(14, icon(Material.ENDER_EYE, "Radius Rank", List.of("Focuses, Robes, and Hoods", "+0.5 block area per rank", "2 Artisan Points")));
        menu.setItem(15, icon(Material.CLOCK, "Duration Rank", List.of("Focuses, Robes, and Hoods", "+5% effect duration per rank", "2 Artisan Points")));
        menu.setItem(16, icon(Material.BOOKSHELF, "Capacity Rank", List.of("Wands and Staffs", "+1 loaded spell per rank", "2 Artisan Points")));
        menu.setItem(22, icon(Material.ENCHANTED_BOOK, "Custom Enchantments", List.of("Apply found enchantment books by sneak-right-clicking with the target in your offhand.")));
        player.openInventory(menu);
    }

    public ItemStack icon(Material material, String name, List<String> lines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.customName(Component.text(name, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        meta.lore(lines.stream().filter(value -> value != null && !value.isBlank()).map(value -> Component.text(value, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList());
        item.setItemMeta(meta);
        return item;
    }
}
