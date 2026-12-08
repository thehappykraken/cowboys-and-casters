package com.skyborn.forager.paper.item;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.magic.FocusData;
import com.skyborn.forager.paper.magic.MagicAffinity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Color;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;
import java.util.Collections;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Registry;

public final class ForagerItems {
    private final Plugin plugin;
    private final Keys keys;
    private final Set<String> knownModels = new HashSet<>();

    public ForagerItems(Plugin plugin, Keys keys) {
        this.plugin = plugin;
        this.keys = keys;
        try (var stream = plugin.getResource("paper-item-index.txt")) {
            if (stream == null) throw new IllegalStateException("paper-item-index.txt is missing");
            new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).lines().map(String::trim).filter(line -> !line.isBlank() && !line.startsWith("#")).forEach(knownModels::add);
        } catch (java.io.IOException exception) { throw new IllegalStateException("Could not load item model index", exception); }
    }

    public ItemStack create(String rawId) { return create(rawId, 1); }

    public ItemStack create(String rawId, int amount) {
        String id = normalize(rawId);
        if (!hasModel(id)) throw new IllegalArgumentException("Unknown FORAGER item: " + rawId);
        var stack = new ItemStack(carrier(id), Math.min(maxStack(id),Math.max(1, amount)));
        var meta = stack.getItemMeta();
        meta.customName(Component.text(displayName(id), rarityColor(id)).decoration(TextDecoration.ITALIC, false));
        meta.setItemModel(new NamespacedKey("forager", id));
        meta.getPersistentDataContainer().set(keys.itemId, PersistentDataType.STRING, id);
        meta.getPersistentDataContainer().set(keys.itemRevision, PersistentDataType.INTEGER, id.equals("evertorch") ? 64 : (id.startsWith("arcane_") || id.startsWith("scroll_")) ? 8 : 0);
        var description = new java.util.ArrayList<>(lore(id));
        if(id.startsWith("scroll_")) {
            var spell=com.skyborn.forager.paper.magic.SpellCatalog.get(id.substring(7));
            if(spell!=null)for(String line:com.skyborn.forager.paper.magic.SpellPresentation.requirements(spell))description.add(Component.text(line,NamedTextColor.GRAY).decoration(TextDecoration.ITALIC,false));
        }
        meta.lore(description);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.setMaxStackSize(maxStack(id));
        if (id.endsWith("_wand") || id.endsWith("_staff")) {
            String affinityId = id.substring(0, id.lastIndexOf('_'));
            try {
                var focus = new FocusData();
                focus.improve(MagicAffinity.parse(affinityId));
                meta.getPersistentDataContainer().set(keys.focusData, PersistentDataType.STRING, focus.encode());
            } catch (IllegalArgumentException ignored) {
                // Unique focuses without an affinity prefix start unaligned.
            }
        }
        if (id.equals("arcane_hood") || id.equals("arcane_robe") || id.equals("arcane_leggings") || id.equals("aurelian_fieldplate")) {
            var equippable = meta.getEquippable();
            equippable.setSlot(id.equals("arcane_hood") ? EquipmentSlot.HEAD : id.equals("arcane_leggings") ? EquipmentSlot.LEGS : EquipmentSlot.CHEST);
            equippable.setModel(new NamespacedKey("forager", id.equals("aurelian_fieldplate") ? "aurelian" : "arcane_robes"));
            meta.setEquippable(equippable);
            if (meta instanceof LeatherArmorMeta leather) leather.setColor(id.equals("aurelian_fieldplate") ? Color.fromRGB(176, 116, 34) : Color.fromRGB(92, 45, 145));
        }
        if (id.equals("cowboy_hat")) {
            // An equippable non-armor item uses the native head item renderer, not an armor texture layer.
            var equippable = meta.getEquippable();
            equippable.setSlot(EquipmentSlot.HEAD);
            equippable.setModel(null);
            equippable.setAllowedEntities(org.bukkit.entity.EntityType.PLAYER);
            equippable.setSwappable(true);
            equippable.setDamageOnHurt(false);
            equippable.setEquipSound(org.bukkit.Sound.ITEM_ARMOR_EQUIP_LEATHER);
            meta.setEquippable(equippable);
        }
        stack.setItemMeta(meta);
        if (id.endsWith("_shard")) {
            String affinity = id.substring(0, id.length() - "_shard".length());
            var trimMaterial = Registry.TRIM_MATERIAL.get(new NamespacedKey("forager", affinity));
            if (trimMaterial != null) stack.setData(DataComponentTypes.PROVIDES_TRIM_MATERIAL, trimMaterial);
        }
        if(id.endsWith("_pick")) {
            int efficiency=(id.equals("surveyor_pick") || id.equals("mine_found_pick"))?2:id.equals("excavator_pick")?3:id.equals("ancient_forge_pick")?5:4;
            stack.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.EFFICIENCY,efficiency);
            stack.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING,id.equals("mine_found_pick")?1:id.equals("surveyor_pick")?2:3);
            if(id.equals("delver_pick"))stack.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.FORTUNE,2);
            if(id.equals("delver_silk_pick"))stack.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH,1);
            if(id.equals("ancient_forge_pick"))stack.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.MENDING,1);
        }
        return stack;
    }

    public Optional<String> id(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasItemMeta()) return Optional.empty();
        var pdc = stack.getItemMeta().getPersistentDataContainer();
        String raw = pdc.get(keys.itemId, PersistentDataType.STRING);
        if (raw == null) raw = pdc.get(new NamespacedKey("forager", "item_id"), PersistentDataType.STRING);
        if (raw == null) return Optional.empty();
        String value = normalize(raw);
        return knownModels.contains(value) ? Optional.of(value) : Optional.empty();
    }

    public ItemStack normalizeLoot(ItemStack stack) {
        String id = id(stack).orElse("");
        if (id.isEmpty()) return stack;
        var meta = stack.getItemMeta();
        if(id.startsWith("scroll_") && meta.getPersistentDataContainer().getOrDefault(keys.itemRevision,PersistentDataType.INTEGER,0)<8) {
            meta.lore(create(id).getItemMeta().lore());meta.getPersistentDataContainer().set(keys.itemRevision,PersistentDataType.INTEGER,8);stack.setItemMeta(meta);return stack;
        }
        // Targeted component migration preserves names, damage, dyes, trims, enchantments and PDC.
        if(java.util.Set.of("arcane_hood","arcane_robe","arcane_leggings").contains(id) && meta.getPersistentDataContainer().getOrDefault(keys.itemRevision,PersistentDataType.INTEGER,0)<8) {
            meta.setEquippable(create(id).getItemMeta().getEquippable());
            meta.getPersistentDataContainer().set(keys.itemRevision,PersistentDataType.INTEGER,8);
            stack.setItemMeta(meta); return stack;
        }
        // Canonical runtime items may contain upgrades, charge counts or focus state.
        if (meta.getPersistentDataContainer().has(keys.itemId, PersistentDataType.STRING)) return stack;
        ItemStack normalized = create(id, stack.getAmount());
        var target = normalized.getItemMeta();
        meta.getPersistentDataContainer().copyTo(target.getPersistentDataContainer(), false);
        target.getPersistentDataContainer().remove(new NamespacedKey("forager","item_id"));
        target.getPersistentDataContainer().remove(new NamespacedKey("forager","item_revision"));
        for (var enchantment : meta.getEnchants().entrySet()) target.addEnchant(enchantment.getKey(), enchantment.getValue(), true);
        if (meta instanceof org.bukkit.inventory.meta.Damageable oldDamage && target instanceof org.bukkit.inventory.meta.Damageable damage)
            damage.setDamage(oldDamage.getDamage());
        normalized.setItemMeta(target);
        return normalized;
    }

    public boolean is(ItemStack stack, String id) { return id(stack).map(normalize(id)::equals).orElse(false); }

    public boolean consume(org.bukkit.inventory.PlayerInventory inventory, String id, int amount) {
        if (amount < 0 || count(inventory, id) < amount) return false;
        int remaining = amount;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (remaining <= 0) break;
            if (!is(stack, id)) continue;
            int take = Math.min(remaining, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            remaining -= take;
        }
        return remaining == 0;
    }

    public int count(org.bukkit.inventory.PlayerInventory inventory, String id) {
        return Arrays.stream(inventory.getStorageContents()).filter(stack -> is(stack, id)).mapToInt(ItemStack::getAmount).sum();
    }

    public boolean hasModel(String id) {
        return knownModels.contains(normalize(id));
    }

    public Set<String> knownIds() {
        return Collections.unmodifiableSet(knownModels);
    }

    private String normalize(String value) {
        String id = value.toLowerCase(Locale.ROOT).trim();
        return id.startsWith("forager:") ? id.substring("forager:".length()) : id;
    }

    private Material carrier(String id) {
        if((id.equals("surveyor_pick") || id.equals("mine_found_pick")))return Material.IRON_PICKAXE;
        if(id.equals("ancient_forge_pick"))return Material.NETHERITE_PICKAXE;
        if(id.equals("excavator_pick")||id.equals("delver_pick")||id.equals("delver_silk_pick"))return Material.DIAMOND_PICKAXE;
        if(id.equals("arcane_leggings"))return Material.LEATHER_LEGGINGS;
        if (id.endsWith("_wand")) return Material.BLAZE_ROD;
        if (id.endsWith("_staff") || id.equals("staff_of_the_pact_keeper")) return Material.STICK;
        if (id.equals("flame_shard")) return Material.REDSTONE;
        if (id.equals("frost_shard")) return Material.PRISMARINE_CRYSTALS;
        if (id.equals("wind_shard")) return Material.EMERALD;
        if (id.equals("light_shard")) return Material.GLOWSTONE_DUST;
        if (id.equals("defense_shard")) return Material.LAPIS_LAZULI;
        if (id.equals("blast_shard")) return Material.BLAZE_POWDER;
        if (id.equals("strike_shard")) return Material.AMETHYST_SHARD;
        if (id.equals("darkness_shard")) return Material.ECHO_SHARD;
        if (id.endsWith("_shard") || id.equals("relic_shard") || id.equals("sentinel_shard")) return Material.AMETHYST_SHARD;
        if (id.endsWith("_orb")) return Material.ENDER_EYE;
        if (id.startsWith("scroll_") || id.equals("spell_scroll") || id.endsWith("_survey")) return Material.PAPER;
        if (id.contains("trim_template")) return Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE;
        if (id.contains("blade")) return Material.DIAMOND_SWORD;
        if (id.equals("obsidian_messenger")) return Material.MACE;
        if (id.equals("aurelian_sunrise")) return Material.MACE;
        if (id.equals("arcane_hood")) return Material.LEATHER_HELMET;
        if (id.equals("arcane_robe")) return Material.LEATHER_CHESTPLATE;
        if (id.equals("aurelian_fieldplate")) return Material.IRON_CHESTPLATE;
        if (id.contains("workbench") || id.contains("forge") || id.contains("ledger") || id.contains("plinth") || id.contains("beacon")) return Material.BRICK;
        if (id.contains("wagon") || id.contains("doors") || id.contains("crate")) return Material.CHEST;
        if (id.contains("evertorch")) return Material.TORCH;
        if (id.contains("bell")) return Material.BELL;
        if (id.contains("harness")) return Material.SADDLE;
        if (id.contains("fabric")) return Material.PURPLE_WOOL;
        return Material.PAPER;
    }

    private int maxStack(String id) {
        if (id.equals("cowboy_hat")) return 1;
        if (id.endsWith("_pick")) return 1;
        if (id.endsWith("_wand") || id.endsWith("_staff") || id.contains("blade") || id.equals("obsidian_messenger") || id.equals("aurelian_sunrise")) return 1;
        if (id.equals("arcane_hood") || id.equals("arcane_robe") || id.equals("arcane_leggings") || id.equals("aurelian_fieldplate") || id.contains("wagon") || id.contains("doors")) return 1;
        return 64;
    }

    private NamedTextColor rarityColor(String id) {
        if (id.contains("sentinel") || id.equals("aurelian_sunrise") || id.equals("obsidian_messenger") || id.equals("staff_of_the_pact_keeper")) return NamedTextColor.GOLD;
        if (id.contains("staff") || id.contains("wand") || id.startsWith("scroll_") || id.contains("deepvault")) return NamedTextColor.LIGHT_PURPLE;
        return NamedTextColor.YELLOW;
    }

    private List<Component> lore(String id) {
        var lore = new ArrayList<Component>();
        String line = switch (id) {
            case "relic_shard" -> "A fragment of history, warm with forgotten purpose.";
            case "deepvault_sigil" -> "One of six keys required to awaken the breach.";
            case "sentinel_shard" -> "A choice of four legendary relics waits within.";
            case "freight_wagon" -> "Carries passengers and 108 inventory slots.";
            case "cowboy_hat" -> "Frontier headwear. Wear in the helmet slot; cosmetic only.";
            case "horse_harness" -> "Use near a wagon, then select a horse.";
            case "evertorch" -> "Held light in either hand. Right-click blocks to place torches (64 charges).";
            case "arcane_robe", "arcane_hood", "arcane_leggings" -> "Purple and gold spellweaver attire. Fixed color for now; accepts armor trims.";
            case "sentinel_blade" -> "Speed, lifesteal, and a chance to Thunderstrike.";
            case "aurelian_sunrise" -> "A radiant morningstar that shelters nearby allies.";
            case "staff_of_the_pact_keeper" -> "Spells cost 25% less mana.";
            case "obsidian_messenger" -> "A returning hammer that may call lightning.";
            default -> id.startsWith("scroll_") ? "Study this scroll at an Arcane Workbench." : "FORAGER: The Lost Ages";
        };
        lore.add(Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        if (id.endsWith("_wand") || id.endsWith("_staff")) {
            lore.add(Component.text("Right-click to cast. Configure spells at an Arcane Workbench.", NamedTextColor.DARK_PURPLE).decoration(TextDecoration.ITALIC, false));
        }
        return lore;
    }

    private String displayName(String id) {
        if (id.startsWith("scroll_")) return "Scroll of " + title(id.substring(7));
        return title(id);
    }

    private String title(String value) {
        var result = new StringBuilder();
        for (String part : value.split("_")) {
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.toString();
    }
}
