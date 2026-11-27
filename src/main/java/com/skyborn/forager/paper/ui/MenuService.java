package com.skyborn.forager.paper.ui;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.campaign.CampaignService;
import com.skyborn.forager.paper.community.CommunityService;
import com.skyborn.forager.paper.data.PlayerProfile;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.magic.FocusData;
import com.skyborn.forager.paper.magic.MagicAffinity;
import com.skyborn.forager.paper.magic.MagicService;
import com.skyborn.forager.paper.magic.SpellCatalog;
import com.skyborn.forager.paper.magic.SpellDefinition;
import com.skyborn.forager.paper.progression.ProgressionService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class MenuService {
    public static final String CHAPTER = "FORAGER Chapter I";
    public static final String ARCANE = "Arcane Workbench";
    public static final String SKILLS = "Civilization Skills";
    public static final String FORGE = "Equipment Forge";
    private final ForagerPaperPlugin plugin;
    private final ProfileRepository profiles;
    private final ForagerItems items;
    private final MagicService magic;
    private final ProgressionService progression;
    private final CampaignService campaign;
    private final CommunityService community;
    private final Map<UUID, Integer> arcanePages = new ConcurrentHashMap<>();
    private static final int[] SPELL_SLOTS = new int[]{28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43, 46, 47, 48, 50, 51, 52};
    private final Map<UUID, Integer> skillPages = new HashMap<>();
    private static final int[] SKILL_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    public MenuService(ForagerPaperPlugin plugin, ProfileRepository profiles, ForagerItems items, MagicService magic, ProgressionService progression, CampaignService campaign, CommunityService community) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.items = items;
        this.magic = magic;
        this.progression = progression;
        this.campaign = campaign;
        this.community = community;
    }

    public void openChapter(Player player) {
        Inventory inventory = ForagerMenu.create(CHAPTER, 54);
        frame(inventory);
        PlayerProfile profile = profiles.get(player.getUniqueId());
        inventory.setItem(4, icon(Material.BOOK, "Chapter I: Echoes of the Old World", List.of("Click for the Opening Path and first wand recipe.", "Ancient Knowledge: " + profile.knowledge(), "Artisan Points: " + profile.artisanPoints())));
        inventory.setItem(10, icon(Material.COMPASS, "Opening Path", List.of(campaign.mineDirections().trim(), "Mine: " + (campaign.has("mine_opened") ? "open" : campaign.count("mine_visit") + "/3 explorers"), "Relics: " + (campaign.has("ancient_breach") ? "recovered" : campaign.count("mine_relic") + "/3 explorers"), "Orin: " + (campaign.has("orin_arrives") ? "trading" : "waiting"))));
        inventory.setItem(12, icon(Material.NETHER_STAR, SKILLS, List.of("Click to view and unlock skills.", "Mastery is earned from discoveries.")));
        inventory.setItem(14, icon(Material.AMETHYST_SHARD, "Magic and Arcane Workbench", List.of(profile.magicAwakened() ? "Mana awakened" : "Speak to the Arcanist after restoring the forge.", "Hold a wand or staff, then click here", "or use the placed Workbench.")));
        inventory.setItem(16, icon(Material.ENDER_EYE, "Discoveries", List.of(profile.discoveries().size() + " unique finds", "Explore new ruins and Deepvaults.")));
        inventory.setItem(28, icon(Material.ANVIL, FORGE, List.of(campaign.has("orin_arrives") ? "Hold FORAGER equipment and click to open." : "Locked: two explorers must each buy an item from Orin.", "First upgrade: hold a Flame Wand and choose Spell Power.")));
        inventory.setItem(30, icon(campaign.has("frontier_expeditions") ? Material.WRITABLE_BOOK : Material.BARRIER, "Excavation Ledger", List.of(campaign.has("frontier_expeditions") ? community.status() : "Locked: cast spells, then have three explorers discover ruins.", campaign.has("frontier_expeditions") ? "Click to contribute materials." : "")));
        inventory.setItem(32, icon(Material.SPYGLASS, "Deepvault Expedition", List.of("Find a Deepvault Survey from Orin.", "Two reliquaries contain six guaranteed Sigils.", "Six different players fill the Beacons.")));
        inventory.setItem(34, icon(Material.DIAMOND, "The Breach Sentinel", List.of("Destroy six conduits, then the Sentinel.", "Reward: 50 Knowledge, 25 diamonds,", "one Sentinel Shard and the opened Forge.")));
        inventory.setItem(36, icon(Material.GOLD_NUGGET, "Weekly Frontier Event", List.of("Contribute, compare scores, and earn rewards.")));
        inventory.setItem(49, icon(Material.CLOCK, "Current objective", objectiveLines()));
        player.openInventory(inventory);
    }

    private List<String> objectiveLines() {
        List<String> lines = new ArrayList<>();
        for (String word : this.campaign.objective().split(" ")) {
            int last = lines.size() - 1;
            if (last < 0 || lines.get(last).length() + word.length() + 1 > 56) {
                lines.add(word);
                continue;
            }
            lines.set(last, lines.get(last) + " " + word);
        }
        lines.add("Click to open the Opening Path.");
        return lines;
    }

    public void openJournal(Player player, String title, int requestedPage) {
        Inventory inventory = ForagerMenu.create(title, 54);
        this.frame(inventory);
        PlayerProfile profile = this.profiles.get(player.getUniqueId());
        List<String> entries = title.equals("Discoveries") ? profile.discoveries().stream().sorted().toList() : (title.equals("Opening Path") ? List.of("Visit the marked mine with three explorers", "Get a Foreman sample and bring it back to the mine", "Two explorers each buy an item from Orin", "Craft a Flame Wand before the Forge upgrade", "Two explorers each upgrade FORAGER gear", "Visit the Arcanist and unlock Wand Initiate", "Get Ember Spark from the Spellweaver", "Study the scroll at the Arcane Workbench", "Load Ember Spark in the Flame Wand and cast", "Three explorers discover Aurelian ruins") : (title.equals("Deepvault Expedition") ? List.of("Buy a Survey from Orin after Frontier Expeditions", "Right-click the Survey to set your compass", "Complete four community projects at the Ledger", "Explore new chunks for corrected Deepvault layouts", "Each reliquary contains three guaranteed Sigils", "Collect six Sigils from two Deepvaults", "Six different explorers offer one Sigil each") : List.of("Current objective: " + this.campaign.objective(), "Set the arena using /forager finale setarena", "Place six Beacons within the configured arena radius", "Finish the shared excavation", "Sigils offered: " + this.plugin.finale().deposits() + "/6", "Gather six living Survival or Adventure players", "Destroy all conduits to expose the Sentinel", "Defeat the Sentinel to open the forge")));
        int page = Math.max(0, Math.min(requestedPage, Math.max(0, (entries.size() - 1) / 21)));
        for (int i = page * 21; i < Math.min(entries.size(), (page + 1) * 21); ++i) {
            int offset = i % 21;
            int slot = 10 + offset / 7 * 9 + offset % 7;
            String entry = entries.get(i);
            List<String> lore = List.of();
            if (title.equals("Opening Path")) {
                lore = switch (i) {
                    case 0, 1 -> List.of(this.campaign.mineDirections().trim());
                    case 2 -> List.of("Opening trade: a Honed Runic Edge costs 5 Relic Shards.", "Buying it also earns your first Forge lesson.");
                    case 3 -> List.of("Craft with a Flame Shard above and to the right of a Stick.");
                    case 4 -> List.of("Hold your Flame Wand and select Spell Power at the Forge.", "Costs 2 Artisan Points. Orin's Forge lesson gives 4.");
                    default -> List.of();
                };
            }
            inventory.setItem(slot, this.icon(Material.BOOK, entry, lore));
        }
        if (page > 0) {
            inventory.setItem(45, this.icon(Material.ARROW, "Previous", List.of()));
            ForagerMenu.bind(inventory, 45, "page:" + (page - 1));
        }
        if ((page + 1) * 21 < entries.size()) {
            inventory.setItem(53, this.icon(Material.ARROW, "Next", List.of()));
            ForagerMenu.bind(inventory, 53, "page:" + (page + 1));
        }
        inventory.setItem(49, this.icon(Material.ARROW, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 49, "back");
        player.openInventory(inventory);
    }

    private void frame(Inventory inventory) {
        ItemStack pane = this.icon(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inventory.getSize(); ++i) {
            if (i >= 9 && i < inventory.getSize() - 9 && i % 9 != 0 && i % 9 != 8) continue;
            inventory.setItem(i, pane);
        }
    }

    public void changeSkillPage(Player player, int delta) {
        this.skillPages.merge(player.getUniqueId(), delta, (current, change) -> Math.max(0, current + change));
        this.openSkills(player);
    }

    public void openSkills(Player player) {
        Inventory inventory = ForagerMenu.create(SKILLS, 54);
        this.frame(inventory);
        PlayerProfile profile = this.profiles.get(player.getUniqueId());
        List<ProgressionService.Skill> skills = new ArrayList<>(this.progression.skills().values());
        skills.sort(Comparator.comparingInt(candidate -> candidate.id().endsWith("/wand_initiate") ? 0 : (candidate.id().endsWith("/staff_initiate") ? 1 : 2)));
        int page = Math.min(this.skillPages.getOrDefault(player.getUniqueId(), 0), (skills.size() - 1) / SKILL_SLOTS.length);
        this.skillPages.put(player.getUniqueId(), page);
        for (int i = page * SKILL_SLOTS.length; i < Math.min(skills.size(), (page + 1) * SKILL_SLOTS.length); ++i) {
            ProgressionService.Skill skill = skills.get(i);
            boolean unlocked = ProgressionService.has(profile, skill.id());
            int slot = SKILL_SLOTS[i % SKILL_SLOTS.length];
            inventory.setItem(slot, this.icon(unlocked ? Material.LIME_DYE : Material.GRAY_DYE, skill.name(), List.of(skill.description(), "Cost: " + skill.knowledge() + " Knowledge", "Requires: " + skill.mastery() + " " + skill.culture() + " Mastery", "Prerequisites: " + (skill.prerequisites().isEmpty() ? "none" : String.join(", ", skill.prerequisites())), unlocked ? "Unlocked" : "Click to unlock")));
            ForagerMenu.bind(inventory, slot, skill.id());
        }
        if (page > 0) {
            inventory.setItem(45, this.icon(Material.ARROW, "Previous skills", List.of()));
            ForagerMenu.bind(inventory, 45, "previous");
        }
        if ((page + 1) * SKILL_SLOTS.length < skills.size()) {
            inventory.setItem(53, this.icon(Material.ARROW, "More skills", List.of()));
            ForagerMenu.bind(inventory, 53, "next");
        }
        inventory.setItem(49, this.icon(Material.BOOK, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 49, "back");
        player.openInventory(inventory);
    }

    public void openArcane(Player player) {
        if (!this.campaign.has("forge_restored") || !this.profiles.get(player.getUniqueId()).magicAwakened()) {
            player.sendMessage(Component.text("Restore the forge, then speak with the Arcanist.", NamedTextColor.GRAY));
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!this.magic.isFocus(held)) {
            player.sendMessage(Component.text("Hold a wand or staff in your main hand.", NamedTextColor.RED));
            return;
        }
        FocusData focusData = this.magic.focus(held);
        boolean staff = this.items.id(held).orElse("").contains("staff");
        boolean canUse = this.magic.canUse(player, held);
        String skillName = staff ? "Staff Initiate" : "Wand Initiate";
        Inventory inventory = ForagerMenu.create(ARCANE, 54);
        this.frame(inventory);
        inventory.setItem(4, held.clone());
        String activeId = focusData.selectedSpell();
        SpellDefinition active = SpellCatalog.get(activeId);
        inventory.setItem(6, this.icon(active == null ? Material.BOOK : Material.ENCHANTED_BOOK, (active == null ? "No spell selected" : "Active: " + active.name()), List.of("Loaded: " + focusData.loadedSpells().size() + "/" + this.magic.capacity(player, held), canUse ? "Right-click in the world to cast your active spell." : "Unlock " + skillName + " first.")));
        if (!canUse) {
            inventory.setItem(22, this.icon(Material.BARRIER, "Unlock " + skillName, List.of("This focus is locked until you learn the matching skill.", "Click to open Civilization Skills.")));
        }
        int slot = 10;
        for (MagicAffinity affinity : MagicAffinity.values()) {
            int cost = focusData.nextShardCost(affinity);
            inventory.setItem(slot++, this.icon(Material.AMETHYST_SHARD, affinity.name() + " " + focusData.level(affinity), List.of("Next level costs " + cost + " " + affinity.id() + " shards.", canUse ? "Click to contribute." : "Locked: unlock " + skillName + " first.")));
            if (slot != 17) continue;
            slot = 19;
        }
        List<String> spells = this.profiles.get(player.getUniqueId()).spells().stream().filter(id -> SpellCatalog.get(id) != null && SpellCatalog.get(id).focusType().name().equals("STAFF") == staff).sorted().toList();
        if (spells.isEmpty()) {
            inventory.setItem(31, this.icon(Material.PAPER, "No matching spells learned", List.of("Hold a matching scroll and use it near this Workbench.", "The Spellweaver offers Ember Spark for wands.")));
        }
        int page = Math.min(this.arcanePages.getOrDefault(player.getUniqueId(), 0), Math.max(0, (spells.size() - 1) / SPELL_SLOTS.length));
        this.arcanePages.put(player.getUniqueId(), page);
        for (int i = page * SPELL_SLOTS.length; i < Math.min(spells.size(), (page + 1) * SPELL_SLOTS.length); ++i) {
            String spellId = spells.get(i);
            SpellDefinition spell = SpellCatalog.get(spellId);
            boolean loaded = focusData.loadedSpells().contains(spellId);
            ForagerMenu.bind(inventory, SPELL_SLOTS[i % SPELL_SLOTS.length], spellId);
            inventory.setItem(SPELL_SLOTS[i % SPELL_SLOTS.length], this.icon(loaded ? Material.ENCHANTED_BOOK : Material.BOOK, spell.name() + (spellId.equals(activeId) ? " (Active)" : ""), List.of(SpellCatalog.summary(spellId), "Mana: " + spell.manaCost(), loaded ? "Left-click to select. Right-click to unload." : "Click to load and select.")));
        }
        if (page > 0) {
            inventory.setItem(45, this.icon(Material.SPECTRAL_ARROW, "Previous spells", List.of("Page " + page + ".")));
        }
        if ((page + 1) * SPELL_SLOTS.length < spells.size()) {
            inventory.setItem(53, this.icon(Material.SPECTRAL_ARROW, "More spells", List.of("Page " + (page + 2) + ".")));
        }
        inventory.setItem(49, this.icon(Material.ARROW, "Back to Chapter", List.of("Return to the Chapter I overview.")));
        player.openInventory(inventory);
    }

    public void changeArcanePage(Player player, int delta) {
        this.arcanePages.merge(player.getUniqueId(), delta, (current, change) -> Math.max(0, current + change));
        this.openArcane(player);
    }

    public void openForge(Player player) {
        if (!this.campaign.has("orin_arrives")) {
            player.sendMessage(Component.text("Establish Orin's relic trade to open the Equipment Forge.", NamedTextColor.GRAY));
            return;
        }
        Inventory inventory = ForagerMenu.create(FORGE, 27);
        this.frame(inventory);
        inventory.setItem(4, this.icon(Material.BOOK, "Your Forge upgrade", List.of("Hold FORAGER gear in your main hand.", "Early option: Flame Wand, then click Spell Power.", "Artisan Points: " + this.profiles.get(player.getUniqueId()).artisanPoints())));
        inventory.setItem(10, this.icon(Material.ANVIL, "Damage Rank", List.of("FORAGER weapons", "+0.75 melee damage per rank", "Ranks 1/2/3: 0/2/3 Artisan Points", "Forge mastery: 0/10/25", "Requires a Honed Runic Edge each time")));
        inventory.setItem(11, this.icon(Material.SHIELD, "Defense Rank", List.of("FORAGER armor", "4% damage reduction per rank", "2 Artisan Points")));
        inventory.setItem(12, this.icon(Material.BLAZE_POWDER, "Spell Power Rank", List.of("Focuses, Robes, and Hoods", "+5% spell damage/healing per rank", "Current held rank: " + this.plugin.equipment().statRank(player.getInventory().getItemInMainHand(), "spell_power"), "2 Artisan Points")));
        inventory.setItem(13, this.icon(Material.LAPIS_LAZULI, "Mana Efficiency Rank", List.of("Focuses, Robes, and Hoods", "-3% mana cost per rank", "2 Artisan Points")));
        inventory.setItem(14, this.icon(Material.ENDER_EYE, "Radius Rank", List.of("Focuses, Robes, and Hoods", "+0.5 block area per rank", "2 Artisan Points")));
        inventory.setItem(15, this.icon(Material.CLOCK, "Duration Rank", List.of("Focuses, Robes, and Hoods", "+5% effect duration per rank", "2 Artisan Points")));
        inventory.setItem(16, this.icon(Material.BOOKSHELF, "Capacity Rank", List.of("Wands and Staffs", "+1 loaded spell per rank", "2 Artisan Points")));
        inventory.setItem(22, this.icon(Material.ENCHANTED_BOOK, "Custom Enchantments", List.of("Apply found enchantment books by sneak-right-clicking with the target in your offhand.")));
        inventory.setItem(18, this.icon(Material.ARROW, "Back to Chapter", List.of("Return to the Chapter I overview.")));
        player.openInventory(inventory);
    }

    public ItemStack icon(Material material, String name, List<String> loreLines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.customName(Component.text(name, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        meta.lore(loreLines.stream().filter(line -> line != null && !line.isBlank()).map(line -> (TextComponent)Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList());
        stack.setItemMeta(meta);
        return stack;
    }
}
