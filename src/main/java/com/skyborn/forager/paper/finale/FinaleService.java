package com.skyborn.forager.paper.finale;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.campaign.CampaignService;
import com.skyborn.forager.paper.data.DeliveryService;
import com.skyborn.forager.paper.data.PlayerProfile;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.world.PlacedObjectService;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Ravager;
import org.bukkit.entity.Shulker;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class FinaleService
implements Listener {
    private final Plugin plugin;
    private final Keys keys;
    private final ForagerItems items;
    private final ProfileRepository profiles;
    private final PlacedObjectService objects;
    private final CampaignService campaign;
    private final File file;
    private final Set<String> beaconLocations = new LinkedHashSet<>();
    private final Map<String, UUID> deposits = new LinkedHashMap<>();
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Set<UUID> rewardEligible = new LinkedHashSet<>();
    private final Set<UUID> conduitIds = new LinkedHashSet<>();
    private Location arena;
    private UUID sentinelId;
    private boolean victory;
    private BossBar bar;
    private int abilityClock;
    private boolean startFailed;
    private final List<Chunk> arenaTickets = new ArrayList<>();
    public static final double DEFAULT_SENTINEL_HEALTH = 1024.0;
    public static final double DEFAULT_CONDUIT_HEALTH = 100.0;

    public FinaleService(Plugin plugin, Keys keys, ForagerItems items, ProfileRepository profiles, PlacedObjectService objects, CampaignService campaign) {
        this.plugin = plugin;
        this.keys = keys;
        this.items = items;
        this.profiles = profiles;
        this.objects = objects;
        this.campaign = campaign;
        this.file = new File(plugin.getDataFolder(), "finale.yml");
        this.load();
        if (this.arena != null && this.arena.getWorld() != null) {
            this.arena.getChunk().load();
        }
        for (String beaconKey : this.beaconLocations) {
            Location location = this.parse(beaconKey);
            if (location == null) continue;
            location.getChunk().load();
        }
        this.recoverStaleActors();
        if (this.victory) {
            this.openForgeDoors();
        }
    }

    public boolean isFilledBeacon(Location location) {
        return this.deposits.containsKey(this.key(location));
    }

    private boolean eligible(Player player) {
        return !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    public boolean validBeacon(Location location) {
        return this.arena != null && this.arena.getWorld() != null && location != null && this.arena.getWorld().equals(location.getWorld()) && location.distanceSquared(this.arena) <= Math.pow(this.plugin.getConfig().getDouble("finale.arena-radius", 42.0), 2.0) && "sigil_beacon".equals(this.objects.get(location));
    }

    public void setArena(Location location) {
        if (this.active() || !this.deposits.isEmpty()) {
            throw new IllegalArgumentException("Use /forager finale clear to refund deposits before moving the arena.");
        }
        this.beaconLocations.clear();
        this.arena = location.getBlock().getLocation().add(0.5, 0.0, 0.5);
        this.save();
    }

    public Location arena() {
        return this.arena;
    }

    public boolean victory() {
        return this.victory;
    }

    public int deposits() {
        return this.deposits.size();
    }

    public int conduitsRemaining() {
        return (int)this.conduitIds.stream().map(Bukkit::getEntity).filter(entity -> entity instanceof LivingEntity living && living.isValid() && !living.isDead()).count();
    }

    public boolean active() {
        Entity entity = this.sentinelId == null ? null : Bukkit.getEntity(this.sentinelId);
        return entity instanceof LivingEntity living && living.isValid() && !living.isDead();
    }

    public boolean deposit(Player player, Location location, ItemStack held) {
        String beaconKey = this.key(location);
        if (!"sigil_beacon".equals(this.objects.get(location))) {
            return false;
        }
        if (!this.campaign.has("sealed_depths")) {
            player.sendMessage(Component.text("The Sigil Beacons remain dormant until the excavation opens the sealed depths.", NamedTextColor.GRAY));
            return true;
        }
        if (!this.validBeacon(location)) {
            player.sendMessage(Component.text("Place this Beacon inside the configured finale arena.", NamedTextColor.RED));
            return true;
        }
        if (this.deposits.size() >= 6) {
            this.start();
            return true;
        }
        if (this.victory || this.active()) {
            player.sendMessage(Component.text("The Beacons are already spent.", NamedTextColor.GRAY));
            return true;
        }
        if (!this.eligible(player)) {
            player.sendMessage(Component.text("Only living Survival or Adventure explorers may offer Sigils.", NamedTextColor.RED));
            return true;
        }
        if (!this.items.is(held, "deepvault_sigil")) {
            player.sendMessage(Component.text("Insert one Deepvault Sigil.", NamedTextColor.LIGHT_PURPLE));
            return true;
        }
        if (this.deposits.containsKey(beaconKey)) {
            player.sendMessage(Component.text("This Beacon is already filled.", NamedTextColor.RED));
            return true;
        }
        if (this.deposits.containsValue(player.getUniqueId())) {
            player.sendMessage(Component.text("You have already filled a Beacon. Another explorer must answer.", NamedTextColor.RED));
            return true;
        }
        this.beaconLocations.add(beaconKey);
        this.deposits.put(beaconKey, player.getUniqueId());
        held.setAmount(held.getAmount() - 1);
        player.getWorld().playSound(location, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.25f);
        player.getWorld().spawnParticle(Particle.REVERSE_PORTAL, location.clone().add(0.5, 1.2, 0.5), 90, 0.4, 0.8, 0.4, 0.02);
        this.announce("A Sigil Beacon awakens: " + this.deposits.size() + "/6. Each remaining Sigil must be offered by a different explorer.");
        this.save();
        ((ForagerPaperPlugin)this.plugin).placedVisuals().ensure(location, "sigil_beacon");
        if (this.deposits.size() == 6) {
            this.start();
        }
        return true;
    }

    public static double serverHealthCap() {
        double cap = Bukkit.spigot().getSpigotConfig().getDouble("settings.attribute.maxHealth.max", 1024.0);
        return Double.isFinite(cap) && cap >= 1.0 ? cap : 1024.0;
    }

    public static double effectiveHealth(double configured, double fallback, double cap) {
        return Math.min(Double.isFinite(configured) && configured >= 1.0 ? configured : fallback, cap);
    }

    private double healthSetting(String path, double fallback, double cap) {
        double configured = this.plugin.getConfig().getDouble(path, fallback);
        double effective = FinaleService.effectiveHealth(configured, fallback, cap);
        if (configured != effective) {
            this.plugin.getLogger().warning(path + "=" + configured + " is outside the server's health range; using " + effective + ".");
        }
        return effective;
    }

    public boolean start() {
        if (this.startFailed || this.active() || this.victory || !this.campaign.has("sealed_depths") || this.deposits.size() != 6 || this.arena == null || this.arena.getWorld() == null) {
            return false;
        }
        List<Location> beacons = this.deposits.keySet().stream().map(this::parse).toList();
        if (this.deposits.values().stream().distinct().count() != 6L || beacons.stream().anyMatch(location -> !this.validBeacon(location))) {
            return false;
        }
        double radius = this.plugin.getConfig().getDouble("finale.arena-radius", 42.0);
        if (!Double.isFinite(radius) || radius <= 0.0) {
            return false;
        }
        int minimumPlayers = this.plugin.getConfig().getInt("campaign.minimum-finale-players", 6);
        int nearbyPlayers = this.arena.getWorld().getNearbyEntitiesByType(Player.class, this.arena, radius, player -> this.eligible(player) && player.getLocation().distanceSquared(this.arena) <= radius * radius).size();
        if (nearbyPlayers < minimumPlayers) {
            this.announce("The six Sigils answer, but the Breach waits for " + minimumPlayers + " living explorers in the chamber.");
            return false;
        }
        double cap = FinaleService.serverHealthCap();
        double sentinelHealth = this.healthSetting("finale.sentinel-health", 1024.0, cap);
        double conduitHealth = this.healthSetting("finale.conduit-health", 100.0, cap);
        List<Entity> spawned = new ArrayList<>();
        this.participants.clear();
        this.conduitIds.clear();
        this.abilityClock = 0;
        try {
            for (int i = -3; i <= 3; ++i) {
                for (int j = -3; j <= 3; ++j) {
                    Chunk chunk = this.arena.getWorld().getChunkAt((this.arena.getBlockX() >> 4) + i, (this.arena.getBlockZ() >> 4) + j);
                    if (!chunk.addPluginChunkTicket(this.plugin)) continue;
                    this.arenaTickets.add(chunk);
                }
            }
            for (Location beacon : beacons) {
                this.spawnConduit(beacon.clone().add(0.5, 1.0, 0.5), conduitHealth, spawned);
            }
            Ravager sentinel = this.arena.getWorld().spawn(this.arena, Ravager.class, ravager -> {
                spawned.add(ravager);
                ravager.getPersistentDataContainer().set(this.keys.finaleActor, PersistentDataType.STRING, "sentinel");
                ravager.customName(Component.text("Breach Sentinel", NamedTextColor.DARK_PURPLE));
                ravager.setCustomNameVisible(false);
                ravager.setPersistent(true);
                this.applyHealth(ravager, sentinelHealth);
                ravager.setRemoveWhenFarAway(false);
                ravager.setInvisible(true);
            });
            if (!sentinel.isValid()) {
                throw new IllegalStateException("Sentinel spawn was cancelled");
            }
            this.sentinelId = sentinel.getUniqueId();
            this.spawnVisual(sentinel, "sentinel_entity", new Vector3f(1.0f, 1.0f, 1.0f), spawned);
            this.bar = Bukkit.createBossBar("Breach Sentinel | Conduits 6/6", BarColor.PURPLE, BarStyle.SEGMENTED_6);
            this.campaign.advance("finale");
            this.save();
        }
        catch (RuntimeException e) {
            this.startFailed = true;
            for (Entity entity : spawned.reversed()) {
                entity.remove();
            }
            this.sentinelId = null;
            this.conduitIds.clear();
            this.participants.clear();
            this.releaseTickets();
            if (this.bar != null) {
                this.bar.removeAll();
                this.bar = null;
            }
            this.plugin.getLogger().log(Level.SEVERE, "Finale start failed. Removed encounter actors and retained Sigils. Fix the cause, then run /forager finale reset.", e);
            this.announce("The Breach could not open. An admin can inspect the server log and reset the encounter.");
            return false;
        }
        this.announce("The Breach Sentinel rises. Destroy all six conduits before striking its core!");
        return true;
    }

    private void applyHealth(LivingEntity entity, double health) {
        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth == null) {
            throw new IllegalStateException("Encounter actor is missing its maximum health attribute");
        }
        maxHealth.setBaseValue(health);
        entity.setHealth(Math.min(health, maxHealth.getValue()));
    }

    private void spawnConduit(Location location, double health, List<Entity> spawned) {
        Shulker conduit = location.getWorld().spawn(location, Shulker.class, shulker -> {
            spawned.add(shulker);
            shulker.getPersistentDataContainer().set(this.keys.finaleActor, PersistentDataType.STRING, "conduit");
            shulker.setAI(false);
            shulker.setInvisible(true);
            shulker.setPersistent(true);
            this.applyHealth(shulker, health);
        });
        if (!conduit.isValid()) {
            throw new IllegalStateException("Conduit spawn was cancelled");
        }
        this.conduitIds.add(conduit.getUniqueId());
        this.spawnVisual(conduit, "conduit_entity", new Vector3f(1.25f, 1.25f, 1.25f), spawned);
    }

    private void spawnVisual(LivingEntity host, String itemId, Vector3f scale, List<Entity> spawned) {
        ItemDisplay visual = host.getWorld().spawn(host.getLocation(), ItemDisplay.class, display -> {
            ItemStack stack;
            spawned.add(display);
            try {
                stack = this.items.create(itemId);
            }
            catch (IllegalArgumentException e) {
                stack = this.items.create(itemId.equals("sentinel_entity") ? "sentinel_shard" : "sigil_beacon");
            }
            display.setItemStack(stack);
            display.setPersistent(false);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), scale, new Quaternionf()));
            display.getPersistentDataContainer().set(this.keys.finaleActor, PersistentDataType.STRING, "visual:" + host.getUniqueId());
        });
        if (!visual.isValid() || !host.addPassenger(visual)) {
            throw new IllegalStateException("Could not attach " + itemId + " display");
        }
    }

    public void tick() {
        if (!this.active()) {
            if (!this.victory && !this.startFailed && this.deposits.size() == 6 && ++this.abilityClock % 5 == 0) {
                this.start();
            }
            if (this.bar != null) {
                this.bar.removeAll();
                this.bar = null;
            }
            return;
        }
        LivingEntity sentinel = (LivingEntity)Bukkit.getEntity(this.sentinelId);
        int conduits = this.conduitsRemaining();
        if (this.bar == null) {
            this.bar = Bukkit.createBossBar("Breach Sentinel", BarColor.PURPLE, BarStyle.SEGMENTED_6);
        }
        this.bar.setTitle(conduits > 0 ? "Breach Sentinel | Conduits " + conduits + "/6" : "Breach Sentinel | Core exposed");
        this.bar.setProgress(Math.max(0.0, Math.min(1.0, sentinel.getHealth() / sentinel.getMaxHealth())));
        double radius = this.plugin.getConfig().getDouble("finale.arena-radius", 42.0);
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean inArena = this.eligible(player) && player.getWorld().equals(this.arena.getWorld()) && player.getLocation().distanceSquared(this.arena) <= radius * radius;
            if (inArena) {
                this.bar.addPlayer(player);
                this.participants.add(player.getUniqueId());
                continue;
            }
            this.bar.removePlayer(player);
        }
        int interval = sentinel.getHealth() <= sentinel.getMaxHealth() * 0.5 ? this.plugin.getConfig().getInt("finale.enraged-ability-interval-seconds", 4) : this.plugin.getConfig().getInt("finale.ability-interval-seconds", 6);
        if (++this.abilityClock % Math.max(1, interval) == 0) {
            this.castSentinelAbility(sentinel);
        }
    }

    private void castSentinelAbility(LivingEntity sentinel) {
        List<Player> targets = sentinel.getWorld().getNearbyEntitiesByType(Player.class, sentinel.getLocation(), 32.0).stream().filter(this::eligible).toList();
        if (targets.isEmpty()) {
            return;
        }
        Player chosen = targets.get(ThreadLocalRandom.current().nextInt(targets.size()));
        switch (ThreadLocalRandom.current().nextInt(4)) {
            case 0 -> {
                sentinel.getWorld().strikeLightningEffect(chosen.getLocation());
                chosen.damage(9.0, sentinel);
            }
            case 1 -> {
                for (Player target : targets) {
                    if (!(target.getLocation().distanceSquared(sentinel.getLocation()) < 64.0)) continue;
                    target.damage(7.0, sentinel);
                    target.setVelocity(target.getLocation().toVector().subtract(sentinel.getLocation().toVector()).normalize().multiply(2).setY(0.65));
                }
            }
            case 2 -> {
                chosen.setFireTicks(100);
                chosen.getWorld().spawnParticle(Particle.FLAME, chosen.getLocation(), 100, 1.0, 1.0, 1.0, 0.03);
            }
            default -> {
                for (Player target : targets) {
                    target.getWorld().spawnParticle(Particle.SONIC_BOOM, target.getLocation().add(0.0, 1.0, 0.0), 1);
                }
                chosen.damage(12.0, sentinel);
            }
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        String actor = event.getEntity().getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
        if (actor == null) {
            return;
        }
        Player attacker = event.getDamager() instanceof Player damager ? damager : null;
        if (attacker != null && this.eligible(attacker)) {
            this.participants.add(attacker.getUniqueId());
        }
        if (actor.equals("sentinel") && this.conduitsRemaining() > 0) {
            event.setCancelled(true);
            if (attacker != null) {
                attacker.sendActionBar(Component.text("The conduits shield the Sentinel.", NamedTextColor.LIGHT_PURPLE));
            }
        }
    }

    @EventHandler
    public void onAnyDamage(EntityDamageEvent event) {
        String actor = event.getEntity().getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
        if ("sentinel".equals(actor) && this.conduitsRemaining() > 0) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        String actor = event.getEntity().getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
        if (actor == null) {
            return;
        }
        event.getEntity().getPassengers().forEach(Entity::remove);
        event.getDrops().clear();
        event.setDroppedExp(0);
        if (actor.equals("conduit")) {
            this.conduitIds.remove(event.getEntity().getUniqueId());
            this.announce(this.conduitsRemaining() == 0 ? "The shield shatters. Strike the Sentinel!" : "Conduit shattered. " + this.conduitsRemaining() + " remain.");
            this.save();
        }
        if (actor.equals("sentinel")) {
            this.complete();
        }
    }

    private void complete() {
        this.releaseTickets();
        this.victory = true;
        if (this.bar != null) {
            this.bar.removeAll();
            this.bar = null;
        }
        Set<UUID> recipients = new LinkedHashSet<>(this.participants);
        recipients.addAll(this.deposits.values());
        this.rewardEligible.addAll(recipients);
        this.save();
        this.queueRewards();
        this.campaign.advance("complete");
        for (UUID id : recipients) {
            Player player = Bukkit.getPlayer(id);
            if (player == null) continue;
            this.claimReward(player);
        }
        this.openForgeDoors();
        this.announce("AWAKEN THE FORGE. The Breach Sentinel falls, and the ancient forge opens forever.");
        this.save();
    }

    private void queueRewards() {
        DeliveryService deliveryService = ((ForagerPaperPlugin)this.plugin).deliveries();
        for (UUID id : this.rewardEligible) {
            PlayerProfile profile = this.profiles.get(id);
            if (profile.rewards().contains("chapter1:awaken_the_forge")) continue;
            deliveryService.enqueue("finale-" + id + "-diamonds", id, new ItemStack(Material.DIAMOND, Math.min(64, Math.max(1, this.plugin.getConfig().getInt("campaign.diamond-reward", 25)))));
            deliveryService.enqueue("finale-" + id + "-shard", id, this.items.create("sentinel_shard"));
        }
    }

    public boolean claimReward(Player player) {
        if (!victory || !rewardEligible.contains(player.getUniqueId())) return false;
        queueRewards();
        var profile = profiles.get(player.getUniqueId());
        if (!profile.rewards().add("chapter1:awaken_the_forge")) return false;
        profile.grantKnowledge(plugin.getConfig().getInt("campaign.knowledge-reward", 50));
        profiles.save(profile);
        var deliveries = ((ForagerPaperPlugin)plugin).deliveries();
        deliveries.claim(player);
        for (String recipe : List.of("sentinel_blade", "aurelian_sunrise", "staff_of_the_pact_keeper", "obsidian_messenger")) player.discoverRecipe(new NamespacedKey(plugin, recipe));
        var advancement = Bukkit.getAdvancement(new NamespacedKey("forager", "chapter1/awaken_the_forge"));
        if (advancement != null) {
            var progress = player.getAdvancementProgress(advancement);
            for (String criterion : progress.getRemainingCriteria()) progress.awardCriteria(criterion);
        }
        player.sendTitle("Awaken the Forge", "The Breach Sentinel has fallen", 20, 100, 30);
        return true;
    }

    public void openForgeDoors() {
        for (Map.Entry<String, String> entry : this.objects.all().entrySet()) {
            Location location;
            if (!entry.getValue().equals("forge_doors") || (location = this.parse(entry.getKey())) == null) continue;
            location.getChunk().load();
            for (int i = -2; i <= 1; ++i) {
                for (int j = 0; j < 6; ++j) {
                    if (location.clone().add(i, j, 0.0).getBlock().getType() != Material.BARRIER) continue;
                    location.clone().add(i, j, 0.0).getBlock().setType(Material.AIR);
                }
            }
            for (ItemDisplay door : location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, location, 8.0, display -> "forge_doors".equals(display.getPersistentDataContainer().get(this.keys.placedObject, PersistentDataType.STRING)))) {
                door.remove();
            }
            location.getWorld().playSound(location, Sound.BLOCK_IRON_DOOR_OPEN, 1.5f, 0.8f);
        }
    }

    private void recoverStaleActors() {
        for (var world : Bukkit.getWorlds()) for (Entity entity : new ArrayList<>(world.getEntities())) {
            if (entity.getPersistentDataContainer().has(keys.finaleActor, PersistentDataType.STRING)) entity.remove();
        }
        sentinelId = null; conduitIds.clear();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (Entity entity : event.getChunk().getEntities()) {
            if (!entity.getPersistentDataContainer().has(this.keys.finaleActor, PersistentDataType.STRING)) continue;
            String actor = entity.getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
            if (entity.getUniqueId().equals(this.sentinelId) || this.conduitIds.contains(entity.getUniqueId()) || actor.startsWith("visual:") && this.active()) continue;
            entity.remove();
        }
    }

    private void releaseTickets() {
        for (Chunk chunk : this.arenaTickets) {
            chunk.removePluginChunkTicket(this.plugin);
        }
        this.arenaTickets.clear();
    }

    public void clearDeposits() {
        if (this.victory) {
            throw new IllegalArgumentException("Completed Chapter I deposits cannot be cleared.");
        }
        this.reset();
        DeliveryService deliveryService = ((ForagerPaperPlugin)this.plugin).deliveries();
        for (Map.Entry<String, UUID> entry : this.deposits.entrySet()) {
            deliveryService.enqueue("sigil-refund-" + UUID.randomUUID(), entry.getValue(), this.items.create("deepvault_sigil"));
        }
        this.deposits.clear();
        this.beaconLocations.clear();
        this.save();
        ((ForagerPaperPlugin)this.plugin).placedVisuals().restoreLoaded();
    }

    public void reset() {
        this.releaseTickets();
        this.recoverStaleActors();
        this.participants.clear();
        if (this.bar != null) {
            this.bar.removeAll();
            this.bar = null;
        }
        this.startFailed = false;
        this.abilityClock = 0;
        this.save();
    }

    public String status() {
        return "Arena " + (this.arena == null ? "not set" : this.key(this.arena)) + " | Sigils " + this.deposits.size() + "/6 | Conduits " + this.conduitsRemaining() + "/6 | " + (this.victory ? "victory" : (this.active() ? "active" : (this.startFailed ? "start failed; inspect the log and reset" : "dormant")));
    }

    private void announce(String message) {
        Bukkit.broadcast(Component.text(message, NamedTextColor.LIGHT_PURPLE));
    }

    private String key(Location location) {
        return location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ();
    }

    private Location parse(String encoded) {
        String[] parts = encoded.split(":");
        if (parts.length != 4 || Bukkit.getWorld(parts[0]) == null) {
            return null;
        }
        return new Location(Bukkit.getWorld(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]));
    }

    private void load() {
        if (!this.file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
        this.arena = yaml.getLocation("arena");
        this.victory = yaml.getBoolean("victory");
        this.beaconLocations.addAll(yaml.getStringList("beacons"));
        for (String id : yaml.getStringList("reward-eligible")) {
            try {
                this.rewardEligible.add(UUID.fromString(id));
            }
            catch (IllegalArgumentException ignored) {}
        }
        ConfigurationSection depositSection = yaml.getConfigurationSection("deposits");
        if (depositSection != null) {
            for (String key : depositSection.getKeys(false)) {
                try {
                    this.deposits.put(key.replace('|', ':'), UUID.fromString(depositSection.getString(key, "")));
                }
                catch (IllegalArgumentException ignored) {}
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("schema", 2);
        yaml.set("arena", this.arena);
        yaml.set("victory", this.victory);
        yaml.set("beacons", new ArrayList<>(this.beaconLocations));
        yaml.set("reward-eligible", this.rewardEligible.stream().map(UUID::toString).toList());
        this.deposits.forEach((key, id) -> yaml.set("deposits." + key.replace(':', '|'), id.toString()));
        try {
            yaml.save(this.file);
        }
        catch (IOException e) {
            this.plugin.getLogger().severe("Could not save finale: " + e.getMessage());
        }
    }
}
