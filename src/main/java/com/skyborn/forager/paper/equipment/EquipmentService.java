package com.skyborn.forager.paper.equipment;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.item.ForagerItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.format.TextDecoration;

public final class EquipmentService implements Listener {
    private final Map<java.util.UUID,Long> solarReady=new LinkedHashMap<>();
    private final Keys keys;
    private final ForagerItems items;
    private final ProfileRepository profiles;
    private final Map<java.util.UUID, Integer> combo = new LinkedHashMap<>();
    private final Map<java.util.UUID, Long> comboExpiry = new LinkedHashMap<>();
    private final java.util.Set<java.util.UUID> procGuard = new java.util.HashSet<>();

    public EquipmentService(Keys keys, ForagerItems items, ProfileRepository profiles) { this.keys = keys; this.items = items; this.profiles = profiles; }

    public boolean upgradeHeld(Player player, String stat) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        String id = items.id(stack).orElse("");
        boolean weapon = id.contains("blade") || id.equals("aurelian_sunrise") || id.equals("obsidian_messenger");
        boolean armor = id.equals("arcane_robe") || id.equals("arcane_hood") || id.equals("arcane_leggings") || id.equals("aurelian_fieldplate");
        boolean focus = id.endsWith("_wand") || id.endsWith("_staff") || id.equals("staff_of_the_pact_keeper");
        boolean magicGear = focus || id.equals("arcane_robe") || id.equals("arcane_hood") || id.equals("arcane_leggings");
        boolean magicStat = java.util.Set.of("spell_power", "mana_efficiency", "radius", "duration", "capacity").contains(stat);
        if (!(weapon || armor || focus) || (stat.equals("damage") && !weapon) || (stat.equals("defense") && !armor) || (magicStat && !magicGear) || (stat.equals("capacity") && !focus) || (!stat.equals("damage") && !stat.equals("defense") && !magicStat)) {
            player.sendMessage(Component.text("Hold upgradeable FORAGER equipment.", NamedTextColor.RED)); return false;
        }
        var meta = stack.getItemMeta();
        Map<String, Integer> values = decode(meta.getPersistentDataContainer().get(keys.equipmentStats, PersistentDataType.STRING));
        if (values.getOrDefault(stat, 0) >= (stat.equals("damage") ? 3 : 5)) { player.sendMessage(Component.text("That equipment stat is already at its maximum rank.", NamedTextColor.GRAY)); return false; }
        var profile = profiles.get(player.getUniqueId());
        int nextRank=values.getOrDefault(stat,0)+1;
        int requiredMastery=stat.equals("damage") ? new int[]{0,0,10,25}[nextRank] : 0;
        if (profile.mastery().getOrDefault("forge",0)<requiredMastery) { player.sendMessage(Component.text("Requires "+requiredMastery+" Forge mastery.",NamedTextColor.RED)); return false; }
        int artisanCost = stat.equals("damage") ? new int[]{0,0,2,3}[nextRank] : 2;
        if (profile.skills().contains("forge:careful_hands")) artisanCost=Math.max(0,artisanCost-1);
        if (!profile.spendArtisan(artisanCost)) { player.sendMessage(Component.text("Requires " + artisanCost + " Artisan Point" + (artisanCost == 1 ? "" : "s") + ".", NamedTextColor.RED)); return false; }
        if (stat.equals("damage") && items.count(player.getInventory(), "honed_runic_edge") < 1) { profile.grantArtisanPoints(artisanCost); player.sendMessage(Component.text("Requires one Honed Runic Edge.", NamedTextColor.RED)); return false; }
        if (stat.equals("damage")) items.consume(player.getInventory(), "honed_runic_edge", 1);
        values.put(stat, Math.min(5, values.getOrDefault(stat, 0) + 1));
        int revision = meta.getPersistentDataContainer().getOrDefault(keys.itemRevision, PersistentDataType.INTEGER, 0) + 1;
        meta.getPersistentDataContainer().set(keys.itemRevision, PersistentDataType.INTEGER, revision);
        meta.getPersistentDataContainer().set(keys.equipmentStats, PersistentDataType.STRING, encode(values));
        var lore = meta.lore() == null ? new java.util.ArrayList<Component>() : new java.util.ArrayList<>(meta.lore());
        lore.add(Component.text(stat + " rank " + values.get(stat) + " | revision " + revision, NamedTextColor.AQUA));
        meta.lore(lore);
        stack.setItemMeta(meta);
        profiles.save(profile);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 1.2f);
        return true;
    }

    public void setEnchantment(ItemStack stack, String enchantment, int level) {
        var meta = stack.getItemMeta();
        Map<String, Integer> values = decode(meta.getPersistentDataContainer().get(keys.enchantments, PersistentDataType.STRING));
        values.put(enchantment, level);
        meta.getPersistentDataContainer().set(keys.enchantments, PersistentDataType.STRING, encode(values));
        meta.setEnchantmentGlintOverride(true);
        stack.setItemMeta(meta);
    }

    public int enchantment(ItemStack stack, String enchantment) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        int stored = decode(stack.getItemMeta().getPersistentDataContainer().get(keys.enchantments, PersistentDataType.STRING)).getOrDefault(enchantment, 0);
        int registered = stack.getEnchantments().entrySet().stream().filter(entry -> entry.getKey().getKey().getNamespace().equals("forager") && entry.getKey().getKey().getKey().equals(enchantment)).mapToInt(Map.Entry::getValue).max().orElse(0);
        return Math.max(stored, registered);
    }

    public ItemStack enchantmentBook(String enchantment, int level) {
        var book = new ItemStack(Material.ENCHANTED_BOOK);
        var meta = book.getItemMeta();
        meta.customName(Component.text(title(enchantment) + " " + roman(level), NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false));
        meta.lore(java.util.List.of(
                Component.text("Sneak-right-click with this book", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("and the target item in your offhand.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        meta.getPersistentDataContainer().set(keys.enchantments, PersistentDataType.STRING, enchantment + "=" + level);
        book.setItemMeta(meta);
        return book;
    }

    public boolean isEnchantmentBook(ItemStack stack) {
        return stack != null && stack.getType() == Material.ENCHANTED_BOOK && stack.hasItemMeta()
                && stack.getItemMeta().getPersistentDataContainer().has(keys.enchantments, PersistentDataType.STRING);
    }

    public boolean applyBook(Player player, ItemStack book, ItemStack target) {
        if (!isEnchantmentBook(book) || target == null || target.getType().isAir()) return false;
        Map<String, Integer> additions = decode(book.getItemMeta().getPersistentDataContainer().get(keys.enchantments, PersistentDataType.STRING));
        if (additions.isEmpty()) return false;
        String enchantment = additions.keySet().iterator().next();
        int level = additions.get(enchantment);
        boolean valid = switch (enchantment) {
            case "combo" -> target.getType().name().endsWith("SWORD") || items.id(target).map(id -> id.contains("blade") || id.equals("aurelian_sunrise") || id.equals("obsidian_messenger")).orElse(false);
            case "charging_leap" -> target.getType().name().endsWith("BOOTS");
            case "potency", "conservation", "quickcasting", "expansion", "channeling" -> items.id(target).map(id -> id.endsWith("_wand") || id.endsWith("_staff") || id.equals("staff_of_the_pact_keeper")).orElse(false);
            case "reservoir", "warding", "lingering" -> items.id(target).map(id -> id.equals("arcane_robe") || id.equals("arcane_hood") || id.equals("arcane_leggings")).orElse(false);
            case "soul_bound" -> true;
            default -> false;
        };
        if (!valid) { player.sendMessage(Component.text("That enchantment cannot be applied to this item.", NamedTextColor.RED)); return false; }
        if (enchantment.equals("soul_bound")) {
            var meta = target.getItemMeta(); meta.getPersistentDataContainer().set(keys.soulbound, PersistentDataType.BYTE, (byte) 1); meta.setEnchantmentGlintOverride(true); target.setItemMeta(meta);
        } else setEnchantment(target, enchantment, level);
        book.setAmount(book.getAmount() - 1);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1, 1.15f);
        player.sendMessage(Component.text("Applied " + title(enchantment) + " " + roman(level) + ".", NamedTextColor.LIGHT_PURPLE));
        return true;
    }

    public void onHit(Player player, LivingEntity target, ItemStack weapon) {
        if (!procGuard.add(player.getUniqueId())) return;
        try {
        if (weapon.hasItemMeta() && weapon.getItemMeta().getPersistentDataContainer().has(new org.bukkit.NamespacedKey("forager","solar_core"),PersistentDataType.BYTE)
                && isUndead(target) && solarReady.getOrDefault(player.getUniqueId(),0L)<=System.currentTimeMillis() && Math.random()<0.1) {
            solarReady.put(player.getUniqueId(),System.currentTimeMillis()+2000); target.damage(2,player);
        }
        int comboLevel = enchantment(weapon, "combo");
        if (comboLevel > 0) {
            long now = System.currentTimeMillis();
            int chain = comboExpiry.getOrDefault(player.getUniqueId(), 0L) < now ? 1 : Math.min(comboLevel + 1, combo.getOrDefault(player.getUniqueId(), 0) + 1);
            combo.put(player.getUniqueId(), chain);
            comboExpiry.put(player.getUniqueId(), now + Math.max(350, 1050 - chain * 160L));
            int duration = Math.max(12, 42 - chain * 6);
            player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, duration, Math.max(0, chain - 1), true, false, true));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration, Math.max(0, chain - 1), true, false, true));
            player.sendActionBar(Component.text("Combo " + chain + "/" + (comboLevel + 1), NamedTextColor.GOLD));
        }
        String id = items.id(weapon).orElse("");
        var random = ThreadLocalRandom.current();
        if (id.equals("sentinel_blade")) {
            player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 1.2));
            if (random.nextDouble() < 0.04) { target.damage(8, player); target.setVelocity(player.getLocation().getDirection().multiply(3.2).setY(0.7)); target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, target.getLocation(), 40); }
        } else if (id.equals("aurelian_sunrise") && random.nextDouble() < 0.06) {
            for (LivingEntity entity : player.getWorld().getNearbyEntitiesByType(LivingEntity.class, target.getLocation(), 6)) if (isUndead(entity)) entity.damage(4, player);
        } else if (id.equals("obsidian_messenger") && random.nextDouble() < 0.12) target.damage(4, player);
        } finally { procGuard.remove(player.getUniqueId()); }
    }

    public void modifyOutgoing(EntityDamageByEntityEvent event, Player player, LivingEntity target, ItemStack weapon) {
        if (procGuard.contains(player.getUniqueId())) return;
        double damage = event.getDamage();
        String id = items.id(weapon).orElse("");
        if (id.equals("sentinel_blade")) damage = Math.max(damage, 8);
        if (id.equals("obsidian_messenger")) damage = Math.max(damage, 11);
        if (id.equals("aurelian_sunrise") && isUndead(target)) damage += 15;
        damage += statRank(weapon, "damage") * 0.75;
        if (com.skyborn.forager.paper.progression.ProgressionService.has(profiles.get(player.getUniqueId()),"aurelian","legion_training") && heavyArmorPieces(player) >= 3) damage *= 1.05;
        event.setDamage(damage);
    }

    @EventHandler(ignoreCancelled = true)
    public void onIncomingDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        int defense = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) defense += statRank(armor, "defense");
        if (defense > 0) event.setDamage(event.getDamage() * Math.max(0.70, 1.0 - defense * 0.04));
    }

    public void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            int reservoir = 0;
            int warding = 0;
            for (ItemStack armor : player.getInventory().getArmorContents()) { reservoir += enchantment(armor, "reservoir"); warding += enchantment(armor, "warding"); }
            var profile = profiles.get(player.getUniqueId());
            profile.maximumMana(100 + reservoir * 15 + (profile.skills().contains("arcanum:resonant_mind") ? 10 : 0)
                    + (com.skyborn.forager.paper.progression.ProgressionService.has(profile,"arcanum","deep_reservoir") ? 20 : 0)
                    + (com.skyborn.forager.paper.progression.ProgressionService.has(profile,"arcanum","overchannel") ? 10 : 0));
            if (warding > 0) player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 40, Math.min(1, warding - 1), true, false, true));
            if (profile.skills().contains("tideborn:sure_footing") && player.isInWater()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 40, 0, true, false, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 40, 0, true, false, true));
            }
            String id = items.id(player.getInventory().getItemInMainHand()).orElse("");
            if (id.equals("sentinel_blade")) player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, true, false, true));
            if (id.equals("aurelian_sunrise")) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 60, 0, true, false, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 240, 0, true, false, true));
                if (player.getTicksLived() % 100 == 0) for (Player ally : player.getWorld().getNearbyEntitiesByType(Player.class, player.getLocation(), 4)) ally.setHealth(Math.min(ally.getMaxHealth(), ally.getHealth() + 1));
            }
            for (ItemStack armor : player.getInventory().getArmorContents()) {
                if (armor == null || !(armor.getItemMeta() instanceof ArmorMeta meta) || !meta.hasTrim()) continue;
                String material = org.bukkit.Registry.TRIM_MATERIAL.getKey(meta.getTrim().getMaterial()).getKey();
                switch (material) {
                    case "flame", "strike" -> player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 40, 0, true, false, true));
                    case "frost", "defense" -> player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 40, 0, true, false, true));
                    case "wind" -> player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, true, false, true));
                    case "light" -> player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 40, 0, true, false, true));
                    case "blast" -> player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 40, 0, true, false, true));
                    case "darkness" -> player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 240, 0, true, false, true));
                    default -> { }
                }
            }
        }
    }

    private boolean isUndead(LivingEntity entity) {
        String name = entity.getType().name();
        return name.contains("ZOMBIE") || name.contains("SKELETON") || name.contains("WITHER") || name.equals("DROWNED") || name.equals("HUSK") || name.equals("PHANTOM");
    }

    public int statRank(ItemStack stack, String stat) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        return decode(stack.getItemMeta().getPersistentDataContainer().get(keys.equipmentStats, PersistentDataType.STRING)).getOrDefault(stat, 0);
    }

    private int heavyArmorPieces(Player player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getArmorContents()) {
            if (stack == null) continue;
            String type = stack.getType().name();
            if (type.startsWith("IRON_") || type.startsWith("GOLDEN_") || type.startsWith("DIAMOND_") || type.startsWith("NETHERITE_") || items.is(stack, "aurelian_fieldplate")) count++;
        }
        return count;
    }

    private Map<String, Integer> decode(String data) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (data == null || data.isBlank()) return result;
        for (String entry : data.split(",")) { String[] pair = entry.split("=", 2); if (pair.length == 2) try { result.put(pair[0], Integer.parseInt(pair[1])); } catch (NumberFormatException ignored) { } }
        return result;
    }
    private String encode(Map<String, Integer> values) { return values.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue()).collect(java.util.stream.Collectors.joining(",")); }
    private String title(String value) { return java.util.Arrays.stream(value.split("_")).map(part -> Character.toUpperCase(part.charAt(0)) + part.substring(1)).collect(java.util.stream.Collectors.joining(" ")); }
    private String roman(int value) { return switch (value) { case 2 -> "II"; case 3 -> "III"; default -> "I"; }; }
}
