package com.skyborn.forager.paper.ui;

import com.skyborn.forager.paper.campaign.CampaignService;
import com.skyborn.forager.paper.community.CommunityService;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MenuService {
    public static final String CHAPTER = "FORAGER Chapter I";
    public static final String ARCANE = "Arcane Workbench";
    public static final String SKILLS = "Civilization Skills";
    public static final String FORGE = "Equipment Forge";
    private final com.skyborn.forager.paper.ForagerPaperPlugin plugin;
    private final ProfileRepository profiles;
    private final ForagerItems items;
    private final MagicService magic;
    private final ProgressionService progression;
    private final CampaignService campaign;
    private final CommunityService community;
    private final Map<UUID, Integer> arcanePages = new ConcurrentHashMap<>();
    private static final int[] SPELL_SLOTS = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43, 46, 47, 48, 50, 51, 52};

    public MenuService(com.skyborn.forager.paper.ForagerPaperPlugin plugin,ProfileRepository profiles, ForagerItems items, MagicService magic, ProgressionService progression, CampaignService campaign, CommunityService community) {
        this.plugin=plugin; this.profiles = profiles; this.items = items; this.magic = magic; this.progression = progression; this.campaign = campaign; this.community = community;
    }

    public void openChapter(Player player) {
        Inventory menu = ForagerMenu.create(CHAPTER, 54);
        frame(menu);
        var profile = profiles.get(player.getUniqueId());
        menu.setItem(4, icon(Material.BOOK, "Chapter I: Echoes of the Old World", List.of(campaign.objective(), "Ancient Knowledge: " + profile.knowledge(), "Artisan Points: " + profile.artisanPoints())));
        menu.setItem(10, icon(Material.COMPASS, "Opening Path", List.of("Mine: " + (campaign.has("mine_opened") ? "open" : campaign.count("mine_visit") + "/3 explorers"), "Relics: " + (campaign.has("ancient_breach") ? "recovered" : campaign.count("mine_relic") + "/3 explorers"), "Orin: " + (campaign.has("orin_arrives") ? "trading" : "waiting"))));
        menu.setItem(12, icon(Material.NETHER_STAR, "Civilization Skills", List.of("Click to view and unlock skills.", "Mastery is earned from discoveries.")));
        menu.setItem(14, icon(Material.AMETHYST_SHARD, "Magic and Arcane Workbench", List.of(profile.magicAwakened() ? "Mana awakened" : "Speak to the Arcanist after restoring the forge.", "Hold a wand or staff, then click here", "or use the placed Workbench.")));
        menu.setItem(16, icon(Material.ENDER_EYE, "Discoveries", List.of(profile.discoveries().size() + " unique finds", "Explore new ruins and Deepvaults.")));
        menu.setItem(28, icon(Material.ANVIL, "Equipment Forge", List.of("Click while holding equipment", "or use the placed Forge.")));
        menu.setItem(30, icon(Material.WRITABLE_BOOK, "Excavation Ledger", List.of(community.status(), "Click to contribute materials.")));
        menu.setItem(32, icon(Material.SPYGLASS, "Deepvault Expedition", List.of("Find a Deepvault Survey from Orin.", "Two reliquaries contain six guaranteed Sigils.", "Six different players fill the Beacons.")));
        menu.setItem(34, icon(Material.DIAMOND, "The Breach Sentinel", List.of("Destroy six conduits, then the Sentinel.", "Reward: 50 Knowledge, 25 diamonds,", "one Sentinel Shard and the opened Forge.")));
        menu.setItem(36,icon(Material.GOLD_NUGGET,"Weekly Frontier Event",List.of("Contribute, compare scores, and earn rewards.")));
        menu.setItem(49, icon(Material.CLOCK, "Current objective", List.of(campaign.objective())));
        player.openInventory(menu);
    }

    public void openJournal(Player player,String kind,int requestedPage) {
        var menu=ForagerMenu.create(kind,54);frame(menu);var profile=profiles.get(player.getUniqueId());
        java.util.List<String> entries;
        if (kind.equals("Discoveries")) entries=profile.discoveries().stream().sorted().toList();
        else if (kind.equals("Opening Path")) entries=List.of("Inspect the marked mine with three explorers", "Collect the Foreman's sample and return to the mine", "Two explorers trade with Orin", "Buy Runic Edges and improve equipment with two explorers", "Speak with the Arcanist and unlock Wand Initiate", "Study Ember Spark near an Arcane Workbench", "Load the spell into a Flame Wand and cast", "Three explorers discover Aurelian ruins");
        else if (kind.equals("Deepvault Expedition")) entries=List.of("Buy a Survey from Orin after Frontier Expeditions", "Right-click the Survey to set your compass", "Complete four community projects at the Ledger", "Explore new chunks for corrected Deepvault layouts", "Each reliquary contains three guaranteed Sigils", "Collect six Sigils from two Deepvaults", "Six different explorers offer one Sigil each");
        else entries=List.of("Current objective: "+campaign.objective(),"Set the arena using /forager finale setarena", "Place six Beacons within the configured arena radius", "Finish the shared excavation", "Sigils offered: "+plugin.finale().deposits()+"/6", "Gather six living Survival or Adventure players", "Destroy all conduits to expose the Sentinel", "Defeat the Sentinel to open the forge");
        int page=Math.max(0,Math.min(requestedPage,Math.max(0,(entries.size()-1)/21)));
        for (int i=page*21;i<Math.min(entries.size(),(page+1)*21);i++) {
            int offset=i%21,slot=10+offset/7*9+offset%7;
            menu.setItem(slot,icon(Material.BOOK,entries.get(i),List.of()));
        }
        if (page>0) { menu.setItem(45,icon(Material.ARROW,"Previous",List.of()));ForagerMenu.bind(menu,45,"page:"+(page-1)); }
        if ((page+1)*21<entries.size()) { menu.setItem(53,icon(Material.ARROW,"Next",List.of()));ForagerMenu.bind(menu,53,"page:"+(page+1)); }
        menu.setItem(49,icon(Material.ARROW,"Back to Chapter",List.of()));ForagerMenu.bind(menu,49,"back");player.openInventory(menu);
    }

    private void frame(Inventory menu) {
        ItemStack border = icon(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = 0; slot < menu.getSize(); slot++)
            if (slot < 9 || slot >= menu.getSize() - 9 || slot % 9 == 0 || slot % 9 == 8) menu.setItem(slot, border);
    }

    private final Map<UUID, Integer> skillPages = new java.util.HashMap<>();
    private static final int[] SKILL_SLOTS = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34};
    public void changeSkillPage(Player player, int delta) {
        skillPages.merge(player.getUniqueId(), delta, (oldPage, change) -> Math.max(0, oldPage + change));
        openSkills(player);
    }
    public void openSkills(Player player) {
        Inventory menu = ForagerMenu.create(SKILLS, 54);
        frame(menu);
        var profile = profiles.get(player.getUniqueId());
        var available = new ArrayList<>(progression.skills().values());
        int page = Math.min(skillPages.getOrDefault(player.getUniqueId(), 0), (available.size()-1)/SKILL_SLOTS.length);
        skillPages.put(player.getUniqueId(), page);
        for (int i = page*SKILL_SLOTS.length; i < Math.min(available.size(), (page+1)*SKILL_SLOTS.length); i++) {
            var skill = available.get(i); boolean unlocked = ProgressionService.has(profile, skill.id());
            int slot = SKILL_SLOTS[i%SKILL_SLOTS.length];
            menu.setItem(slot, icon(unlocked ? Material.LIME_DYE : Material.GRAY_DYE, skill.name(), List.of(skill.description(),
                    "Cost: " + skill.knowledge() + " Knowledge", "Requires: " + skill.mastery() + " " + skill.culture() + " Mastery",
                    "Prerequisites: " + (skill.prerequisites().isEmpty() ? "none" : String.join(", ", skill.prerequisites())), unlocked ? "Unlocked" : "Click to unlock")));
            ForagerMenu.bind(menu, slot, skill.id());
        }
        if (page > 0) { menu.setItem(45, icon(Material.ARROW, "Previous skills", List.of())); ForagerMenu.bind(menu,45,"previous"); }
        if ((page+1)*SKILL_SLOTS.length < available.size()) { menu.setItem(53, icon(Material.ARROW,"More skills",List.of())); ForagerMenu.bind(menu,53,"next"); }
        menu.setItem(49, icon(Material.BOOK,"Back to Chapter",List.of())); ForagerMenu.bind(menu,49,"back");
        player.openInventory(menu);
    }

    public void openArcane(Player player) {
        if (!campaign.has("forge_restored") || !profiles.get(player.getUniqueId()).magicAwakened()) {
            player.sendMessage(Component.text("Restore the forge, then speak with the Arcanist.", NamedTextColor.GRAY)); return;
        }
        ItemStack focusStack = player.getInventory().getItemInMainHand();
        if (!magic.isFocus(focusStack)) { player.sendMessage(Component.text("Hold a wand or staff in your main hand.", NamedTextColor.RED)); return; }
        FocusData focus = magic.focus(focusStack);
        Inventory menu = ForagerMenu.create(ARCANE, 54);
        frame(menu);
        menu.setItem(4, focusStack.clone());
        int slot = 10;
        for (var affinity : MagicAffinity.values()) {
            int cost = focus.nextShardCost(affinity);
            menu.setItem(slot++, icon(Material.AMETHYST_SHARD, affinity.name() + " " + focus.level(affinity), List.of("Next level costs " + cost + " " + affinity.id() + " shards.", "Click to contribute.")));
            if (slot == 17) slot = 19;
        }
        boolean staff = items.id(focusStack).orElse("").contains("staff");
        List<String> available = profiles.get(player.getUniqueId()).spells().stream()
                .filter(id -> SpellCatalog.get(id) != null && (SpellCatalog.get(id).focusType().name().equals("STAFF") == staff))
                .sorted().toList();
        int page = Math.min(arcanePages.getOrDefault(player.getUniqueId(), 0), Math.max(0, (available.size() - 1) / SPELL_SLOTS.length));
        arcanePages.put(player.getUniqueId(), page);
        for (int index = page * SPELL_SLOTS.length; index < Math.min(available.size(), (page + 1) * SPELL_SLOTS.length); index++) {
            String spellId = available.get(index);
            var spell = SpellCatalog.get(spellId);
            boolean loaded = focus.loadedSpells().contains(spellId);
            ForagerMenu.bind(menu, SPELL_SLOTS[index % SPELL_SLOTS.length], spellId);
            menu.setItem(SPELL_SLOTS[index % SPELL_SLOTS.length], icon(loaded ? Material.ENCHANTED_BOOK : Material.BOOK, spell.name(), List.of(SpellCatalog.summary(spellId), "Mana: " + spell.manaCost(), loaded ? "Left-click to select. Right-click to unload." : "Click to load.", "Spell: " + spell.id())));
        }
        if (page > 0) menu.setItem(45, icon(Material.SPECTRAL_ARROW, "Previous spells", List.of("Page " + page + ".")));
        if ((page + 1) * SPELL_SLOTS.length < available.size()) menu.setItem(53, icon(Material.SPECTRAL_ARROW, "More spells", List.of("Page " + (page + 2) + ".")));
        menu.setItem(49, icon(Material.ARROW, "Back to Chapter", List.of("Return to the Chapter I overview.")));
        player.openInventory(menu);
    }

    public void changeArcanePage(Player player, int direction) {
        arcanePages.merge(player.getUniqueId(), direction, (oldPage, change) -> Math.max(0, oldPage + change));
        openArcane(player);
    }

    public void openForge(Player player) {
        if (!campaign.has("orin_arrives")) {
            player.sendMessage(Component.text("Establish Orin's relic trade to open the Equipment Forge.", NamedTextColor.GRAY)); return;
        }
        Inventory menu = ForagerMenu.create(FORGE, 27);
        frame(menu);
        menu.setItem(10, icon(Material.ANVIL, "Damage Rank", List.of("FORAGER weapons", "+0.75 melee damage per rank", "Ranks 1/2/3: 0/2/3 Artisan Points","Forge mastery: 0/10/25","Requires a Honed Runic Edge each time")));
        menu.setItem(11, icon(Material.SHIELD, "Defense Rank", List.of("FORAGER armor", "4% damage reduction per rank", "2 Artisan Points")));
        menu.setItem(12, icon(Material.BLAZE_POWDER, "Spell Power Rank", List.of("Focuses, Robes, and Hoods", "+5% spell damage/healing per rank", "2 Artisan Points")));
        menu.setItem(13, icon(Material.LAPIS_LAZULI, "Mana Efficiency Rank", List.of("Focuses, Robes, and Hoods", "-3% mana cost per rank", "2 Artisan Points")));
        menu.setItem(14, icon(Material.ENDER_EYE, "Radius Rank", List.of("Focuses, Robes, and Hoods", "+0.5 block area per rank", "2 Artisan Points")));
        menu.setItem(15, icon(Material.CLOCK, "Duration Rank", List.of("Focuses, Robes, and Hoods", "+5% effect duration per rank", "2 Artisan Points")));
        menu.setItem(16, icon(Material.BOOKSHELF, "Capacity Rank", List.of("Wands and Staffs", "+1 loaded spell per rank", "2 Artisan Points")));
        menu.setItem(22, icon(Material.ENCHANTED_BOOK, "Custom Enchantments", List.of("Apply found enchantment books by sneak-right-clicking with the target in your offhand.")));
        menu.setItem(18, icon(Material.ARROW, "Back to Chapter", List.of("Return to the Chapter I overview.")));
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
