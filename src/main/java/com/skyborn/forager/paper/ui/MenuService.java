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
import com.skyborn.forager.paper.magic.SpellPresentation;
import com.skyborn.forager.paper.progression.ProgressionService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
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
    private final Map<UUID, Integer> studyPages = new HashMap<>();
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

    public void openChapter(Player player) { plugin.openProgression().openStory(player); }

    private List<String> objectiveLines() {
        ArrayList<String> lines = new ArrayList<>();
        for (String word : campaign.objective().split(" ")) {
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

    public void openJournal(Player player, String title, int page) {
        Inventory inventory = ForagerMenu.create(title, 54);
        frame(inventory);
        PlayerProfile profile = profiles.get(player.getUniqueId());
        List<String> entries = title.equals("Discoveries") ? profile.discoveries().stream().sorted().toList() : (title.equals("Opening Path") ? List.of("One explorer can discover the marked mine", "Discover any generated FORAGER structure to awaken world magic", "Explore ruins and recover antiquities in any order", "Study scrolls at an Arcane Workbench", "Hold a matching focus and upgrade its affinity ranks", "Equip learned spells and right-click to cast", "Excavate with several meaningful contributors", "Only the Ancient Forge requires production victory") : (title.equals("Deepvault Expedition") ? List.of("Buy a Survey from Orin after Frontier Expeditions", "Right-click the Survey to set your compass", "Complete four community projects at the Ledger", "Explore new chunks for corrected Deepvault layouts", "Explore the Grand Arcanum for Sigils", "Collect six Sigils and offer them at the Beacons", "Any explorer may contribute Sigils; activation still needs a party") : List.of("Current objective: " + campaign.objective(), "Set the arena using /forager finale setarena", "Place six Beacons within the configured arena radius", "Finish the shared excavation", "Sigils offered: " + plugin.finale().deposits() + "/6", "Gather six living Survival or Adventure players", "Destroy all conduits to expose the Sentinel", "Defeat the Sentinel to open the forge")));
        int currentPage = Math.max(0, Math.min(page, Math.max(0, (entries.size() - 1) / 21)));
        for (int i = currentPage * 21; i < Math.min(entries.size(), (currentPage + 1) * 21); ++i) {
            int cell = i % 21;
            int slot = 10 + cell / 7 * 9 + cell % 7;
            String entry = entries.get(i);
            List<String> lore = List.of();
            if (title.equals("Opening Path")) {
                lore = switch (i) {
                    case 0, 1 -> List.of(campaign.mineDirections().trim());
                    case 2 -> List.of("Opening trade: a Honed Runic Edge costs 5 Relic Shards.", "Buying it also earns your first Forge lesson.");
                    case 3 -> List.of("Craft with a Flame Shard above and to the right of a Stick.");
                    case 4 -> List.of("Hold your Flame Wand and select Spell Power at the Forge.", "Costs 2 Artisan Points. Orin's Forge lesson gives 4.");
                    default -> List.of();
                };
            }
            inventory.setItem(slot, icon(Material.BOOK, entry, lore));
        }
        if (currentPage > 0) {
            inventory.setItem(45, icon(Material.ARROW, "Previous", List.of()));
            ForagerMenu.bind(inventory, 45, "page:" + (currentPage - 1));
        }
        if ((currentPage + 1) * 21 < entries.size()) {
            inventory.setItem(53, icon(Material.ARROW, "Next", List.of()));
            ForagerMenu.bind(inventory, 53, "page:" + (currentPage + 1));
        }
        inventory.setItem(49, icon(Material.ARROW, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 49, "back");
        player.openInventory(inventory);
    }

    private void frame(Inventory inventory) {
        ItemStack pane = icon(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inventory.getSize(); ++i) {
            if (i >= 9 && i < inventory.getSize() - 9 && i % 9 != 0 && i % 9 != 8) continue;
            inventory.setItem(i, pane);
        }
    }

    public void changeSkillPage(Player player, int delta) {
        skillPages.merge(player.getUniqueId(), delta, (current, change) -> Math.max(0, current + change));
        openSkills(player);
    }

    public void openSkills(Player player) {
        Inventory inventory = ForagerMenu.create(SKILLS, 54);
        frame(inventory);
        PlayerProfile profile = profiles.get(player.getUniqueId());
        ArrayList<ProgressionService.Skill> skills = new ArrayList<>(progression.skills().values());
        skills.sort(Comparator.comparingInt(skill -> skill.id().endsWith("/wand_initiate") ? 0 : (skill.id().endsWith("/staff_initiate") ? 1 : 2)));
        int page = Math.min(skillPages.getOrDefault(player.getUniqueId(), 0), (skills.size() - 1) / SKILL_SLOTS.length);
        skillPages.put(player.getUniqueId(), page);
        for (int i = page * SKILL_SLOTS.length; i < Math.min(skills.size(), (page + 1) * SKILL_SLOTS.length); ++i) {
            ProgressionService.Skill skill = skills.get(i);
            boolean unlocked = ProgressionService.has(profile, skill.id());
            int slot = SKILL_SLOTS[i % SKILL_SLOTS.length];
            inventory.setItem(slot, icon(unlocked ? Material.LIME_DYE : Material.GRAY_DYE, skill.name(), List.of(skill.description(), "Cost: " + skill.knowledge() + " Knowledge", "Requires: " + skill.mastery() + " " + skill.culture() + " Mastery", "Prerequisites: " + (skill.prerequisites().isEmpty() ? "none" : String.join(", ", skill.prerequisites())), unlocked ? "Unlocked" : "Click to unlock")));
            ForagerMenu.bind(inventory, slot, skill.id());
        }
        if (page > 0) {
            inventory.setItem(45, icon(Material.ARROW, "Previous skills", List.of()));
            ForagerMenu.bind(inventory, 45, "previous");
        }
        if ((page + 1) * SKILL_SLOTS.length < skills.size()) {
            inventory.setItem(53, icon(Material.ARROW, "More skills", List.of()));
            ForagerMenu.bind(inventory, 53, "next");
        }
        inventory.setItem(49, icon(Material.BOOK, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 49, "back");
        player.openInventory(inventory);
    }

    public void openArcane(Player player) {
        if (!campaign.has("magic_awakened")) {
            player.sendMessage(Component.text("Discover a generated FORAGER structure to awaken magic for everyone.", NamedTextColor.GRAY));
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!magic.isFocus(held)) {
            Inventory study=ForagerMenu.create(ARCANE,54); frame(study);
            study.setItem(4,icon(Material.BOOK,"1. Study your scrolls",List.of("Click a scroll below to learn it permanently.","One scroll is consumed; duplicates are not consumed.")));
            Map<String,Integer> owned=new TreeMap<>();
            for(ItemStack scroll:player.getInventory().getStorageContents()) {
                String id=items.id(scroll).orElse("");
                if(id.startsWith("scroll_") && SpellCatalog.get(id.substring(7))!=null)owned.merge(id.substring(7),scroll.getAmount(),Integer::sum);
            }
            var spells=new ArrayList<>(owned.keySet());
            int page=Math.min(studyPages.getOrDefault(player.getUniqueId(),0),Math.max(0,(spells.size()-1)/18));
            studyPages.put(player.getUniqueId(),page);
            for(int i=page*18;i<Math.min(spells.size(),(page+1)*18);i++) {
                var spell=SpellCatalog.get(spells.get(i));
                var lore=new ArrayList<>(SpellPresentation.requirements(spell));
                lore.add("Owned: "+owned.get(spell.id()));
                lore.add(profiles.get(player.getUniqueId()).spells().contains(spell.id())?"Already learned; scroll retained":"Click to learn permanently");
                int slot=27+i%18;study.setItem(slot,icon(Material.PAPER,spell.name(),lore));ForagerMenu.bind(study,slot,"study:"+spell.id());
            }
            if(page>0)study.setItem(45,icon(Material.SPECTRAL_ARROW,"Previous scrolls",List.of("Page "+page)));
            if((page+1)*18<spells.size())study.setItem(53,icon(Material.SPECTRAL_ARROW,"More scrolls",List.of("Page "+(page+2))));
            study.setItem(49,icon(Material.STICK,"2. Hold your wand or staff",List.of("Close this screen, hold a focus, then reopen.","3. Upgrade affinities with shards.","4. Equip a learned spell and right-click to cast.")));
            player.openInventory(study);return;
        }
        FocusData focusData = magic.focus(held);
        boolean staff = items.id(held).orElse("").contains("staff");
        boolean usable = magic.canUse(player, held);
        String initiateSkill = staff ? "Staff Initiate" : "Wand Initiate";
        Inventory inventory = ForagerMenu.create(ARCANE, 54);
        frame(inventory);
        inventory.setItem(4, held.clone());
        String selectedId = focusData.selectedSpell();
        SpellDefinition selected = SpellCatalog.get(selectedId);
        inventory.setItem(6, icon(selected == null ? Material.BOOK : Material.ENCHANTED_BOOK, selected == null ? "No spell selected" : "Active: " + selected.name(), List.of("Loaded: " + focusData.loadedSpells().size() + "/" + magic.capacity(player, held), usable ? "Right-click in the world to cast your active spell." : "Unlock " + initiateSkill + " first.")));
        if (!usable) {
            inventory.setItem(22, icon(Material.BARRIER, "Unlock " + initiateSkill, List.of("This focus is locked until you learn the matching skill.", "Click to open Civilization Skills.")));
        }
        int affinitySlot = 10;
        for (MagicAffinity affinity : MagicAffinity.values()) {
            int cost = focusData.nextShardCost(affinity);
            inventory.setItem(affinitySlot++, icon(Material.AMETHYST_SHARD, affinity.name() + " " + focusData.level(affinity), List.of("Next level costs " + cost + " " + affinity.id() + " shards.", usable ? "Click to contribute." : "Locked: unlock " + initiateSkill + " first.")));
            if (affinitySlot != 17) continue;
            affinitySlot = 19;
        }
        inventory.setItem(22,icon(Material.WRITABLE_BOOK,"Spell setup",List.of("1. Study scrolls: hold a scroll and open this Workbench.","2. Click an affinity shard above to raise its rank.","3. Left-click a ready spell below to equip and select.","Right-click an equipped spell to remove it.","Equipping known spells does not consume another scroll.")));
        List<String> spellIds = SpellCatalog.all().keySet().stream().filter(id -> SpellCatalog.get(id).focusType().name().equals("STAFF") == staff).sorted().toList();
        if (spellIds.isEmpty()) {
            inventory.setItem(31, icon(Material.PAPER, "No matching spells learned", List.of("Hold a matching scroll and use it near this Workbench.", "The Spellweaver offers Ember Spark for wands.")));
        }
        int page = Math.min(arcanePages.getOrDefault(player.getUniqueId(), 0), Math.max(0, (spellIds.size() - 1) / SPELL_SLOTS.length));
        arcanePages.put(player.getUniqueId(), page);
        for (int i = page * SPELL_SLOTS.length; i < Math.min(spellIds.size(), (page + 1) * SPELL_SLOTS.length); ++i) {
            String spellId = spellIds.get(i);
            SpellDefinition spell = SpellCatalog.get(spellId);
            boolean equipped = focusData.loadedSpells().contains(spellId);
            ForagerMenu.bind(inventory, SPELL_SLOTS[i % SPELL_SLOTS.length], spellId);
            boolean learned=profiles.get(player.getUniqueId()).spells().contains(spellId);
            String missing=SpellPresentation.missing(focusData,spell);
            var details=new ArrayList<>(SpellPresentation.requirements(spell));
            details.add(0,SpellCatalog.summary(spellId));
            details.add(!learned?"Not learned: study its scroll first.":!missing.isEmpty()?"Missing ranks: "+missing:equipped?"Left-click: select. Right-click: remove.":"Ready: click to equip and select.");
            inventory.setItem(SPELL_SLOTS[i % SPELL_SLOTS.length], icon(!learned?Material.PAPER:!missing.isEmpty()?Material.BARRIER:equipped?Material.ENCHANTED_BOOK:Material.BOOK, spell.name() + (spellId.equals(selectedId) ? " (Active)" : equipped?" (Equipped)":""), details));
        }
        if (page > 0) {
            inventory.setItem(45, icon(Material.SPECTRAL_ARROW, "Previous spells", List.of("Page " + page + ".")));
        }
        if ((page + 1) * SPELL_SLOTS.length < spellIds.size()) {
            inventory.setItem(53, icon(Material.SPECTRAL_ARROW, "More spells", List.of("Page " + (page + 2) + ".")));
        }
        inventory.setItem(49, icon(Material.ARROW, "Back to Chapter", List.of("Return to the Chapter I overview.")));
        player.openInventory(inventory);
    }

    public void changeArcanePage(Player player, int delta) {
        var pages=magic.isFocus(player.getInventory().getItemInMainHand())?arcanePages:studyPages;
        pages.merge(player.getUniqueId(), delta, (current, change) -> Math.max(0, current + change));
        openArcane(player);
    }

    public void openForge(Player player) {
        Inventory inventory = ForagerMenu.create(FORGE, 27);
        frame(inventory);
        inventory.setItem(4, icon(Material.BOOK, "Your Forge upgrade", List.of("Hold FORAGER gear in your main hand.", "Early option: Flame Wand, then click Spell Power.", "Artisan Points: " + profiles.get(player.getUniqueId()).artisanPoints())));
        inventory.setItem(10, icon(Material.ANVIL, "Damage Rank", List.of("FORAGER weapons", "+0.75 melee damage per rank", "Ranks 1/2/3: 0/2/3 Artisan Points", "Forge mastery: 0/10/25", "Requires a Honed Runic Edge each time")));
        inventory.setItem(11, icon(Material.SHIELD, "Defense Rank", List.of("FORAGER armor", "4% damage reduction per rank", "2 Artisan Points")));
        inventory.setItem(12, icon(Material.BLAZE_POWDER, "Spell Power Rank", List.of("Focuses, Robes, and Hoods", "+5% spell damage/healing per rank", "Current held rank: " + plugin.equipment().statRank(player.getInventory().getItemInMainHand(), "spell_power"), "2 Artisan Points")));
        inventory.setItem(13, icon(Material.LAPIS_LAZULI, "Mana Efficiency Rank", List.of("Focuses, Robes, and Hoods", "-3% mana cost per rank", "2 Artisan Points")));
        inventory.setItem(14, icon(Material.ENDER_EYE, "Radius Rank", List.of("Focuses, Robes, and Hoods", "+0.5 block area per rank", "2 Artisan Points")));
        inventory.setItem(15, icon(Material.CLOCK, "Duration Rank", List.of("Focuses, Robes, and Hoods", "+5% effect duration per rank", "2 Artisan Points")));
        inventory.setItem(16, icon(Material.BOOKSHELF, "Capacity Rank", List.of("Wands and Staffs", "+1 loaded spell per rank", "2 Artisan Points")));
        inventory.setItem(22, icon(Material.ENCHANTED_BOOK, "Custom Enchantments", List.of("Apply found enchantment books by sneak-right-clicking with the target in your offhand.")));
        inventory.setItem(18, icon(Material.ARROW, "Back to Chapter", List.of("Return to the Chapter I overview.")));
        player.openInventory(inventory);
    }

    public ItemStack icon(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.customName(Component.text(name, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore.stream().filter(line -> line != null && !line.isBlank()).map(line -> Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList());
        stack.setItemMeta(meta);
        return stack;
    }
}
