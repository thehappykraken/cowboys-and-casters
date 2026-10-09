package com.skyborn.forager.paper.magic;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.item.ForagerItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Bukkit;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class MagicService implements Listener {
    private final Plugin plugin;
    private final Keys keys;
    private final ForagerItems items;
    private final ProfileRepository profiles;
    private final ManaService mana;
    private final Map<UUID, Long> resurrectionReady = new LinkedHashMap<>();
    private final Map<UUID, Long> castCooldown = new LinkedHashMap<>();
    private double castPower = 1.0;
    private double castRadius;
    private double castDuration = 1.0;

    public MagicService(Plugin plugin, Keys keys, ForagerItems items, ProfileRepository profiles, ManaService mana) {
        this.plugin = plugin; this.keys = keys; this.items = items; this.profiles = profiles; this.mana = mana;
    }

    public boolean isFocus(ItemStack stack) { return items.id(stack).map(id -> id.endsWith("_wand") || id.endsWith("_staff") || id.equals("staff_of_the_pact_keeper")).orElse(false); }
    public FocusData focus(ItemStack stack) { return FocusData.decode(stack.getItemMeta().getPersistentDataContainer().get(keys.focusData, PersistentDataType.STRING)); }
    public void save(ItemStack stack, FocusData data) { var meta = stack.getItemMeta(); meta.getPersistentDataContainer().set(keys.focusData, PersistentDataType.STRING, data.encode()); stack.setItemMeta(meta); }

    public boolean cast(Player caster, ItemStack focusStack) {
        if (!isFocus(focusStack)) return false;
        var profile = profiles.get(caster.getUniqueId());
        if (!profile.magicAwakened()) { caster.sendMessage(Component.text("The focus is silent. Your magic has not awakened.", NamedTextColor.GRAY)); return false; }
        var data = focus(focusStack);
        var spell = SpellCatalog.get(data.selectedSpell());
        if (spell == null || !data.loadedSpells().contains(spell.id())) { caster.sendMessage(Component.text("This focus has no selected spell.", NamedTextColor.RED)); return false; }
        if (!data.qualifies(spell)) { caster.sendMessage(Component.text("This focus lacks the required shard affinities.", NamedTextColor.RED)); return false; }
        int quickcasting = enchantment(focusStack, "quickcasting");
        long now = System.currentTimeMillis();
        if (castCooldown.getOrDefault(caster.getUniqueId(), 0L) > now) { caster.sendActionBar(Component.text("The focus is still recovering.")); return false; }
        double reduction = items.is(focusStack, "staff_of_the_pact_keeper") ? 0.75 : 1.0;
        reduction *= Math.max(0.65, 1.0 - enchantment(focusStack, "conservation") * 0.08);
        reduction *= Math.max(0.55, 1.0 - equipmentRanks(caster, focusStack, "mana_efficiency") * 0.03);
        double cost = spell.manaCost() * reduction;
        boolean channeled = enchantment(focusStack, "channeling") > 0 && Math.random() < enchantment(focusStack, "channeling") * 0.08;
        if (!channeled && !mana.spend(caster, cost)) return false;
        castCooldown.put(caster.getUniqueId(), now + Math.max(120, plugin.getConfig().getInt("magic.spell-cooldown-ticks", 8) * 50L - quickcasting * 70L));
        castPower = 1.0 + enchantment(focusStack, "potency") * 0.12 + equipmentRanks(caster, focusStack, "spell_power") * 0.05;
        castRadius = enchantment(focusStack, "expansion") * 1.25 + equipmentRanks(caster, focusStack, "radius") * 0.5;
        int lingering = enchantment(focusStack, "lingering");
        for (ItemStack armor : caster.getInventory().getArmorContents()) lingering += enchantment(armor, "lingering");
        castDuration = 1.0 + lingering * 0.15 + equipmentRanks(caster, focusStack, "duration") * 0.05;
        try { perform(caster, spell.id(), spell.tier()); }
        finally { castPower = 1; castRadius = 0; castDuration = 1; }
        if (channeled) caster.sendActionBar(Component.text("Channeling preserved your mana.", NamedTextColor.AQUA));
        caster.getWorld().playSound(caster.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
        return true;
    }

    private void perform(Player caster, String id, int tier) {
        LivingEntity target = target(caster, 36);
        switch (id) {
            case "ember_spark", "fire_bolt", "fire_strike" -> single(caster, target, 3 + tier * 3, Particle.FLAME, 50 + tier * 30, PotionEffectType.WEAKNESS);
            case "frostbite", "ice_shard", "frostbind" -> single(caster, target, 2 + tier * 2.5, Particle.SNOWFLAKE, 0, PotionEffectType.SLOWNESS);
            case "gust", "force_tap" -> push(caster, target, 1.0 + tier * 0.45, tier * 2);
            case "repulse" -> hostiles(caster, 5 + castRadius).forEach(entity -> push(caster, entity, 1.6, 5));
            case "gleam" -> single(caster, target, 4, Particle.END_ROD, 0, PotionEffectType.GLOWING);
            case "arcane_jab" -> single(caster, target, 5, Particle.ENCHANT, 0, null);
            case "lesser_ward", "bulwark", "citadel" -> ward(caster, tier);
            case "shadow_veil", "gloom" -> { caster.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 100 + tier * 60, 0)); caster.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, tier - 1)); }
            case "gale_step" -> caster.setVelocity(caster.getLocation().getDirection().multiply(1.5).setY(0.55));
            case "radiant_mend" -> heal(caster, 7);
            case "umbral_drain" -> { if (target != null) { target.damage(9, caster); heal(caster, 5); particle(target.getLocation(), Particle.SOUL, 35); } }
            case "ember_field", "detonation", "meteor", "cataclysm" -> area(caster, 5 + tier, 4 + tier * 2, Particle.FLAME, true, PotionEffectType.WEAKNESS);
            case "flame_wave" -> cone(caster, 8 + castRadius, 8, Particle.FLAME, true, PotionEffectType.WEAKNESS);
            case "rime_field", "blizzard" -> area(caster, 5 + tier, 3 + tier * 1.5, Particle.SNOWFLAKE, false, PotionEffectType.SLOWNESS);
            case "frost_nova" -> { area(caster, 8 + castRadius, 7.5, Particle.SNOWFLAKE, false, PotionEffectType.SLOWNESS); hostiles(caster, 8 + castRadius).forEach(entity -> push(caster, entity, 1.1, 0)); }
            case "updraft" -> hostiles(caster, 7).forEach(entity -> entity.setVelocity(entity.getVelocity().add(new Vector(0, 1.15, 0))));
            case "lightwell", "healing_circle", "sanctuary" -> allies(caster, 7 + tier).forEach(player -> heal(player, 4 + tier * 2));
            case "shockwave" -> hostiles(caster, 7).forEach(entity -> push(caster, entity, 1.4, 6));
            case "force_spear", "judgment" -> beam(caster, id.equals("judgment") ? 16 : 10, 8 + tier * 2, id.equals("judgment") ? Particle.END_ROD : Particle.ENCHANT);
            case "ice_wall" -> { ward(caster, 2); area(caster, 4, 2, Particle.SNOWFLAKE, false, PotionEffectType.SLOWNESS); }
            case "wind_wall", "tempest" -> { ward(caster, 2); hostiles(caster, 8).forEach(entity -> push(caster, entity, 1.7, 4)); }
            case "call_lightning" -> { if (target != null) { target.getWorld().strikeLightningEffect(target.getLocation()); target.damage(12, caster); } }
            case "nightfall", "eclipse" -> { caster.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 180, 0)); area(caster, 9, 4, Particle.SQUID_INK, false, PotionEffectType.WEAKNESS); }
            case "summon_undead" -> summonUndead(caster);
            case "resurrection" -> {
                resurrectionReady.put(caster.getUniqueId(), System.currentTimeMillis() + 60_000L);
                caster.sendMessage(Component.text("Resurrection is armed for 60 seconds. It will save the next ally who falls within 12 blocks.", NamedTextColor.LIGHT_PURPLE));
            }
            default -> caster.sendMessage(Component.text("This sealed spell is not available in Chapter I.", NamedTextColor.GRAY));
        }
    }

    private LivingEntity target(Player caster, int range) {
        Entity entity = caster.getTargetEntity(range);
        return entity instanceof LivingEntity living && entity != caster ? living : null;
    }

    private void single(Player caster, LivingEntity target, double damage, Particle particle, int fireTicks, PotionEffectType effect) {
        if (target == null) { caster.sendActionBar(Component.text("No target.")); return; }
        target.damage(damage * castPower, caster);
        if (fireTicks > 0) target.setFireTicks((int) (fireTicks * castDuration));
        if (effect != null) target.addPotionEffect(new PotionEffect(effect, (int) (60 * castDuration), 1));
        particle(target.getLocation().add(0, 1, 0), particle, 30);
    }

    private void push(Player caster, LivingEntity target, double strength, double damage) {
        if (target == null) return;
        if (damage > 0) target.damage(damage * castPower, caster);
        Vector direction = target.getLocation().toVector().subtract(caster.getLocation().toVector()).normalize().multiply(strength).setY(0.35);
        target.setVelocity(direction);
        particle(target.getLocation(), Particle.GUST, 16);
    }

    private void ward(Player player, int tier) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, (int) ((100 + tier * 40) * castDuration), Math.max(0, tier - 1)));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, (int) (120 * castDuration), tier));
        particle(player.getLocation().add(0, 1, 0), Particle.ENCHANTED_HIT, 30);
    }

    private void heal(Player player, double amount) {
        player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + amount * castPower));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, (int) (80 * castDuration), 0));
        particle(player.getLocation().add(0, 1, 0), Particle.HEART, 8);
    }

    private void area(Player caster, double radius, double damage, Particle particle, boolean ignite, PotionEffectType effect) {
        for (LivingEntity entity : hostiles(caster, radius + castRadius)) {
            entity.damage(damage * castPower, caster);
            if (ignite) entity.setFireTicks((int) (80 * castDuration));
            if (effect != null) entity.addPotionEffect(new PotionEffect(effect, (int) (80 * castDuration), 1));
        }
        particle(caster.getLocation().add(0, 1, 0), particle, 90);
    }

    private void cone(Player caster, double radius, double damage, Particle particle, boolean ignite, PotionEffectType effect) {
        Vector facing = caster.getLocation().getDirection().setY(0).normalize();
        for (LivingEntity entity : hostiles(caster, radius)) {
            Vector toward = entity.getLocation().toVector().subtract(caster.getLocation().toVector()).setY(0);
            if (toward.lengthSquared() == 0 || toward.normalize().dot(facing) < 0.55) continue;
            entity.damage(damage * castPower, caster);
            if (ignite) entity.setFireTicks((int) (80 * castDuration));
            if (effect != null) entity.addPotionEffect(new PotionEffect(effect, (int) (80 * castDuration), 1));
        }
        particle(caster.getLocation().add(facing.multiply(3)).add(0, 1, 0), particle, 90);
    }

    private void beam(Player caster, int range, double damage, Particle particle) {
        Location point = caster.getEyeLocation();
        Vector direction = point.getDirection().normalize();
        for (int i = 0; i < range * 2; i++) { point.add(direction.clone().multiply(0.5)); particle(point, particle, 2); }
        for (LivingEntity entity : hostiles(caster, range)) {
            Vector relative = entity.getLocation().toVector().subtract(caster.getEyeLocation().toVector());
            if (relative.clone().normalize().dot(direction) > 0.96) entity.damage(damage * castPower, caster);
        }
    }

    private Collection<LivingEntity> hostiles(Player player, double radius) {
        return player.getWorld().getNearbyEntitiesByType(LivingEntity.class, player.getLocation(), radius, entity -> entity instanceof Monster && entity != player);
    }

    private Collection<Player> allies(Player player, double radius) {
        return player.getWorld().getNearbyEntitiesByType(Player.class, player.getLocation(), radius, entity -> entity.isOnline());
    }

    private void summonUndead(Player caster) {
        for (int i = 0; i < 3; i++) {
            LivingEntity summon = i % 2 == 0 ? caster.getWorld().spawn(caster.getLocation().add(i - 1, 0, 1), Zombie.class) : caster.getWorld().spawn(caster.getLocation().add(i - 1, 0, 1), Skeleton.class);
            summon.customName(Component.text("Bound Dead", NamedTextColor.DARK_PURPLE));
            summon.setCustomNameVisible(true);
            summon.setPersistent(false);
            summon.getPersistentDataContainer().set(keys.summonOwner, PersistentDataType.STRING, caster.getUniqueId().toString());
            if (summon instanceof Mob mob) {
                Monster enemy = caster.getWorld().getNearbyEntitiesByType(Monster.class, caster.getLocation(), 16, candidate -> candidate != summon && !candidate.getPersistentDataContainer().has(keys.summonOwner, PersistentDataType.STRING)).stream().findFirst().orElse(null);
                if (enemy != null) mob.setTarget(enemy);
            }
            plugin.getServer().getScheduler().runTaskLater(plugin, summon::remove, 20L * 45);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLethalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player fallen) || fallen.getHealth() - event.getFinalDamage() > 0) return;
        long now = System.currentTimeMillis();
        Player rescuer = fallen.getWorld().getNearbyEntitiesByType(Player.class, fallen.getLocation(), 12).stream()
                .filter(player -> resurrectionReady.getOrDefault(player.getUniqueId(), 0L) >= now)
                .findFirst().orElse(null);
        if (rescuer == null && resurrectionReady.getOrDefault(fallen.getUniqueId(), 0L) >= now) rescuer = fallen;
        if (rescuer == null) return;
        resurrectionReady.remove(rescuer.getUniqueId());
        event.setCancelled(true);
        fallen.setHealth(Math.min(fallen.getMaxHealth(), 10));
        fallen.setFireTicks(0);
        fallen.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 160, 1));
        fallen.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 2));
        particle(fallen.getLocation().add(0, 1, 0), Particle.TOTEM_OF_UNDYING, 80);
        fallen.getWorld().playSound(fallen.getLocation(), Sound.ITEM_TOTEM_USE, 1, 0.8f);
        Bukkit.getServer().sendMessage(Component.text(rescuer.getName() + " calls " + fallen.getName() + " back from the brink.", NamedTextColor.LIGHT_PURPLE));
    }

    @EventHandler
    public void onSummonTarget(EntityTargetLivingEntityEvent event) {
        String owner = event.getEntity().getPersistentDataContainer().get(keys.summonOwner, PersistentDataType.STRING);
        if (owner != null && event.getTarget() instanceof Player) event.setCancelled(true);
    }

    private void particle(Location location, Particle particle, int count) { location.getWorld().spawnParticle(particle, location, count, 0.6, 0.6, 0.6, 0.05); }
    private int enchantment(ItemStack stack, String id) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        String encoded = stack.getItemMeta().getPersistentDataContainer().get(keys.enchantments, PersistentDataType.STRING);
        if (encoded == null) return 0;
        for (String entry : encoded.split(",")) { String[] pair = entry.split("=", 2); if (pair.length == 2 && pair[0].equals(id)) try { return Integer.parseInt(pair[1]); } catch (NumberFormatException ignored) { } }
        return 0;
    }

    private int equipmentRanks(Player caster, ItemStack focusStack, String stat) {
        int total = equipmentRank(focusStack, stat);
        for (ItemStack armor : caster.getInventory().getArmorContents()) total += equipmentRank(armor, stat);
        return total;
    }

    private int equipmentRank(ItemStack stack, String stat) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        String encoded = stack.getItemMeta().getPersistentDataContainer().get(keys.equipmentStats, PersistentDataType.STRING);
        if (encoded == null) return 0;
        for (String entry : encoded.split(",")) { String[] pair = entry.split("=", 2); if (pair.length == 2 && pair[0].equals(stat)) try { return Integer.parseInt(pair[1]); } catch (NumberFormatException ignored) { } }
        return 0;
    }
}
