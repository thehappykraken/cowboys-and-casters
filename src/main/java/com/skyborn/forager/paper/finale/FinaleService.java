package com.skyborn.forager.paper.finale;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.world.PlacedObjectService;
import com.skyborn.forager.paper.campaign.CampaignService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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

public final class FinaleService implements Listener {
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

    public FinaleService(Plugin plugin, Keys keys, ForagerItems items, ProfileRepository profiles, PlacedObjectService objects, CampaignService campaign) {
        this.plugin = plugin; this.keys = keys; this.items = items; this.profiles = profiles; this.objects = objects; this.campaign = campaign; this.file = new File(plugin.getDataFolder(), "finale.yml");
        load();
        if (arena != null && arena.getWorld() != null) arena.getChunk().load();
        for (String location : beaconLocations) { Location beacon = parse(location); if (beacon != null) beacon.getChunk().load(); }
        recoverStaleActors(); if (victory) openForgeDoors();
    }

    public boolean isFilledBeacon(Location location) { return deposits.containsKey(key(location)); }
    private boolean eligible(Player player) { return !player.isDead() && (player.getGameMode()==org.bukkit.GameMode.SURVIVAL || player.getGameMode()==org.bukkit.GameMode.ADVENTURE); }
    private boolean validBeacon(Location beacon) { return arena != null && beacon != null && beacon.getWorld().equals(arena.getWorld()) && beacon.distanceSquared(arena) <= Math.pow(plugin.getConfig().getDouble("finale.arena-radius",42),2) && "sigil_beacon".equals(objects.get(beacon)); }
    public void setArena(Location location) {
        if (active() || !deposits.isEmpty()) throw new IllegalArgumentException("Use /forager finale clear to refund deposits before moving the arena.");
        beaconLocations.clear(); arena = location.getBlock().getLocation().add(0.5, 0, 0.5); save(); }
    public Location arena() { return arena; }
    public boolean victory() { return victory; }
    public int deposits() { return deposits.size(); }
    public int conduitsRemaining() { return (int) conduitIds.stream().map(Bukkit::getEntity).filter(entity -> entity instanceof LivingEntity living && living.isValid() && !living.isDead()).count(); }
    public boolean active() { Entity entity = sentinelId == null ? null : Bukkit.getEntity(sentinelId); return entity instanceof LivingEntity living && living.isValid() && !living.isDead(); }

    public boolean deposit(Player player, Location beacon, ItemStack held) {
        String locationKey = key(beacon);
        if (!"sigil_beacon".equals(objects.get(beacon))) return false;
        if (!campaign.has("sealed_depths")) { player.sendMessage(Component.text("The Sigil Beacons remain dormant until the excavation opens the sealed depths.", NamedTextColor.GRAY)); return true; }
        if (!validBeacon(beacon)) { player.sendMessage(Component.text("Place this Beacon inside the configured finale arena.",NamedTextColor.RED)); return true; }
        if (deposits.size() >= 6) { start(); return true; }
        if (victory || active()) { player.sendMessage(Component.text("The Beacons are already spent.", NamedTextColor.GRAY)); return true; }
        if (!eligible(player)) { player.sendMessage(Component.text("Only living Survival or Adventure explorers may offer Sigils.",NamedTextColor.RED)); return true; }
        if (!items.is(held, "deepvault_sigil")) { player.sendMessage(Component.text("Insert one Deepvault Sigil.", NamedTextColor.LIGHT_PURPLE)); return true; }
        if (deposits.containsKey(locationKey)) { player.sendMessage(Component.text("This Beacon is already filled.", NamedTextColor.RED)); return true; }
        if (deposits.containsValue(player.getUniqueId())) { player.sendMessage(Component.text("You have already filled a Beacon. Another explorer must answer.", NamedTextColor.RED)); return true; }
        beaconLocations.add(locationKey); deposits.put(locationKey, player.getUniqueId()); held.setAmount(held.getAmount() - 1);
        player.getWorld().playSound(beacon, Sound.BLOCK_BEACON_ACTIVATE, 1, 1.25f);
        player.getWorld().spawnParticle(Particle.REVERSE_PORTAL, beacon.clone().add(0.5, 1.2, 0.5), 90, 0.4, 0.8, 0.4, 0.02);
        announce("A Sigil Beacon awakens: " + deposits.size() + "/6. Each remaining Sigil must be offered by a different explorer.");
        save();
        ((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).placedVisuals().ensure(beacon,"sigil_beacon");
        if (deposits.size() == 6) start();
        return true;
    }

    public boolean start() {
        if (active() || victory || !campaign.has("sealed_depths") || deposits.size() != 6 || arena == null) return false;
        if (deposits.values().stream().distinct().count()!=6 || deposits.keySet().stream().map(this::parse).anyMatch(location -> !validBeacon(location))) return false;
        int nearby = (int) arena.getWorld().getNearbyEntitiesByType(Player.class, arena, plugin.getConfig().getDouble("finale.arena-radius", 42), player -> eligible(player) && player.getLocation().distanceSquared(arena)<=Math.pow(plugin.getConfig().getDouble("finale.arena-radius",42),2)).size();
        if (nearby < plugin.getConfig().getInt("campaign.minimum-finale-players", 6)) { announce("The six Sigils answer, but the Breach waits for six living explorers in the chamber."); return false; }
        participants.clear(); conduitIds.clear();
        campaign.advance("finale");
        for (int x=-3;x<=3;x++) for (int z=-3;z<=3;z++) arena.getWorld().getChunkAt((arena.getBlockX()>>4)+x,(arena.getBlockZ()>>4)+z).addPluginChunkTicket(plugin);
        List<Location> positions = deposits.keySet().stream().map(this::parse).filter(java.util.Objects::nonNull).limit(6).toList();
        for (int i = 0; i < 6; i++) spawnConduit(i < positions.size() ? positions.get(i).clone().add(0.5, 1, 0.5) : ring(i, 12));
        Ravager sentinel = arena.getWorld().spawn(arena, Ravager.class, boss -> {
            boss.getPersistentDataContainer().set(keys.finaleActor, PersistentDataType.STRING, "sentinel");
            boss.customName(Component.text("Breach Sentinel", NamedTextColor.DARK_PURPLE)); boss.setCustomNameVisible(false); boss.setPersistent(true);
            AttributeInstance maxHealth = boss.getAttribute(Attribute.MAX_HEALTH); if (maxHealth != null) maxHealth.setBaseValue(plugin.getConfig().getDouble("finale.sentinel-health", 1600));
            boss.setHealth(plugin.getConfig().getDouble("finale.sentinel-health", 1600)); boss.setRemoveWhenFarAway(false); boss.setInvisible(true);
        });
        sentinelId = sentinel.getUniqueId();
        spawnVisual(sentinel, "sentinel_entity", new Vector3f(1, 1, 1));
        bar = Bukkit.createBossBar("Breach Sentinel | Conduits 6/6", BarColor.PURPLE, BarStyle.SEGMENTED_6);
        announce("The Breach Sentinel rises. Destroy all six conduits before striking its core!");
        save(); return true;
    }

    private void spawnConduit(Location location) {
        Shulker conduit = location.getWorld().spawn(location, Shulker.class, entity -> {
            entity.getPersistentDataContainer().set(keys.finaleActor, PersistentDataType.STRING, "conduit"); entity.setAI(false); entity.setInvisible(true); entity.setPersistent(true);
            AttributeInstance health = entity.getAttribute(Attribute.MAX_HEALTH); if (health != null) health.setBaseValue(plugin.getConfig().getDouble("finale.conduit-health", 100));
            entity.setHealth(plugin.getConfig().getDouble("finale.conduit-health", 100));
        });
        conduitIds.add(conduit.getUniqueId()); spawnVisual(conduit, "conduit_entity", new Vector3f(1.25f, 1.25f, 1.25f));
    }

    private void spawnVisual(LivingEntity carrier, String model, Vector3f scale) {
        ItemDisplay display = carrier.getWorld().spawn(carrier.getLocation(), ItemDisplay.class, entity -> {
            ItemStack item; try { item = items.create(model); } catch (IllegalArgumentException ignored) { item = items.create(model.equals("sentinel_entity") ? "sentinel_shard" : "sigil_beacon"); }
            entity.setItemStack(item); entity.setPersistent(false); entity.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), scale, new Quaternionf()));
            entity.getPersistentDataContainer().set(keys.finaleActor, PersistentDataType.STRING, "visual:" + carrier.getUniqueId());
        });
        carrier.addPassenger(display);
    }

    public void tick() {
        if (!active()) { if (!victory && deposits.size()==6 && ++abilityClock % 5 == 0) start(); if (bar != null) { bar.removeAll(); bar = null; } return; }
        LivingEntity sentinel = (LivingEntity) Bukkit.getEntity(sentinelId);
        int conduits = conduitsRemaining();
        if (bar == null) bar = Bukkit.createBossBar("Breach Sentinel", BarColor.PURPLE, BarStyle.SEGMENTED_6);
        bar.setTitle(conduits > 0 ? "Breach Sentinel | Conduits " + conduits + "/6" : "Breach Sentinel | Core exposed");
        bar.setProgress(Math.max(0, Math.min(1, sentinel.getHealth() / plugin.getConfig().getDouble("finale.sentinel-health", 1600))));
        double radius = plugin.getConfig().getDouble("finale.arena-radius", 42);
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean inside = eligible(player) && player.getWorld().equals(arena.getWorld()) && player.getLocation().distanceSquared(arena) <= radius * radius;
            if (inside) { bar.addPlayer(player); participants.add(player.getUniqueId()); } else bar.removePlayer(player);
        }
        int interval = sentinel.getHealth() <= sentinel.getMaxHealth() * 0.5
                ? plugin.getConfig().getInt("finale.enraged-ability-interval-seconds", 4)
                : plugin.getConfig().getInt("finale.ability-interval-seconds", 6);
        if (++abilityClock % Math.max(1, interval) == 0) castSentinelAbility(sentinel);
    }

    private void castSentinelAbility(LivingEntity sentinel) {
        List<Player> targets = sentinel.getWorld().getNearbyEntitiesByType(Player.class, sentinel.getLocation(), 32).stream().filter(this::eligible).toList();
        if (targets.isEmpty()) return;
        Player target = targets.get(ThreadLocalRandom.current().nextInt(targets.size()));
        switch (ThreadLocalRandom.current().nextInt(4)) {
            case 0 -> { sentinel.getWorld().strikeLightningEffect(target.getLocation()); target.damage(9, sentinel); }
            case 1 -> { for (Player player : targets) if (player.getLocation().distanceSquared(sentinel.getLocation()) < 64) { player.damage(7, sentinel); player.setVelocity(player.getLocation().toVector().subtract(sentinel.getLocation().toVector()).normalize().multiply(2).setY(0.65)); } }
            case 2 -> { target.setFireTicks(100); target.getWorld().spawnParticle(Particle.FLAME, target.getLocation(), 100, 1, 1, 1, 0.03); }
            default -> { for (Player player : targets) player.getWorld().spawnParticle(Particle.SONIC_BOOM, player.getLocation().add(0, 1, 0), 1); target.damage(12, sentinel); }
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        String actor = event.getEntity().getPersistentDataContainer().get(keys.finaleActor, PersistentDataType.STRING);
        if (actor == null) return;
        Player player = event.getDamager() instanceof Player p ? p : null;
        if (player != null && eligible(player)) participants.add(player.getUniqueId());
        if (actor.equals("sentinel") && conduitsRemaining() > 0) { event.setCancelled(true); if (player != null) player.sendActionBar(Component.text("The conduits shield the Sentinel.", NamedTextColor.LIGHT_PURPLE)); }
    }

    @EventHandler
    public void onAnyDamage(EntityDamageEvent event) {
        String actor = event.getEntity().getPersistentDataContainer().get(keys.finaleActor, PersistentDataType.STRING);
        if ("sentinel".equals(actor) && conduitsRemaining() > 0) event.setCancelled(true);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        String actor = event.getEntity().getPersistentDataContainer().get(keys.finaleActor, PersistentDataType.STRING);
        if (actor == null) return;
        event.getEntity().getPassengers().forEach(Entity::remove);
        event.getDrops().clear(); event.setDroppedExp(0);
        if (actor.equals("conduit")) { conduitIds.remove(event.getEntity().getUniqueId()); announce(conduitsRemaining() == 0 ? "The shield shatters. Strike the Sentinel!" : "Conduit shattered. " + conduitsRemaining() + " remain."); save(); }
        if (actor.equals("sentinel")) complete();
    }

    private void complete() {
        releaseTickets(); victory = true; if (bar != null) { bar.removeAll(); bar = null; }
        Set<UUID> eligible = new LinkedHashSet<>(participants); eligible.addAll(deposits.values());
        rewardEligible.addAll(eligible); save();
        queueRewards();
        campaign.advance("complete");
        for (UUID id : eligible) { Player player = Bukkit.getPlayer(id); if (player != null) claimReward(player); }
        openForgeDoors();
        announce("AWAKEN THE FORGE. The Breach Sentinel falls, and the ancient forge opens forever."); save();
    }

    private void queueRewards() {
        var deliveries=((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).deliveries();
        for (UUID id : rewardEligible) {
            var profile=profiles.get(id);
            if (profile.rewards().contains("chapter1:awaken_the_forge")) continue;
            deliveries.enqueue("finale-"+id+"-diamonds",id,new ItemStack(Material.DIAMOND,Math.min(64,Math.max(1,plugin.getConfig().getInt("campaign.diamond-reward",25)))));
            deliveries.enqueue("finale-"+id+"-shard",id,items.create("sentinel_shard"));
        }
    }
    public boolean claimReward(Player player) {
        if (!victory || !rewardEligible.contains(player.getUniqueId())) return false;
        queueRewards();
        var profile = profiles.get(player.getUniqueId());
        if (!profile.rewards().add("chapter1:awaken_the_forge")) return false;
        profile.grantKnowledge(plugin.getConfig().getInt("campaign.knowledge-reward", 50));
        profiles.save(profile);
        var deliveries=((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).deliveries();
        deliveries.claim(player);
        for (String recipe : List.of("sentinel_blade", "aurelian_sunrise", "staff_of_the_pact_keeper", "obsidian_messenger")) player.discoverRecipe(new org.bukkit.NamespacedKey(plugin, recipe));
        var advancement = Bukkit.getAdvancement(new org.bukkit.NamespacedKey("forager", "chapter1/awaken_the_forge"));
        if (advancement != null) {
            var progress = player.getAdvancementProgress(advancement);
            for (String criterion : progress.getRemainingCriteria()) progress.awardCriteria(criterion);
        }
        player.sendTitle("Awaken the Forge", "The Breach Sentinel has fallen", 20, 100, 30);
        return true;
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    public void openForgeDoors() {
        for (var entry : objects.all().entrySet()) if (entry.getValue().equals("forge_doors")) {
            Location base = parse(entry.getKey()); if (base == null) continue;
            base.getChunk().load();
            for (int x = -2; x <= 1; x++) for (int y = 0; y < 6; y++) if (base.clone().add(x, y, 0).getBlock().getType() == Material.BARRIER) base.clone().add(x, y, 0).getBlock().setType(Material.AIR);
            for (ItemDisplay display : base.getWorld().getNearbyEntitiesByType(ItemDisplay.class, base, 8, entity -> "forge_doors".equals(entity.getPersistentDataContainer().get(keys.placedObject, PersistentDataType.STRING)))) display.remove();
            base.getWorld().playSound(base, Sound.BLOCK_IRON_DOOR_OPEN, 1.5f, 0.8f);
        }
    }

    private void recoverStaleActors() {
        for (var world : Bukkit.getWorlds()) for (Entity entity : new ArrayList<>(world.getEntities())) {
            if (entity.getPersistentDataContainer().has(keys.finaleActor, PersistentDataType.STRING)) entity.remove();
        }
        sentinelId = null; conduitIds.clear();
    }

    @EventHandler public void onChunkLoad(org.bukkit.event.world.ChunkLoadEvent event) {
        for (Entity entity : event.getChunk().getEntities()) if (entity.getPersistentDataContainer().has(keys.finaleActor,PersistentDataType.STRING)) {
            String role = entity.getPersistentDataContainer().get(keys.finaleActor,PersistentDataType.STRING);
            if (entity.getUniqueId().equals(sentinelId) || conduitIds.contains(entity.getUniqueId()) || role.startsWith("visual:") && active()) continue;
            entity.remove();
        }
    }
    private void releaseTickets() {
        if (arena==null || arena.getWorld()==null) return;
        for (var chunk:arena.getWorld().getLoadedChunks()) chunk.removePluginChunkTicket(plugin);
    }
    public void clearDeposits() {
        if (victory) throw new IllegalArgumentException("Completed Chapter I deposits cannot be cleared.");
        reset(); var deliveries=((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).deliveries();
        for (var entry:deposits.entrySet()) deliveries.enqueue("sigil-refund-"+UUID.randomUUID(),entry.getValue(),items.create("deepvault_sigil"));
        deposits.clear();beaconLocations.clear();save();
        ((com.skyborn.forager.paper.ForagerPaperPlugin)plugin).placedVisuals().restoreLoaded();
    }
    public void reset() { releaseTickets(); recoverStaleActors(); for (UUID id : conduitIds) { Entity entity = Bukkit.getEntity(id); if (entity != null) entity.remove(); } conduitIds.clear(); Entity sentinel = sentinelId == null ? null : Bukkit.getEntity(sentinelId); if (sentinel != null) sentinel.remove(); sentinelId = null; participants.clear(); if (bar != null) bar.removeAll(); bar = null; save(); }
    public String status() { return "Arena " + (arena == null ? "not set" : key(arena)) + " | Sigils " + deposits.size() + "/6 | Conduits " + conduitsRemaining() + "/6 | " + (victory ? "victory" : active() ? "active" : "dormant"); }
    private Location ring(int index, double radius) { double angle = Math.PI * 2 * index / 6; return arena.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius); }
    private void announce(String message) { Bukkit.broadcast(Component.text(message, NamedTextColor.LIGHT_PURPLE)); }
    private String key(Location location) { return location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ(); }
    private Location parse(String key) { String[] values = key.split(":"); if (values.length != 4 || Bukkit.getWorld(values[0]) == null) return null; return new Location(Bukkit.getWorld(values[0]), Double.parseDouble(values[1]), Double.parseDouble(values[2]), Double.parseDouble(values[3])); }

    private void load() {
        if (!file.isFile()) return; var yaml = YamlConfiguration.loadConfiguration(file);
        arena = yaml.getLocation("arena"); victory = yaml.getBoolean("victory"); beaconLocations.addAll(yaml.getStringList("beacons"));
        for (String id : yaml.getStringList("reward-eligible")) try { rewardEligible.add(UUID.fromString(id)); } catch (IllegalArgumentException ignored) { }
        var section = yaml.getConfigurationSection("deposits"); if (section != null) for (String key : section.getKeys(false)) try { deposits.put(key.replace('|', ':'), UUID.fromString(section.getString(key, ""))); } catch (IllegalArgumentException ignored) { }
    }
    public void save() {
        var yaml = new YamlConfiguration(); yaml.set("schema", 2); yaml.set("arena", arena); yaml.set("victory", victory); yaml.set("beacons", new ArrayList<>(beaconLocations)); yaml.set("reward-eligible", rewardEligible.stream().map(UUID::toString).toList());
        deposits.forEach((key, value) -> yaml.set("deposits." + key.replace(':', '|'), value.toString()));
        try { yaml.save(file); } catch (IOException exception) { plugin.getLogger().severe("Could not save finale: " + exception.getMessage()); }
    }
}
