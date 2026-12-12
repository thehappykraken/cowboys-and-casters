package com.skyborn.forager.paper.finale;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.campaign.CampaignService;
import com.skyborn.forager.paper.data.DeliveryService;
import com.skyborn.forager.paper.data.PlayerProfile;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.data.YamlFiles;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.world.PlacedObjectService;
import java.io.File;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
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
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Ravager;
import org.bukkit.entity.Shulker;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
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
    private final Set<String> beaconLocations = new LinkedHashSet<String>();
    private final Map<String, UUID> deposits = new LinkedHashMap<String, UUID>();
    private final Map<UUID,Double> combatCredit=new LinkedHashMap<>();
    private final Map<UUID,Double> supportCredit=new LinkedHashMap<>();
    private final Map<UUID,Long> combatTouched=new LinkedHashMap<>();
    private final Set<UUID> participants = new LinkedHashSet<UUID>();
    private final Set<UUID> rewardEligible = new LinkedHashSet<UUID>();
    private final Set<UUID> conduitIds = new LinkedHashSet<UUID>();
    private Location arena;
    private UUID sentinelId;
    private final Map<UUID,ItemDisplay> actorVisuals=new HashMap<>();
    private boolean victory;
    private final Set<String> depositTransactions=new LinkedHashSet<>();
    private String roundId=UUID.randomUUID().toString();
    private BossBar bar;
    private int abilityClock;
    private boolean startFailed;
    private boolean testing;
    private Location productionArena;
    private int countdown=-1;
    public boolean testing(){return testing;}
    public String readiness(){
        var missing=new ArrayList<>(((ForagerPaperPlugin)plugin).openProgression().blockers());
        if(arena==null)missing.add("Arena not set");
        if(deposits.size()!=6)missing.add("Beacons "+deposits.size()+"/6");
        if(arena!=null && arena.getWorld()!=null){double r=plugin.getConfig().getDouble("finale.arena-radius",42);long nearby=arena.getWorld().getNearbyEntitiesByType(Player.class,arena,r,p->eligible(p)&&p.getLocation().distanceSquared(arena)<=r*r).size();int needed=plugin.getConfig().getInt("campaign.minimum-finale-players",6);if(needed<2)missing.add("Production requires at least two players; use the isolated admin test for solo testing");if(nearby<needed)missing.add("Living explorers "+nearby+"/"+needed);}
        if(active())missing.add("Encounter already active");
        if(startFailed)missing.add("Previous spawn failed; admin reset required");
        return missing.isEmpty()?"READY":String.join("; ",missing);
    }
    public boolean requestStart(){if(testing || countdown>=0 || !readiness().equals("READY"))return false;countdown=10;announce("The Breach opens in ten seconds. Keep your party in the arena.");return true;}
    public boolean startTest(Player player){
        if(active() || countdown>=0 || testing)return false;
        productionArena=arena;testing=true;arena=player.getLocation().clone().add(player.getLocation().getDirection().setY(0).normalize().multiply(8));
        boolean started=start();if(!started){arena=productionArena;testing=false;}return started;
    }
    public void stopTest(){if(!testing)return;reset();arena=productionArena;productionArena=null;testing=false;save();}

    private final List<Chunk> arenaTickets = new ArrayList<Chunk>();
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
        load();
        ((ForagerPaperPlugin)plugin).transactions().register("beacon",(tx,payload)->{
            String[] parts=payload.split(";",2);String location=parts[1];UUID owner=UUID.fromString(parts[0]);
            if(!depositTransactions.contains(tx)){beaconLocations.add(location);deposits.put(location,owner);depositTransactions.add(tx);save();}
        });
        if (arena != null && arena.getWorld() != null) {
            arena.getChunk().load();
        }
        for (String beaconKey : beaconLocations) {
            Location location = parse(beaconKey);
            if (location == null) continue;
            location.getChunk().load();
        }
        recoverStaleActors();
        if (victory) {
            openForgeDoors();
        }
    }

    public boolean isFilledBeacon(Location location) {
        return deposits.containsKey(key(location));
    }

    private boolean eligible(Player player) {
        return !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    public boolean validBeacon(Location location) {
        return arena != null && arena.getWorld() != null && location != null && arena.getWorld().equals(location.getWorld()) && location.distanceSquared(arena) <= Math.pow(plugin.getConfig().getDouble("finale.arena-radius", 42.0), 2.0) && "sigil_beacon".equals(objects.get(location));
    }

    public void setArena(Location location) {
        if (active() || !deposits.isEmpty()) {
            throw new IllegalArgumentException("Use /forager finale clear to refund deposits before moving the arena.");
        }
        beaconLocations.clear();
        arena = location.getBlock().getLocation().add(0.5, 0.0, 0.5);
        save();
    }

    public Location arena() {
        return arena;
    }

    public boolean victory() {
        return victory;
    }

    public int deposits() {
        return deposits.size();
    }

    public int conduitsRemaining() {
        return (int)conduitIds.stream().map(Bukkit::getEntity).filter(entity -> {
            LivingEntity living;
            return entity instanceof LivingEntity && (living = (LivingEntity)entity).isValid() && !living.isDead();
        }).count();
    }

    public boolean active() {
        LivingEntity living;
        Entity entity = sentinelId == null ? null : Bukkit.getEntity(sentinelId);
        return entity instanceof LivingEntity && (living = (LivingEntity)entity).isValid() && !living.isDead();
    }

    public boolean deposit(Player player, Location location, ItemStack stack) {
        String beaconKey = key(location);
        if (!"sigil_beacon".equals(objects.get(location))) {
            return false;
        }
        if (!campaign.has("sealed_depths")) {
            player.sendMessage(Component.text("The Sigil Beacons remain dormant until the excavation opens the sealed depths.", NamedTextColor.GRAY));
            return true;
        }
        if (!validBeacon(location)) {
            player.sendMessage(Component.text("Place this Beacon inside the configured finale arena.", NamedTextColor.RED));
            return true;
        }
        if (deposits.size() >= 6) { player.sendMessage("Six Beacons are prepared. Activate the Breach Plinth when ready.");return true; }
        if (testing || active()) {
            player.sendMessage(Component.text("The Beacons are already spent.", NamedTextColor.GRAY));
            return true;
        }
        if (!eligible(player)) {
            player.sendMessage(Component.text("Only living Survival or Adventure explorers may offer Sigils.", NamedTextColor.RED));
            return true;
        }
        if (!items.is(stack, "deepvault_sigil")) {
            player.sendMessage(Component.text("Insert one Deepvault Sigil.", NamedTextColor.LIGHT_PURPLE));
            return true;
        }
        if (deposits.containsKey(beaconKey)) {
            player.sendMessage(Component.text("This Beacon is already filled.", NamedTextColor.RED));
            return true;
        }
        if(!((ForagerPaperPlugin)plugin).transactions().execute(player,Map.of("deepvault_sigil",1),List.of(),"beacon",player.getUniqueId()+";"+beaconKey))return true;
        player.getWorld().playSound(location, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.25f);
        player.getWorld().spawnParticle(Particle.REVERSE_PORTAL, location.clone().add(0.5, 1.2, 0.5), 90, 0.4, 0.8, 0.4, 0.02);
        announce("A Sigil Beacon awakens: " + deposits.size() + "/6. " + "Any explorer may prepare remaining Beacons. Activate the Plinth when ready.");
        save();
        ((ForagerPaperPlugin)plugin).placedVisuals().ensure(location, "sigil_beacon");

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
        double effective;
        double configured = plugin.getConfig().getDouble(path, fallback);
        if (configured != (effective = effectiveHealth(configured, fallback, cap))) {
            plugin.getLogger().warning(path + "=" + configured + " is outside the server's health range; using " + effective + ".");
        }
        return effective;
    }

    public boolean start() {
        if (startFailed || active() || arena==null || arena.getWorld()==null) return false;
        if (!testing && !readiness().equals("READY")) return false;
        List<Location> beaconPoints;
        if(testing){beaconPoints=new ArrayList<>();for(int i=0;i<6;i++){double angle=i*Math.PI/3;beaconPoints.add(arena.clone().add(Math.cos(angle)*8,0,Math.sin(angle)*8));}}
        else{beaconPoints=deposits.keySet().stream().map(this::parse).toList();if(beaconPoints.stream().anyMatch(location->!validBeacon(location)))return false;}
        double healthCap = serverHealthCap();
        double sentinelHealth = healthSetting("finale.sentinel-health", 1024.0, healthCap);
        double conduitHealth = healthSetting("finale.conduit-health", 100.0, healthCap);
        ArrayList<Entity> spawned = new ArrayList<Entity>();
        participants.clear();combatCredit.clear();supportCredit.clear();combatTouched.clear();
        conduitIds.clear();
        abilityClock = 0;
        try {
            for (int i = -3; i <= 3; ++i) {
                for (int j = -3; j <= 3; ++j) {
                    Chunk chunk = arena.getWorld().getChunkAt((arena.getBlockX() >> 4) + i, (arena.getBlockZ() >> 4) + j);
                    if (!chunk.addPluginChunkTicket(plugin)) continue;
                    arenaTickets.add(chunk);
                }
            }
            for (Location beaconPoint : beaconPoints) {
                spawnConduit(beaconPoint.clone().add(0.5, 1.0, 0.5), conduitHealth, spawned);
            }
            Ravager ravagerEntity = arena.getWorld().spawn(arena, Ravager.class, ravager -> {
                spawned.add(ravager);
                ravager.getPersistentDataContainer().set(keys.finaleActor, PersistentDataType.STRING, "sentinel");
                ravager.customName(Component.text("Breach Sentinel", NamedTextColor.DARK_PURPLE));
                ravager.setCustomNameVisible(false);
                ravager.setPersistent(true);
                applyHealth(ravager, sentinelHealth);
                ravager.setRemoveWhenFarAway(false);
                ravager.setInvisible(true);
                var size=ravager.getAttribute(Attribute.SCALE);if(size!=null)size.setBaseValue(1.45);
            });
            if (!ravagerEntity.isValid()) {
                throw new IllegalStateException("Sentinel spawn was cancelled");
            }
            sentinelId = ravagerEntity.getUniqueId();
            spawnVisual(ravagerEntity, "sentinel_entity", new Vector3f(3.2f/1.5f), spawned);
            bar = Bukkit.createBossBar("Breach Sentinel | Conduits 6/6", BarColor.PURPLE, BarStyle.SEGMENTED_6, new BarFlag[0]);
            if(!testing)campaign.advance("finale");
            save();
        }
        catch (RuntimeException failure) {
            startFailed = true;
            for (Entity entity : spawned.reversed()) {
                entity.remove();
            }
            sentinelId = null;
            conduitIds.clear();
            participants.clear();
            releaseTickets();
            if (bar != null) {
                bar.removeAll();
                bar = null;
            }
            plugin.getLogger().log(Level.SEVERE, "Finale start failed. Removed encounter actors and retained Sigils. Fix the cause, then run /forager finale reset.", failure);
            announce("The Breach could not open. An admin can inspect the server log and reset the encounter.");
            return false;
        }
        announce("The Breach Sentinel rises. Destroy all six conduits before striking its core!");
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
            shulker.getPersistentDataContainer().set(keys.finaleActor, PersistentDataType.STRING, "conduit");
            shulker.setAI(false);
            shulker.setInvisible(true);
            shulker.setPersistent(true);
            applyHealth(shulker, health);
        });
        if (!conduit.isValid()) {
            throw new IllegalStateException("Conduit spawn was cancelled");
        }
        conduitIds.add(conduit.getUniqueId());
        spawnVisual(conduit, "conduit_entity", new Vector3f(1.25f, 1.25f, 1.25f), spawned);
    }

    private void spawnVisual(LivingEntity owner, String itemId, Vector3f scale, List<Entity> spawned) {
        ItemDisplay visual = owner.getWorld().spawn(upright(owner.getLocation()), ItemDisplay.class, itemDisplay -> {
            ItemStack itemStack;
            spawned.add(itemDisplay);
            try {
                itemStack = items.create(itemId);
            }
            catch (IllegalArgumentException illegalArgumentException) {
                itemStack = items.create(itemId.equals("sentinel_entity") ? "sentinel_shard" : "sigil_beacon");
            }
            itemDisplay.setItemStack(itemStack);
            itemDisplay.setTeleportDuration(1);
            itemDisplay.setPersistent(false);
            itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            itemDisplay.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), scale, new Quaternionf()));
            itemDisplay.getPersistentDataContainer().set(keys.finaleActor, PersistentDataType.STRING, ("visual:" + String.valueOf(owner.getUniqueId())));
        });
        actorVisuals.put(owner.getUniqueId(),visual);
        if (!visual.isValid()) {
            throw new IllegalStateException("Could not attach " + itemId + " display");
        }
    }

    private static Location upright(Location location) { location.setPitch(0); return location; }
    public void tickVisuals() {
        actorVisuals.entrySet().removeIf(entry -> {
            var actor=Bukkit.getEntity(entry.getKey());var display=entry.getValue();
            if(actor==null || !actor.isValid() || !display.isValid()){display.remove();return true;}
            display.teleport(upright(actor.getLocation()));return false;
        });
    }
    public void tick() {
        if (!active()) {
            if(countdown>=0){if(!readiness().equals("READY")){countdown=-1;announce("Breach countdown cancelled: "+readiness());}else if(--countdown==0){countdown=-1;start();if(active())return;}else{for(Player p:arena.getWorld().getNearbyEntitiesByType(Player.class,arena,plugin.getConfig().getDouble("finale.arena-radius",42)))p.sendActionBar(Component.text("Breach activation: "+countdown+" seconds"));}}
            if (bar != null) {
                bar.removeAll();
                bar = null;
            }
            return;
        }
        LivingEntity sentinel = (LivingEntity)Bukkit.getEntity(sentinelId);
        int conduits = conduitsRemaining();
        if (bar == null) {
            bar = Bukkit.createBossBar("Breach Sentinel", BarColor.PURPLE, BarStyle.SEGMENTED_6, new BarFlag[0]);
        }
        bar.setTitle(((testing?"TEST | ":"") + (conduits > 0 ? "Breach Sentinel | Conduits " + conduits + "/6" : "Breach Sentinel | Core exposed")));
        bar.setProgress(Math.max(0.0, Math.min(1.0, sentinel.getHealth() / sentinel.getMaxHealth())));
        double radius = plugin.getConfig().getDouble("finale.arena-radius", 42.0);
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean inArena = eligible(player) && player.getWorld().equals(arena.getWorld()) && player.getLocation().distanceSquared(arena) <= radius * radius;
            if (inArena) {
                bar.addPlayer(player);
                // Presence shows the bar; damage/support events establish reward participation.
                continue;
            }
            bar.removePlayer(player);
        }
        int intervalSeconds = sentinel.getHealth() <= sentinel.getMaxHealth() * 0.5 ? plugin.getConfig().getInt("finale.enraged-ability-interval-seconds", 4) : plugin.getConfig().getInt("finale.ability-interval-seconds", 6);
        if (++abilityClock % Math.max(1, intervalSeconds) == 0) {
            castSentinelAbility(sentinel);
        }
    }

    private void castSentinelAbility(LivingEntity sentinel) {
        List<Player> targets = sentinel.getWorld().getNearbyEntitiesByType(Player.class, sentinel.getLocation(), 32.0).stream().filter(this::eligible).toList();
        if (targets.isEmpty()) {
            return;
        }
        Player target = targets.get(ThreadLocalRandom.current().nextInt(targets.size()));
        switch (ThreadLocalRandom.current().nextInt(4)) {
            case 0: {
                sentinel.getWorld().strikeLightningEffect(target.getLocation());
                target.damage(9.0, sentinel);
                break;
            }
            case 1: {
                for (Player nearby : targets) {
                    if (!(nearby.getLocation().distanceSquared(sentinel.getLocation()) < 64.0)) continue;
                    nearby.damage(7.0, sentinel);
                    nearby.setVelocity(nearby.getLocation().toVector().subtract(sentinel.getLocation().toVector()).normalize().multiply(2).setY(0.65));
                }
                break;
            }
            case 2: {
                target.setFireTicks(100);
                target.getWorld().spawnParticle(Particle.FLAME, target.getLocation(), 100, 1.0, 1.0, 1.0, 0.03);
                break;
            }
            default: {
                for (Player listener : targets) {
                    listener.getWorld().spawnParticle(Particle.SONIC_BOOM, listener.getLocation().add(0.0, 1.0, 0.0), 1);
                }
                target.damage(12.0, sentinel);
            }
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        String actorType = event.getEntity().getPersistentDataContainer().get(keys.finaleActor, PersistentDataType.STRING);
        if (actorType == null) {
            return;
        }
        Entity entity = event.getDamager();
        if(entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter)entity=shooter;
        Player attacker = entity instanceof Player ? (Player)entity : null;

        if (actorType.equals("sentinel") && conduitsRemaining() > 0) {
            event.setCancelled(true);
            if (attacker != null) {
                attacker.sendActionBar(Component.text("The conduits shield the Sentinel.", NamedTextColor.LIGHT_PURPLE));
            }
        }
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void recordCombat(EntityDamageByEntityEvent event){
        if(!active()||event.getFinalDamage()<=0)return;
        String actor=event.getEntity().getPersistentDataContainer().get(keys.finaleActor,PersistentDataType.STRING);
        Entity source=event.getDamager();if(source instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter)source=shooter;
        if(("sentinel".equals(actor)||"conduit".equals(actor))&&source instanceof Player p && eligible(p)){
            double health=event.getEntity() instanceof LivingEntity living?living.getHealth():event.getFinalDamage();
            combatCredit.merge(p.getUniqueId(),Math.min(health,event.getFinalDamage()),Double::sum);combatTouched.put(p.getUniqueId(),System.currentTimeMillis());
            if(combatCredit.get(p.getUniqueId())>=plugin.getConfig().getDouble("finale.minimum-participation-damage",10))participants.add(p.getUniqueId());
        }
        if(event.getEntity() instanceof Player p && source.getPersistentDataContainer().has(keys.finaleActor,PersistentDataType.STRING))combatTouched.put(p.getUniqueId(),System.currentTimeMillis());
    }
    public void support(Player caster,Player healed,double restored){
        if(!active()||restored<=0||!eligible(caster)||!eligible(healed)||!caster.getWorld().equals(arena.getWorld())||caster.getLocation().distanceSquared(arena)>Math.pow(plugin.getConfig().getDouble("finale.arena-radius",42),2))return;
        if(System.currentTimeMillis()-combatTouched.getOrDefault(healed.getUniqueId(),0L)>30000)return;
        supportCredit.merge(caster.getUniqueId(),restored,Double::sum);
        if(supportCredit.get(caster.getUniqueId())>=plugin.getConfig().getDouble("finale.minimum-participation-healing",5))participants.add(caster.getUniqueId());
    }

    @EventHandler
    public void onAnyDamage(EntityDamageEvent event) {
        String actorType = event.getEntity().getPersistentDataContainer().get(keys.finaleActor, PersistentDataType.STRING);
        if ("sentinel".equals(actorType) && conduitsRemaining() > 0) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        String actorType = event.getEntity().getPersistentDataContainer().get(keys.finaleActor, PersistentDataType.STRING);
        if (actorType == null) {
            return;
        }
        event.getEntity().getPassengers().forEach(Entity::remove);
        event.getDrops().clear();
        event.setDroppedExp(0);
        if (actorType.equals("conduit")) {
            conduitIds.remove(event.getEntity().getUniqueId());
            announce((conduitsRemaining() == 0 ? "The shield shatters. Strike the Sentinel!" : "Conduit shattered. " + conduitsRemaining() + " remain."));
            save();
        }
        if (actorType.equals("sentinel")) {
            complete();
        }
    }

    private void complete() {
        if(testing){announce("TEST encounter completed. No production progress or rewards changed.");stopTest();return;}
        releaseTickets();
        boolean repeat=victory;
        victory = true;
        if (bar != null) {
            bar.removeAll();
            bar = null;
        }
        LinkedHashSet<UUID> credited = new LinkedHashSet<UUID>(participants);
        // Depositing alone is not combat participation.
        deposits.clear();beaconLocations.clear();roundId=UUID.randomUUID().toString();
        for(UUID id:credited){var player=Bukkit.getPlayer(id);if(player!=null)((ForagerPaperPlugin)plugin).openProgression().earn(player,"finale/breach_broken");}
        if(repeat){String day=LocalDate.now(ZoneOffset.UTC).toString();for(UUID id:credited){var profile=profiles.get(id);String receipt="finale-repeat:"+day;if(profile.rewards().contains("chapter1:awaken_the_forge") && profile.rewards().add(receipt)){((ForagerPaperPlugin)plugin).deliveries().enqueue("finale-repeat-"+id+"-"+day,id,items.create("sentinel_shard"));profiles.save(profile);}}}
        rewardEligible.addAll(credited);
        save();
        queueRewards();
        campaign.advance("complete");
        for (UUID participantId : credited) {
            Player player = Bukkit.getPlayer(participantId);
            if (player == null) continue;
            claimReward(player);
        }
        openForgeDoors();
        announce("AWAKEN THE FORGE. The Breach Sentinel falls, and the ancient forge opens forever.");
        save();
    }

    private void queueRewards() {
        DeliveryService deliveries = ((ForagerPaperPlugin)plugin).deliveries();
        for (UUID id : rewardEligible) {
            PlayerProfile profile = profiles.get(id);
            if (profile.rewards().contains("chapter1:awaken_the_forge")) continue;
            deliveries.enqueue("finale-" + String.valueOf(id) + "-diamonds", id, new ItemStack(Material.DIAMOND, Math.min(64, Math.max(1, plugin.getConfig().getInt("campaign.diamond-reward", 25)))));
            deliveries.enqueue("finale-" + String.valueOf(id) + "-shard", id, items.create("sentinel_shard"));
        }
    }

    public boolean claimReward(Player player) {
        if (!victory || !rewardEligible.contains(player.getUniqueId())) return false;
        queueRewards();
        var profile = profiles.get(player.getUniqueId());
        if (!profile.rewards().add("chapter1:awaken_the_forge")) return false;
        profile.grantKnowledge(plugin.getConfig().getInt("campaign.knowledge-reward", 50));
        profiles.save(profile);
        var deliveries=((ForagerPaperPlugin)plugin).deliveries();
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

    private void giveOrDrop(Player player, ItemStack stack) {
        player.getInventory().addItem(new ItemStack[]{stack}).values().forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    public void openForgeDoors() {
        for (Map.Entry<String, String> entry : objects.all().entrySet()) {
            Location location;
            if (!entry.getValue().equals("forge_doors") || (location = parse(entry.getKey())) == null) continue;
            location.getChunk().load();
            for (int i = -2; i <= 1; ++i) {
                for (int j = 0; j < 6; ++j) {
                    if (location.clone().add(i, j, 0.0).getBlock().getType() != Material.BARRIER) continue;
                    location.clone().add(i, j, 0.0).getBlock().setType(Material.AIR);
                }
            }
            for (ItemDisplay doorDisplay : location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, location, 8.0, itemDisplay -> "forge_doors".equals(itemDisplay.getPersistentDataContainer().get(keys.placedObject, PersistentDataType.STRING)))) {
                doorDisplay.remove();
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
            if (!entity.getPersistentDataContainer().has(keys.finaleActor, PersistentDataType.STRING)) continue;
            String actorType = entity.getPersistentDataContainer().get(keys.finaleActor, PersistentDataType.STRING);
            if (entity.getUniqueId().equals(sentinelId) || conduitIds.contains(entity.getUniqueId()) || actorType.startsWith("visual:") && active()) continue;
            entity.remove();
        }
    }

    private void releaseTickets() {
        for (Chunk chunk : arenaTickets) {
            chunk.removePluginChunkTicket(plugin);
        }
        arenaTickets.clear();
    }

    public void clearDeposits() {
        if(testing)throw new IllegalArgumentException("Stop the test encounter first");
        reset();
        DeliveryService deliveries = ((ForagerPaperPlugin)plugin).deliveries();
        for (Map.Entry<String, UUID> entry : deposits.entrySet()) {
            deliveries.enqueue("sigil-refund-" + roundId + "-" + entry.getKey().replace(':','_'), entry.getValue(), items.create("deepvault_sigil"));
        }
        deposits.clear();
        beaconLocations.clear();
        roundId=UUID.randomUUID().toString();
        save();
        ((ForagerPaperPlugin)plugin).placedVisuals().restoreLoaded();
    }

    public void reset() {
        countdown=-1;
        releaseTickets();
        recoverStaleActors();
        participants.clear();
        if (bar != null) {
            bar.removeAll();
            bar = null;
        }
        startFailed = false;
        abilityClock = 0;
        save();
    }

    public String status() {
        return (testing?"TEST | ":"") + "Arena " + (arena == null ? "not set" : key(arena)) + " | Sigils " + deposits.size() + "/6 | Conduits " + conduitsRemaining() + "/6 | " + (victory ? "victory" : (active() ? "active" : (startFailed ? "start failed; inspect the log and reset" : "dormant")));
    }

    private void announce(String message) {
        Bukkit.broadcast(Component.text(message, NamedTextColor.LIGHT_PURPLE));
    }

    private String key(Location location) {
        return location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ();
    }

    private Location parse(String text) {
        String[] parts = text.split(":");
        if (parts.length != 4 || Bukkit.getWorld(parts[0]) == null) {
            return null;
        }
        return new Location(Bukkit.getWorld(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]));
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        arena = yaml.getLocation("arena");
        victory = yaml.getBoolean("victory");
        roundId=yaml.getString("round-id",roundId);
        depositTransactions.addAll(yaml.getStringList("deposit-transactions"));
        beaconLocations.addAll(yaml.getStringList("beacons"));
        for (Object id : yaml.getStringList("reward-eligible")) {
            try {
                rewardEligible.add(UUID.fromString((String)id));
            }
            catch (IllegalArgumentException illegalArgumentException) {}
        }
        ConfigurationSection depositSection = yaml.getConfigurationSection("deposits");
        if (depositSection != null) {
            for (String locationKey : depositSection.getKeys(false)) {
                try {
                    deposits.put(locationKey.replace('|', ':'), UUID.fromString(depositSection.getString(locationKey, "")));
                }
                catch (IllegalArgumentException illegalArgumentException) {}
            }
        }
    }

    public void save() {
        if(testing)return;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("schema", 3);
        yaml.set("round-id",roundId);
        yaml.set("deposit-transactions",new ArrayList<>(depositTransactions));
        yaml.set("arena", testing?productionArena:arena);
        yaml.set("victory", victory);
        yaml.set("beacons", new ArrayList<String>(beaconLocations));
        yaml.set("reward-eligible", rewardEligible.stream().map(UUID::toString).toList());
        deposits.forEach((locationKey, depositor) -> yaml.set("deposits." + locationKey.replace(':', '|'), depositor.toString()));
        YamlFiles.save(yaml,file);
    }
}
