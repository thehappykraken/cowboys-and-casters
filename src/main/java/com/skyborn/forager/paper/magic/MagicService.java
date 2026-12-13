package com.skyborn.forager.paper.magic;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.compat.ProtectionService;
import com.skyborn.forager.paper.item.StoredStats;
import com.skyborn.forager.paper.progression.ProgressionService;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Bukkit;
import org.bukkit.FireworkEffect;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.LlamaSpit;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ShulkerBullet;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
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
    private final ProtectionService protection;
    private final Map<UUID, Long> resurrectionReady = new LinkedHashMap<>();
    private final Map<UUID, Long> castCooldown = new LinkedHashMap<>();
    private boolean spellDamage;
    public boolean isSpellDamage() { return spellDamage; }
    /** Vanilla hurt cooldown: a hit within 10 ticks of the last one only deals the excess, so no cast recovers faster than this. */
    private static final long VANILLA_HURT_COOLDOWN_MS = 10 * 50L;
    private void deal(LivingEntity target,double amount,Player caster) {
        boolean previous=spellDamage; spellDamage=true;
        try { target.damage(amount,caster); } finally { spellDamage=previous; }
    }
    private double castPower = 1.0;
    private double castRadius;
    private double castDuration = 1.0;
    private int castBonusTicks;
    private int duration(int base) { return (int)(base*castDuration)+castBonusTicks; }

    public MagicService(Plugin plugin, Keys keys, ForagerItems items, ProfileRepository profiles, ManaService mana, ProtectionService protection) {
        this.plugin = plugin; this.keys = keys; this.items = items; this.profiles = profiles; this.mana = mana; this.protection = protection;
    }

    public boolean isFocus(ItemStack stack) { return items.id(stack).map(id -> id.endsWith("_wand") || id.endsWith("_staff") || id.equals("staff_of_the_pact_keeper")).orElse(false); }
    public FocusData focus(ItemStack stack) { return FocusData.decode(stack.getItemMeta().getPersistentDataContainer().get(keys.focusData, PersistentDataType.STRING)); }
    public void save(ItemStack stack, FocusData data) { var meta = stack.getItemMeta(); meta.getPersistentDataContainer().set(keys.focusData, PersistentDataType.STRING, data.encode()); stack.setItemMeta(meta); }

    public boolean cast(Player caster, ItemStack focusStack) {
        if (!isFocus(focusStack)) return false;
        var profile = profiles.get(caster.getUniqueId());
        if (!((ForagerPaperPlugin)plugin).campaign().has("magic_awakened")) { caster.sendMessage(Component.text("The focus is silent. Your magic has not awakened.", NamedTextColor.GRAY)); return false; }
        var data = focus(focusStack);
        var spell = SpellCatalog.get(data.selectedSpell());
        if (spell == null || !data.loadedSpells().contains(spell.id())) { caster.sendMessage(Component.text("This focus has no selected spell.", NamedTextColor.RED)); return false; }
        if (!profile.spells().contains(spell.id()) || !data.qualifies(spell) || (spell.focusType().name().equals("STAFF") != items.id(focusStack).orElse("").contains("staff"))) { caster.sendMessage(Component.text("This focus lacks the required shard affinities.", NamedTextColor.RED)); return false; }
        int range = has(caster,"fine_focus") ? 44 : 36;
        var aim = caster.getWorld().rayTrace(caster.getEyeLocation(),caster.getEyeLocation().getDirection(),range,
                FluidCollisionMode.NEVER,true,has(caster,"fine_focus") ? 0.65 : 0.3,
                entity -> entity instanceof LivingEntity living && directTarget(caster,living));
        LivingEntity aimedEntity = aim != null && aim.getHitEntity() instanceof LivingEntity living ? living : null;
        Location lightningPoint = aimedEntity != null ? aimedEntity.getLocation() :
                aim != null && aim.getHitBlock() != null ? aim.getHitPosition().toLocation(caster.getWorld()) : null;
        if ((requiresEntity(spell.id()) && aimedEntity == null) || (spell.id().equals("call_lightning") && lightningPoint == null)) {
            caster.sendActionBar(Component.text("Aim at a valid target. No mana spent.", NamedTextColor.GRAY)); return false;
        }
        int quickcasting = enchantment(focusStack, "quickcasting");
        long now = System.currentTimeMillis();
        if (castCooldown.getOrDefault(caster.getUniqueId(), 0L) > now) { caster.sendActionBar(Component.text("The focus is still recovering.")); return false; }
        double reduction = items.is(focusStack, "staff_of_the_pact_keeper") ? 0.75 : 1.0;
        reduction *= Math.max(0.65, 1.0 - enchantment(focusStack, "conservation") * 0.08);
        reduction *= Math.max(0.55, 1.0 - equipmentRanks(caster, focusStack, "mana_efficiency") * 0.03);
        boolean staff = items.id(focusStack).orElse("").contains("staff");
        double cost = Math.max(0,spell.manaCost() - (!staff && has(caster,"efficient_casting") ? 2 : 0)) * reduction;
        boolean channeled = Math.random() < enchantment(focusStack,"channeling") * 0.08 || !staff && has(caster,"spell_echo") && Math.random() < 0.2;
        if (!channeled && !mana.spend(caster, cost)) return false;
        castCooldown.put(caster.getUniqueId(), now + Math.max(VANILLA_HURT_COOLDOWN_MS, plugin.getConfig().getInt("magic.spell-cooldown-ticks", 16) * 50L - quickcasting * 70L - (staff && has(caster,"stable_channel") ? 200 : !staff && has(caster,"quick_channel") ? 100 : 0)));
        castPower = 1.0 + enchantment(focusStack, "potency") * 0.12 + equipmentRanks(caster, focusStack, "spell_power") * 0.05;
        if (staff) castPower *= 1 + (has(caster,"charged_casting") ? 0.10 : 0) + (has(caster,"overchannel") ? 0.20 : 0);
        else if (has(caster,"master_wandcraft")) castPower *= 1.20;
        if (has(caster,"mobile_casting")) caster.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,60,0,true,false,true));
        castRadius = enchantment(focusStack, "expansion") * 1.25 + equipmentRanks(caster, focusStack, "radius") * 0.5;
        int lingering = enchantment(focusStack, "lingering");
        for (ItemStack armor : caster.getInventory().getArmorContents()) lingering += enchantment(armor, "lingering");
        castDuration = 1.0 + lingering * 0.15 + equipmentRanks(caster, focusStack, "duration") * 0.05;
        castBonusTicks=has(caster,"lingering_field") ? 60 : 0;
        try { perform(caster, spell.id(), spell.tier(), aimedEntity, lightningPoint); }
        finally { castPower = 1; castRadius = 0; castDuration = 1; castBonusTicks=0; }
        if (channeled) caster.sendActionBar(Component.text("Channeling preserved your mana.", NamedTextColor.AQUA));
        caster.getWorld().playSound(caster.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
        return true;
    }

    private boolean has(Player player,String node) { return ProgressionService.has(profiles.get(player.getUniqueId()),"arcanum",node); }
    public int capacity(Player player,ItemStack stack) {
        boolean staff = items.id(stack).orElse("").contains("staff");
        int slots = staff ? 3 : 2;
        if (staff) { for (String node : List.of("fourth_staff_inscription","fifth_inscription","sixth_inscription")) if (has(player,node)) slots++; }
        else { for (String node : List.of("third_inscription","fourth_inscription")) if (has(player,node)) slots++; }
        return slots + equipmentRank(stack,"capacity");
    }
    private void perform(Player caster, String id, int tier, LivingEntity target, Location lightningPoint) {
        switch (id) {
            case "ember_spark", "fire_bolt", "fire_strike" -> single(caster, target, 3 + tier * 3, Particle.FLAME, 50 + tier * 30, PotionEffectType.WEAKNESS);
            case "frostbite", "ice_shard", "frostbind" -> single(caster, target, 2 + tier * 2.5, Particle.SNOWFLAKE, 0, PotionEffectType.SLOWNESS);
            case "gust", "force_tap" -> push(caster, target, 1.0 + tier * 0.45, tier * 2);
            case "repulse" -> hostiles(caster, 5 + castRadius).forEach(entity -> push(caster, entity, 1.6, 5));
            case "gleam" -> single(caster, target, 4, Particle.END_ROD, 0, PotionEffectType.GLOWING);
            case "arcane_jab" -> single(caster, target, 5, Particle.ENCHANT, 0, null);
            case "lesser_ward", "bulwark", "citadel" -> ward(caster, tier);
            case "shadow_veil", "gloom" -> { caster.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration(100 + tier * 60), 0)); caster.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, tier - 1)); }
            case "gale_step" -> caster.setVelocity(caster.getLocation().getDirection().multiply(1.5).setY(0.55));
            case "radiant_mend" -> heal(caster, 7);
            case "umbral_drain" -> { if (target != null) { deal(target,9 * castPower,caster); heal(caster, 5); particle(target.getLocation(), Particle.SOUL, 35); } }
            case "ember_field" -> field(caster,5,5,Particle.FLAME,true,PotionEffectType.WEAKNESS,false);
            case "detonation", "meteor", "cataclysm" -> area(caster, 5 + tier, 4 + tier * 2, Particle.FLAME, true, PotionEffectType.WEAKNESS);
            case "flame_wave" -> cone(caster, 8 + castRadius, 8, Particle.FLAME, true, PotionEffectType.WEAKNESS);
            case "rime_field", "blizzard" -> field(caster,5+tier,3+tier,Particle.SNOWFLAKE,false,PotionEffectType.SLOWNESS,false);
            case "unused_frost_pulse" -> area(caster, 5 + tier, 3 + tier * 1.5, Particle.SNOWFLAKE, false, PotionEffectType.SLOWNESS);
            case "frost_nova" -> { area(caster, 8 + castRadius, 7.5, Particle.SNOWFLAKE, false, PotionEffectType.SLOWNESS); hostiles(caster, 8 + castRadius).forEach(entity -> push(caster, entity, 1.1, 0)); }
            case "updraft" -> hostiles(caster, 7).forEach(entity -> { if (displaceable(caster, entity)) entity.setVelocity(entity.getVelocity().add(new Vector(0, 1.15, 0))); });
            case "lightwell", "healing_circle", "sanctuary" -> field(caster,7+tier,3+tier,Particle.HEART,false,null,true);
            case "shockwave" -> hostiles(caster, 7).forEach(entity -> push(caster, entity, 1.4, 6));
            case "force_spear", "judgment" -> beam(caster, id.equals("judgment") ? 16 : 10, 8 + tier * 2, id.equals("judgment") ? Particle.END_ROD : Particle.ENCHANT);
            case "force_lance" -> beam(caster,12,10,Particle.ENCHANT);
            case "umbral_snare" -> area(caster,6,6,Particle.SQUID_INK,false,PotionEffectType.SLOWNESS);
            case "ice_wall" -> wall(caster,false);
            case "wind_wall" -> wall(caster,true);
            case "tempest" -> field(caster,8,4,Particle.GUST,false,PotionEffectType.SLOWNESS,false);
            case "call_lightning" -> {
                lightningPoint.getWorld().strikeLightningEffect(lightningPoint);
                if (target != null) deal(target,12 * castPower,caster);
            }
            case "nightfall", "eclipse" -> { caster.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration(180), 0)); area(caster, 9, 4, Particle.SQUID_INK, false, PotionEffectType.WEAKNESS); }
            case "summon_undead" -> summonUndead(caster);
            case "resurrection" -> {
                resurrectionReady.put(caster.getUniqueId(), System.currentTimeMillis() + 60_000L);
                caster.sendMessage(Component.text("Resurrection is armed for 60 seconds. It will save the next ally who falls within 12 blocks.", NamedTextColor.LIGHT_PURPLE));
            }
            default -> caster.sendMessage(Component.text("This sealed spell is not available in Chapter I.", NamedTextColor.GRAY));
        }
    }

    private static boolean requiresEntity(String spell) {
        return Set.of("ember_spark","fire_bolt","fire_strike","frostbite","ice_shard","frostbind",
                "gust","force_tap","gleam","arcane_jab","umbral_drain").contains(spell);
    }
    private boolean directTarget(Player caster, LivingEntity entity) {
        if (entity instanceof Player victim) return victim.isValid() && !victim.isDead()
                && (victim.getGameMode() == GameMode.SURVIVAL || victim.getGameMode() == GameMode.ADVENTURE)
                && protection.allowsPvP(caster, victim);
        return entity.isValid() && !entity.isDead()
                && !(entity instanceof ArmorStand)
                && !entity.isInvulnerable()
                && !entity.getPersistentDataContainer().has(keys.npcType,PersistentDataType.STRING)
                && !entity.getPersistentDataContainer().has(keys.summonOwner,PersistentDataType.STRING);
    }

    private void single(Player caster, LivingEntity target, double damage, Particle particle, int fireTicks, PotionEffectType effect) {
        if (target == null) { caster.sendActionBar(Component.text("No target.")); return; }
        deal(target,damage * castPower,caster);
        if (fireTicks > 0) target.setFireTicks(duration(fireTicks));
        if (effect != null) target.addPotionEffect(new PotionEffect(effect, duration(60), 1));
        particle(target.getLocation().add(0, 1, 0), particle, 30);
    }

    /** Damage goes through the normal damage event, so protection plugins judge it; only entities the caster could attack are moved. */
    private void push(Player caster, LivingEntity target, double strength, double damage) {
        if (target == null) return;
        boolean movable = displaceable(caster, target);
        if (!movable && !hostile(target)) return;
        if (damage > 0) deal(target,damage * castPower,caster);
        if (movable) target.setVelocity(target.getLocation().toVector().subtract(caster.getLocation().toVector()).normalize().multiply(strength).setY(0.35));
        particle(target.getLocation(), Particle.GUST, 16);
    }

    /** Knockback check; the synthetic attack it fires is flagged as spell damage so weapon procs and passive bonuses ignore it. */
    private boolean displaceable(Player caster, LivingEntity entity) {
        boolean previous=spellDamage; spellDamage=true;
        try { return protection.canDisplace(caster, entity); } finally { spellDamage=previous; }
    }

    private void ward(Player player, int tier) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, duration(100 + tier * 40), Math.max(0, tier - 1)));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, duration(120), tier));
        particle(player.getLocation().add(0, 1, 0), Particle.ENCHANTED_HIT, 30);
    }

    private void heal(Player player, double amount) {
        player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + amount * castPower));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, duration(80), 0));
        particle(player.getLocation().add(0, 1, 0), Particle.HEART, 8);
    }

    private void area(Player caster, double radius, double damage, Particle particle, boolean ignite, PotionEffectType effect) {
        for (LivingEntity entity : hostiles(caster, radius + castRadius)) {
            deal(entity,damage * castPower,caster);
            if (ignite) entity.setFireTicks(duration(80));
            if (effect != null) entity.addPotionEffect(new PotionEffect(effect, duration(80), 1));
        }
        particle(caster.getLocation().add(0, 1, 0), particle, 90);
    }

    private void cone(Player caster, double radius, double damage, Particle particle, boolean ignite, PotionEffectType effect) {
        Vector facing = caster.getLocation().getDirection().setY(0).normalize();
        for (LivingEntity entity : hostiles(caster, radius)) {
            Vector toward = entity.getLocation().toVector().subtract(caster.getLocation().toVector()).setY(0);
            if (toward.lengthSquared() == 0 || toward.normalize().dot(facing) < 0.55) continue;
            deal(entity,damage * castPower,caster);
            if (ignite) entity.setFireTicks(duration(80));
            if (effect != null) entity.addPotionEffect(new PotionEffect(effect, duration(80), 1));
        }
        particle(caster.getLocation().add(facing.multiply(3)).add(0, 1, 0), particle, 90);
    }

    private void beam(Player caster,int range,double damage,Particle particle) {
        Location point=caster.getEyeLocation(); Vector direction=point.getDirection().normalize();
        Set<UUID> hit = new HashSet<>();
        for (int i=0;i<range*2;i++) {
            point.add(direction.clone().multiply(0.5)); if (point.getBlock().getType().isSolid()) break;
            particle(point,particle,2);
            for (LivingEntity entity : point.getWorld().getNearbyEntitiesByType(LivingEntity.class,point,0.6))
                if (hostile(entity) && hit.add(entity.getUniqueId())) deal(entity,damage*castPower,caster);
        }
    }
    /** Every Enemy (slimes, phantoms, ghasts, hoglins and shulkers included) and every finale actor, except Bound Dead and NPCs; neutral endermen and piglins only once they hunt a player. */
    public boolean hostile(LivingEntity entity) {
        if (entity.getPersistentDataContainer().has(keys.finaleActor,PersistentDataType.STRING)) return true; // Sentinel and conduits, whatever entity type carries them
        if (!(entity instanceof Enemy) || entity.getPersistentDataContainer().has(keys.summonOwner,PersistentDataType.STRING)
                || entity.getPersistentDataContainer().has(keys.npcType,PersistentDataType.STRING)) return false;
        if (entity instanceof Enderman || entity instanceof PigZombie || entity instanceof Piglin) return ((Mob) entity).getTarget() instanceof Player;
        return true;
    }
    private void field(Player caster,double radius,double amount,Particle visual,boolean ignite,PotionEffectType effect,boolean healing) {
        Location center=caster.getLocation().clone(); double power=castPower,r=radius+castRadius;
        int duration=(int)(100*castDuration)+(has(caster,"lingering_field") ? 60 : 0);
        new BukkitRunnable() { int age;
            public void run() {
                if (!caster.isOnline() || age>=duration || !center.getChunk().isLoaded()) { cancel(); return; }
                age+=20; particle(center.clone().add(0,1,0),visual,40);
                for (LivingEntity entity : center.getWorld().getNearbyEntitiesByType(LivingEntity.class,center,r)) {
                    if (healing && entity instanceof Player ally && !ally.isDead() && ally.getGameMode()!=GameMode.SPECTATOR && protection.allies(caster,ally)) {
                        double before=ally.getHealth();
                        ally.setHealth(Math.min(ally.getMaxHealth(),ally.getHealth()+amount*power));
                        ((ForagerPaperPlugin)plugin).finale().support(caster,ally,ally.getHealth()-before);
                    }
                    else if (!healing && hostile(entity) && caster.hasLineOfSight(entity)) {
                        deal(entity,amount*power,caster); if (ignite) entity.setFireTicks(40);
                        if (effect!=null) entity.addPotionEffect(new PotionEffect(effect,40,1));
                    }
                }
            }
        }.runTaskTimer(plugin,0,20);
    }
    /** Temporary magical barrier: intercepts projectiles and pushes hostiles without changing world blocks. */
    private void wall(Player caster,boolean wind) {
        Location center=caster.getLocation().add(caster.getLocation().getDirection().setY(0).normalize().multiply(3));
        Vector forward=caster.getLocation().getDirection().setY(0).normalize(); Vector side=new Vector(-forward.getZ(),0,forward.getX());
        double halfWidth=3+castRadius,power=castPower; int duration=(int)(100*castDuration)+(has(caster,"lingering_field") ? 60 : 0);
        new BukkitRunnable() { int age;
            public void run() {
                if (!caster.isOnline() || age++>=duration || !center.getChunk().isLoaded()) { cancel(); return; }
                if (age%5==0) for (double x=-halfWidth;x<=halfWidth;x+=0.5) for (int y=0;y<3;y++) particle(center.clone().add(side.clone().multiply(x)).add(0,y,0),wind ? Particle.GUST : Particle.SNOWFLAKE,1);
                for (Entity entity : center.getWorld().getNearbyEntities(center,halfWidth+1,3,halfWidth+1)) {
                    Vector delta=entity.getLocation().toVector().subtract(center.toVector());
                    if (Math.abs(delta.dot(forward))>0.8 || Math.abs(delta.dot(side))>halfWidth) continue;
                    if (entity instanceof Projectile projectile) {
                        if (projectile.getShooter()==caster) continue;
                        if (projectile instanceof Fireball || projectile instanceof ShulkerBullet || projectile instanceof LlamaSpit) { projectile.remove(); continue; } // single-use, steer themselves, no item
                        if (projectile instanceof AbstractArrow arrow && arrow.isInBlock()) continue; // already landed; leave collectable
                        projectile.setVelocity(new Vector(0,-0.2,0)); // stopped: arrows/tridents drop and stay collectable per their pickup status; loyalty tridents still return
                        continue;
                    }
                    if (entity instanceof LivingEntity living && hostile(living)) {
                        if (displaceable(caster,living)) living.setVelocity(forward.clone().multiply(wind ? 0.65 : 0.2));
                        living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,20,wind ? 0 : 2));
                        if (age%20==0) deal(living,2*power,caster);
                    }
                }
            }
        }.runTaskTimer(plugin,0,1);
    }

    private Collection<LivingEntity> hostiles(Player player, double radius) {
        return player.getWorld().getNearbyEntitiesByType(LivingEntity.class, player.getLocation(), radius, entity -> hostile(entity) && player.hasLineOfSight(entity));
    }

    private Collection<Player> allies(Player player, double radius) {
        return player.getWorld().getNearbyEntitiesByType(Player.class, player.getLocation(), radius, entity -> entity.isOnline() && !entity.isDead() && entity.getGameMode()!=GameMode.SPECTATOR);
    }

    private void summonUndead(Player caster) {
        for (int i = 0; i < 3; i++) {
            Location where = caster.getLocation().add(i - 1, 0, 1);
            LivingEntity summon = i % 2 == 0
                    ? caster.getWorld().spawn(where, Zombie.class, mob -> bindSummon(mob, caster))
                    : caster.getWorld().spawn(where, Skeleton.class, mob -> bindSummon(mob, caster));
            if (!summon.isValid()) continue; // another plugin cancelled the spawn
            if (summon instanceof Mob mob) {
                LivingEntity enemy = caster.getWorld().getNearbyEntitiesByType(LivingEntity.class, caster.getLocation(), 16, candidate -> candidate != summon && hostile(candidate)).stream().findFirst().orElse(null);
                if (enemy != null) mob.setTarget(enemy);
            }
            plugin.getServer().getScheduler().runTaskLater(plugin, summon::remove, 20L * 45);
        }
    }

    private void bindSummon(Mob mob, Player caster) {
        mob.customName(Component.text("Bound Dead", NamedTextColor.DARK_PURPLE));
        mob.setCustomNameVisible(true);
        mob.setPersistent(false);
        mob.setCanPickupItems(false);
        mob.getPersistentDataContainer().set(keys.summonOwner, PersistentDataType.STRING, caster.getUniqueId().toString());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLethalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player fallen) || fallen.getHealth() - event.getFinalDamage() > 0) return;
        if (event.getCause() == EntityDamageEvent.DamageCause.KILL) return; // /kill must not be rescued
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
        // Bound Dead fight only hostile monsters: never players, villagers, golems, animals, NPCs or other summons.
        if (owner != null && event.getTarget() != null && !(event.getTarget() instanceof LivingEntity living && hostile(living))) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSummonDamage(EntityDamageByEntityEvent event) {
        Entity source = event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter ? shooter : event.getDamager();
        // Bound Dead and their arrows hurt only hostiles: stray shots never hit players, villagers, animals or NPCs.
        if (source.getPersistentDataContainer().has(keys.summonOwner, PersistentDataType.STRING)
                && !(event.getEntity() instanceof LivingEntity living && hostile(living))) event.setCancelled(true);
    }

    @EventHandler
    public void onSummonDeath(EntityDeathEvent event) {
        if (!event.getEntity().getPersistentDataContainer().has(keys.summonOwner, PersistentDataType.STRING)) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    public void close() {
        for (var world:Bukkit.getWorlds()) for (Entity entity:world.getEntities()) if (entity.getPersistentDataContainer().has(keys.summonOwner,PersistentDataType.STRING)) entity.remove();
        castCooldown.clear();resurrectionReady.clear();
    }
    private void particle(Location location, Particle particle, int count) { location.getWorld().spawnParticle(particle, location, count, 0.6, 0.6, 0.6, 0.05); }
    private int enchantment(ItemStack stack, String id) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        return StoredStats.enchantmentLevel(stack.getItemMeta().getPersistentDataContainer().get(keys.enchantments, PersistentDataType.STRING), id);
    }

    private int equipmentRanks(Player caster, ItemStack focusStack, String stat) {
        int total = equipmentRank(focusStack, stat);
        for (ItemStack armor : caster.getInventory().getArmorContents()) total += equipmentRank(armor, stat);
        return total;
    }

    private int equipmentRank(ItemStack stack, String stat) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        return StoredStats.equipmentRank(stack.getItemMeta().getPersistentDataContainer().get(keys.equipmentStats, PersistentDataType.STRING), stat);
    }
}
