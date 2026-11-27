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
import com.skyborn.forager.paper.ui.ForagerMenu;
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
import net.kyori.adventure.text.format.TextColor;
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
    private final Map<UUID, Integer> arcanePages = new ConcurrentHashMap<UUID, Integer>();
    private static final int[] SPELL_SLOTS = new int[]{28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43, 46, 47, 48, 50, 51, 52};
    private final Map<UUID, Integer> skillPages = new HashMap<UUID, Integer>();
    private static final int[] SKILL_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    public MenuService(ForagerPaperPlugin foragerPaperPlugin, ProfileRepository profileRepository, ForagerItems foragerItems, MagicService magicService, ProgressionService progressionService, CampaignService campaignService, CommunityService communityService) {
        this.plugin = foragerPaperPlugin;
        this.profiles = profileRepository;
        this.items = foragerItems;
        this.magic = magicService;
        this.progression = progressionService;
        this.campaign = campaignService;
        this.community = communityService;
    }

    public void openChapter(Player player) {
        Inventory inventory = ForagerMenu.create(CHAPTER, 54);
        this.frame(inventory);
        PlayerProfile playerProfile = this.profiles.get(player.getUniqueId());
        inventory.setItem(4, this.icon(Material.BOOK, "Chapter I: Echoes of the Old World", List.of("Click for the Opening Path and first wand recipe.", "Ancient Knowledge: " + playerProfile.knowledge(), "Artisan Points: " + playerProfile.artisanPoints())));
        inventory.setItem(10, this.icon(Material.COMPASS, "Opening Path", List.of(this.campaign.mineDirections().trim(), "Mine: " + (String)(this.campaign.has("mine_opened") ? "open" : this.campaign.count("mine_visit") + "/3 explorers"), "Relics: " + (String)(this.campaign.has("ancient_breach") ? "recovered" : this.campaign.count("mine_relic") + "/3 explorers"), "Orin: " + (this.campaign.has("orin_arrives") ? "trading" : "waiting"))));
        inventory.setItem(12, this.icon(Material.NETHER_STAR, SKILLS, List.of("Click to view and unlock skills.", "Mastery is earned from discoveries.")));
        inventory.setItem(14, this.icon(Material.AMETHYST_SHARD, "Magic and Arcane Workbench", List.of(playerProfile.magicAwakened() ? "Mana awakened" : "Speak to the Arcanist after restoring the forge.", "Hold a wand or staff, then click here", "or use the placed Workbench.")));
        inventory.setItem(16, this.icon(Material.ENDER_EYE, "Discoveries", List.of(playerProfile.discoveries().size() + " unique finds", "Explore new ruins and Deepvaults.")));
        inventory.setItem(28, this.icon(Material.ANVIL, FORGE, List.of(this.campaign.has("orin_arrives") ? "Hold FORAGER equipment and click to open." : "Locked: two explorers must each buy an item from Orin.", "First upgrade: hold a Flame Wand and choose Spell Power.")));
        inventory.setItem(30, this.icon(this.campaign.has("frontier_expeditions") ? Material.WRITABLE_BOOK : Material.BARRIER, "Excavation Ledger", List.of(this.campaign.has("frontier_expeditions") ? this.community.status() : "Locked: cast spells, then have three explorers discover ruins.", this.campaign.has("frontier_expeditions") ? "Click to contribute materials." : "")));
        inventory.setItem(32, this.icon(Material.SPYGLASS, "Deepvault Expedition", List.of("Find a Deepvault Survey from Orin.", "Two reliquaries contain six guaranteed Sigils.", "Six different players fill the Beacons.")));
        inventory.setItem(34, this.icon(Material.DIAMOND, "The Breach Sentinel", List.of("Destroy six conduits, then the Sentinel.", "Reward: 50 Knowledge, 25 diamonds,", "one Sentinel Shard and the opened Forge.")));
        inventory.setItem(36, this.icon(Material.GOLD_NUGGET, "Weekly Frontier Event", List.of("Contribute, compare scores, and earn rewards.")));
        inventory.setItem(49, this.icon(Material.CLOCK, "Current objective", this.objectiveLines()));
        player.openInventory(inventory);
    }

    private List<String> objectiveLines() {
        ArrayList<String> arrayList = new ArrayList<String>();
        for (String string : this.campaign.objective().split(" ")) {
            int n = arrayList.size() - 1;
            if (n < 0 || arrayList.get(n).length() + string.length() + 1 > 56) {
                arrayList.add(string);
                continue;
            }
            arrayList.set(n, arrayList.get(n) + " " + string);
        }
        arrayList.add("Click to open the Opening Path.");
        return arrayList;
    }

    public void openJournal(Player player, String string, int n) {
        Inventory inventory = ForagerMenu.create(string, 54);
        this.frame(inventory);
        PlayerProfile playerProfile = this.profiles.get(player.getUniqueId());
        List<String> list = string.equals("Discoveries") ? playerProfile.discoveries().stream().sorted().toList() : (string.equals("Opening Path") ? List.of("Visit the marked mine with three explorers", "Get a Foreman sample and bring it back to the mine", "Two explorers each buy an item from Orin", "Craft a Flame Wand before the Forge upgrade", "Two explorers each upgrade FORAGER gear", "Visit the Arcanist and unlock Wand Initiate", "Get Ember Spark from the Spellweaver", "Study the scroll at the Arcane Workbench", "Load Ember Spark in the Flame Wand and cast", "Three explorers discover Aurelian ruins") : (string.equals("Deepvault Expedition") ? List.of("Buy a Survey from Orin after Frontier Expeditions", "Right-click the Survey to set your compass", "Complete four community projects at the Ledger", "Explore new chunks for corrected Deepvault layouts", "Each reliquary contains three guaranteed Sigils", "Collect six Sigils from two Deepvaults", "Six different explorers offer one Sigil each") : List.of("Current objective: " + this.campaign.objective(), "Set the arena using /forager finale setarena", "Place six Beacons within the configured arena radius", "Finish the shared excavation", "Sigils offered: " + this.plugin.finale().deposits() + "/6", "Gather six living Survival or Adventure players", "Destroy all conduits to expose the Sentinel", "Defeat the Sentinel to open the forge")));
        int n2 = Math.max(0, Math.min(n, Math.max(0, (list.size() - 1) / 21)));
        for (int i = n2 * 21; i < Math.min(list.size(), (n2 + 1) * 21); ++i) {
            int n3 = i % 21;
            int n4 = 10 + n3 / 7 * 9 + n3 % 7;
            String string2 = (String)list.get(i);
            List<String> list2 = List.of();
            if (string.equals("Opening Path")) {
                list2 = switch (i) {
                    case 0, 1 -> List.of(this.campaign.mineDirections().trim());
                    case 2 -> List.of("Opening trade: a Honed Runic Edge costs 5 Relic Shards.", "Buying it also earns your first Forge lesson.");
                    case 3 -> List.of("Craft with a Flame Shard above and to the right of a Stick.");
                    case 4 -> List.of("Hold your Flame Wand and select Spell Power at the Forge.", "Costs 2 Artisan Points. Orin's Forge lesson gives 4.");
                    default -> List.of();
                };
            }
            inventory.setItem(n4, this.icon(Material.BOOK, string2, list2));
        }
        if (n2 > 0) {
            inventory.setItem(45, this.icon(Material.ARROW, "Previous", List.of()));
            ForagerMenu.bind(inventory, 45, "page:" + (n2 - 1));
        }
        if ((n2 + 1) * 21 < list.size()) {
            inventory.setItem(53, this.icon(Material.ARROW, "Next", List.of()));
            ForagerMenu.bind(inventory, 53, "page:" + (n2 + 1));
        }
        inventory.setItem(49, this.icon(Material.ARROW, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 49, "back");
        player.openInventory(inventory);
    }

    private void frame(Inventory inventory) {
        ItemStack itemStack = this.icon(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inventory.getSize(); ++i) {
            if (i >= 9 && i < inventory.getSize() - 9 && i % 9 != 0 && i % 9 != 8) continue;
            inventory.setItem(i, itemStack);
        }
    }

    public void changeSkillPage(Player player, int n3) {
        this.skillPages.merge(player.getUniqueId(), n3, (n, n2) -> Math.max(0, n + n2));
        this.openSkills(player);
    }

    public void openSkills(Player player) {
        Inventory inventory = ForagerMenu.create(SKILLS, 54);
        this.frame(inventory);
        PlayerProfile playerProfile = this.profiles.get(player.getUniqueId());
        ArrayList<ProgressionService.Skill> arrayList = new ArrayList<ProgressionService.Skill>(this.progression.skills().values());
        arrayList.sort(Comparator.comparingInt(skill -> skill.id().endsWith("/wand_initiate") ? 0 : (skill.id().endsWith("/staff_initiate") ? 1 : 2)));
        int n = Math.min(this.skillPages.getOrDefault(player.getUniqueId(), 0), (arrayList.size() - 1) / SKILL_SLOTS.length);
        this.skillPages.put(player.getUniqueId(), n);
        for (int i = n * SKILL_SLOTS.length; i < Math.min(arrayList.size(), (n + 1) * SKILL_SLOTS.length); ++i) {
            ProgressionService.Skill skill2 = arrayList.get(i);
            boolean bl = ProgressionService.has(playerProfile, skill2.id());
            int n2 = SKILL_SLOTS[i % SKILL_SLOTS.length];
            inventory.setItem(n2, this.icon(bl ? Material.LIME_DYE : Material.GRAY_DYE, skill2.name(), List.of(skill2.description(), "Cost: " + skill2.knowledge() + " Knowledge", "Requires: " + skill2.mastery() + " " + skill2.culture() + " Mastery", "Prerequisites: " + (skill2.prerequisites().isEmpty() ? "none" : String.join((CharSequence)", ", skill2.prerequisites())), bl ? "Unlocked" : "Click to unlock")));
            ForagerMenu.bind(inventory, n2, skill2.id());
        }
        if (n > 0) {
            inventory.setItem(45, this.icon(Material.ARROW, "Previous skills", List.of()));
            ForagerMenu.bind(inventory, 45, "previous");
        }
        if ((n + 1) * SKILL_SLOTS.length < arrayList.size()) {
            inventory.setItem(53, this.icon(Material.ARROW, "More skills", List.of()));
            ForagerMenu.bind(inventory, 53, "next");
        }
        inventory.setItem(49, this.icon(Material.BOOK, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 49, "back");
        player.openInventory(inventory);
    }

    public void openArcane(Player player) {
        if (!this.campaign.has("forge_restored") || !this.profiles.get(player.getUniqueId()).magicAwakened()) {
            player.sendMessage((Component)Component.text((String)"Restore the forge, then speak with the Arcanist.", (TextColor)NamedTextColor.GRAY));
            return;
        }
        ItemStack itemStack = player.getInventory().getItemInMainHand();
        if (!this.magic.isFocus(itemStack)) {
            player.sendMessage((Component)Component.text((String)"Hold a wand or staff in your main hand.", (TextColor)NamedTextColor.RED));
            return;
        }
        FocusData focusData = this.magic.focus(itemStack);
        boolean bl = this.items.id(itemStack).orElse("").contains("staff");
        boolean bl2 = this.magic.canUse(player, itemStack);
        String string2 = bl ? "Staff Initiate" : "Wand Initiate";
        Inventory inventory = ForagerMenu.create(ARCANE, 54);
        this.frame(inventory);
        inventory.setItem(4, itemStack.clone());
        String string3 = focusData.selectedSpell();
        SpellDefinition spellDefinition = SpellCatalog.get(string3);
        inventory.setItem(6, this.icon(spellDefinition == null ? Material.BOOK : Material.ENCHANTED_BOOK, (String)(spellDefinition == null ? "No spell selected" : "Active: " + spellDefinition.name()), List.of("Loaded: " + focusData.loadedSpells().size() + "/" + this.magic.capacity(player, itemStack), bl2 ? "Right-click in the world to cast your active spell." : "Unlock " + string2 + " first.")));
        if (!bl2) {
            inventory.setItem(22, this.icon(Material.BARRIER, "Unlock " + string2, List.of("This focus is locked until you learn the matching skill.", "Click to open Civilization Skills.")));
        }
        int n = 10;
        for (MagicAffinity object : MagicAffinity.values()) {
            int n2 = focusData.nextShardCost(object);
            inventory.setItem(n++, this.icon(Material.AMETHYST_SHARD, object.name() + " " + focusData.level(object), List.of("Next level costs " + n2 + " " + object.id() + " shards.", bl2 ? "Click to contribute." : "Locked: unlock " + string2 + " first.")));
            if (n != 17) continue;
            n = 19;
        }
        List<String> list = this.profiles.get(player.getUniqueId()).spells().stream().filter(string -> SpellCatalog.get(string) != null && SpellCatalog.get(string).focusType().name().equals("STAFF") == bl).sorted().toList();
        if (list.isEmpty()) {
            inventory.setItem(31, this.icon(Material.PAPER, "No matching spells learned", List.of("Hold a matching scroll and use it near this Workbench.", "The Spellweaver offers Ember Spark for wands.")));
        }
        int n3 = Math.min(this.arcanePages.getOrDefault(player.getUniqueId(), 0), Math.max(0, (list.size() - 1) / SPELL_SLOTS.length));
        this.arcanePages.put(player.getUniqueId(), n3);
        for (int i = n3 * SPELL_SLOTS.length; i < Math.min(list.size(), (n3 + 1) * SPELL_SLOTS.length); ++i) {
            String string4 = (String)list.get(i);
            SpellDefinition spellDefinition2 = SpellCatalog.get(string4);
            boolean bl3 = focusData.loadedSpells().contains(string4);
            ForagerMenu.bind(inventory, SPELL_SLOTS[i % SPELL_SLOTS.length], string4);
            inventory.setItem(SPELL_SLOTS[i % SPELL_SLOTS.length], this.icon(bl3 ? Material.ENCHANTED_BOOK : Material.BOOK, spellDefinition2.name() + (string4.equals(string3) ? " (Active)" : ""), List.of(SpellCatalog.summary(string4), "Mana: " + spellDefinition2.manaCost(), bl3 ? "Left-click to select. Right-click to unload." : "Click to load and select.")));
        }
        if (n3 > 0) {
            inventory.setItem(45, this.icon(Material.SPECTRAL_ARROW, "Previous spells", List.of("Page " + n3 + ".")));
        }
        if ((n3 + 1) * SPELL_SLOTS.length < list.size()) {
            inventory.setItem(53, this.icon(Material.SPECTRAL_ARROW, "More spells", List.of("Page " + (n3 + 2) + ".")));
        }
        inventory.setItem(49, this.icon(Material.ARROW, "Back to Chapter", List.of("Return to the Chapter I overview.")));
        player.openInventory(inventory);
    }

    public void changeArcanePage(Player player, int n3) {
        this.arcanePages.merge(player.getUniqueId(), n3, (n, n2) -> Math.max(0, n + n2));
        this.openArcane(player);
    }

    public void openForge(Player player) {
        if (!this.campaign.has("orin_arrives")) {
            player.sendMessage((Component)Component.text((String)"Establish Orin's relic trade to open the Equipment Forge.", (TextColor)NamedTextColor.GRAY));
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

    public ItemStack icon(Material material, String string2, List<String> list) {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.customName(Component.text((String)string2, (TextColor)NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        itemMeta.lore(list.stream().filter(string -> string != null && !string.isBlank()).map(string -> (TextComponent)Component.text((String)string, (TextColor)NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList());
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }
}
