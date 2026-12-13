package com.skyborn.forager.paper.progression;

import com.skyborn.forager.paper.data.PlayerProfile;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import java.util.Arrays;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.concurrent.ThreadLocalRandom;

/** Server-side effects for the fifteen non-magic civilization skills. */
public final class PassiveSkillService implements Listener {
    private final ForagerPaperPlugin plugin;
    private final ProfileRepository profiles;
    public PassiveSkillService(ForagerPaperPlugin plugin, ProfileRepository profiles) { this.plugin = plugin; this.profiles = profiles; }
    private boolean has(PlayerProfile profile, String culture, String node) { return ProgressionService.has(profile, culture, node); }

    public void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            var profile = profiles.get(player.getUniqueId());
            var hand = player.getInventory().getItemInMainHand();
            boolean sky = player.getWorld().getHighestBlockYAt(player.getLocation()) <= player.getLocation().getBlockY();
            boolean heavy = Arrays.stream(player.getInventory().getArmorContents()).filter(this::heavy).count() >= 3;
            double speed = (has(profile, "tideborn", "fleetfoot") ? 0.03 : 0)
                    + (has(profile, "verdant", "trailborn") && sky ? 0.05 : 0)
                    + (has(profile, "tideborn", "wayfinder") && (player.isInWater() || sky && player.getWorld().hasStorm()) ? 0.10 : 0);
            modifier(player, Attribute.MOVEMENT_SPEED, "skill_speed", speed, AttributeModifier.Operation.ADD_SCALAR);
            modifier(player, Attribute.ARMOR, "skill_shield", has(profile, "aurelian", "shield_discipline")
                    && (player.getInventory().getItemInOffHand().getType() == Material.SHIELD || hand.getType() == Material.SHIELD) ? 1 : 0,
                    AttributeModifier.Operation.ADD_NUMBER);
            modifier(player, Attribute.KNOCKBACK_RESISTANCE, "skill_hold", has(profile, "aurelian", "hold_the_line") && player.isSneaking() && heavy ? 0.15 : 0,
                    AttributeModifier.Operation.ADD_NUMBER);
            if (has(profile, "forge", "metallurgy") && hand.getType().name().endsWith("_PICKAXE"))
                player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 45, 0, true, false, true));
            if (has(profile, "arcanum", "arcane_sensitivity") && enchanted(hand))
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 240, 0, true, false, true));
            if (has(profile, "tideborn", "mariner") && player.isInWater())
                player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 80, 0, true, false, true));
            if (has(profile, "veiled", "nimble_step") && !player.isOnGround() && player.getVelocity().getY() < -0.5)
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false, true));
        }
    }

    private boolean enchanted(ItemStack item) {
        return item!=null && (!item.getEnchantments().isEmpty() || item.hasItemMeta() &&
                (item.getItemMeta().getPersistentDataContainer().has(plugin.keys().enchantments) || item.getItemMeta().getPersistentDataContainer().has(plugin.keys().soulbound)));
    }
    private boolean heavy(ItemStack armor) {
        if (armor == null) return false;
        String name = armor.getType().name();
        return name.startsWith("IRON_") || name.startsWith("DIAMOND_") || name.startsWith("NETHERITE_")
                || name.startsWith("GOLDEN_") || plugin.items().is(armor,"aurelian_fieldplate");
    }

    private void modifier(Player player, Attribute attribute, String key, double amount, AttributeModifier.Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance == null) return;
        var name = new NamespacedKey(plugin, key);
        var old = instance.getModifier(name);
        if (old != null && old.getAmount() == amount) return;
        if (old != null) instance.removeModifier(old);
        if (amount > 0) instance.addTransientModifier(new AttributeModifier(name, amount, operation));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent event) {
        Player player = event.getDamager() instanceof Player p ? p :
                event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player p ? p : null;
        if (plugin.magic().isSpellDamage()) return;
        if (player == null || !(event.getEntity() instanceof LivingEntity target)) return;
        var profile = profiles.get(player.getUniqueId());
        boolean ranged = !(event.getDamager() instanceof Player);
        double multiplier = 1;
        if (ranged && has(profile, "verdant", "hunter")) multiplier *= 1.10;
        if (!ranged && has(profile, "arcanum", "resonance") && enchanted(player.getInventory().getItemInMainHand())) multiplier *= 1.10;
        if (has(profile, "veiled", "opportunist") && target.getHealth() < target.getMaxHealth() * 0.4) multiplier *= 1.15;
        if (!ranged && player.isSneaking() && has(profile, "veiled", "ambush")) multiplier *= 1.20;
        if (multiplier != 1) event.setDamage(event.getDamage() * multiplier);
    }

    @EventHandler(ignoreCancelled = true)
    public void wear(PlayerItemDamageEvent event) {
        if ((event.getItem().equals(event.getPlayer().getInventory().getItemInMainHand()) || event.getItem().equals(event.getPlayer().getInventory().getItemInOffHand())) && has(profiles.get(event.getPlayer().getUniqueId()), "forge", "tempering") && ThreadLocalRandom.current().nextDouble() < 0.2)
            event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void harvest(BlockBreakEvent event) {
        var profile = profiles.get(event.getPlayer().getUniqueId());
        String type = event.getBlock().getType().name();
        var world = event.getBlock().getWorld();
        if (type.endsWith("_LEAVES") || type.equals("WHEAT") || type.equals("CARROTS")
                || type.equals("POTATOES") || type.equals("BEETROOTS") || type.equals("MELON") || type.equals("PUMPKIN"))
            plugin.progression().discover(event.getPlayer(), "chapter1:verdant_harvest_" + type, "verdant", 1, 5, 0);
        if (has(profile, "verdant", "forager") && (type.endsWith("_LEAVES") || type.equals("SHORT_GRASS") || type.equals("FERN"))
                && ThreadLocalRandom.current().nextDouble() < 0.2)
            world.dropItemNaturally(event.getBlock().getLocation(), new ItemStack(Material.SWEET_BERRIES));
        if ((type.endsWith("_ORE") || type.equals("ANCIENT_DEBRIS"))) {
            if (!type.endsWith("TERRACOTTA"))
                plugin.progression().discover(event.getPlayer(), "chapter1:forge_ore_" + type, "forge", 1, 5, 1);
            if (has(profile, "forge", "salvager") && ThreadLocalRandom.current().nextDouble() < 0.15)
                world.dropItemNaturally(event.getBlock().getLocation(), new ItemStack(Material.IRON_NUGGET));
            if (has(profile, "arcanum", "enchanters_lore") && enchanted(event.getPlayer().getInventory().getItemInMainHand()))
                event.setExpToDrop(event.getExpToDrop() + 1);
        }
    }
}
