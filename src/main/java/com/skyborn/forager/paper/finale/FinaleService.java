package com.skyborn.forager.paper.finale;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.testing.SoloTestMode;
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
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.advancement.Advancement;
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
    private final java.util.Map<UUID,ItemDisplay> actorVisuals=new java.util.HashMap<>();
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
        var missing=new java.util.ArrayList<>(((ForagerPaperPlugin)plugin).openProgression().blockers());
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

    public FinaleService(Plugin plugin, Keys keys, ForagerItems foragerItems, ProfileRepository profileRepository, PlacedObjectService placedObjectService, CampaignService campaignService) {
        this.plugin = plugin;
        this.keys = keys;
        this.items = foragerItems;
        this.profiles = profileRepository;
        this.objects = placedObjectService;
        this.campaign = campaignService;
        this.file = new File(plugin.getDataFolder(), "finale.yml");
        this.load();
        ((ForagerPaperPlugin)plugin).transactions().register("beacon",(tx,payload)->{
            String[] parts=payload.split(";",2);String location=parts[1];UUID owner=UUID.fromString(parts[0]);
            if(!depositTransactions.contains(tx)){beaconLocations.add(location);deposits.put(location,owner);depositTransactions.add(tx);save();}
        });
        if (this.arena != null && this.arena.getWorld() != null) {
            this.arena.getChunk().load();
        }
        for (String string : this.beaconLocations) {
            Location location = this.parse(string);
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
        return (int)this.conduitIds.stream().map(Bukkit::getEntity).filter(entity -> {
            LivingEntity livingEntity;
            return entity instanceof LivingEntity && (livingEntity = (LivingEntity)entity).isValid() && !livingEntity.isDead();
        }).count();
    }

    public boolean active() {
        LivingEntity livingEntity;
        Entity entity = this.sentinelId == null ? null : Bukkit.getEntity((UUID)this.sentinelId);
        return entity instanceof LivingEntity && (livingEntity = (LivingEntity)entity).isValid() && !livingEntity.isDead();
    }

    public boolean deposit(Player player, Location location, ItemStack itemStack) {
        String string = this.key(location);
        if (!"sigil_beacon".equals(this.objects.get(location))) {
            return false;
        }
        if (!this.campaign.has("sealed_depths")) {
            player.sendMessage((Component)Component.text((String)"The Sigil Beacons remain dormant until the excavation opens the sealed depths.", (TextColor)NamedTextColor.GRAY));
            return true;
        }
        if (!this.validBeacon(location)) {
            player.sendMessage((Component)Component.text((String)"Place this Beacon inside the configured finale arena.", (TextColor)NamedTextColor.RED));
            return true;
        }
        if (this.deposits.size() >= 6) { player.sendMessage("Six Beacons are prepared. Activate the Breach Plinth when ready.");return true; }
        if (this.testing || this.active()) {
            player.sendMessage((Component)Component.text((String)"The Beacons are already spent.", (TextColor)NamedTextColor.GRAY));
            return true;
        }
        if (!this.eligible(player)) {
            player.sendMessage((Component)Component.text((String)"Only living Survival or Adventure explorers may offer Sigils.", (TextColor)NamedTextColor.RED));
            return true;
        }
        if (!this.items.is(itemStack, "deepvault_sigil")) {
            player.sendMessage((Component)Component.text((String)"Insert one Deepvault Sigil.", (TextColor)NamedTextColor.LIGHT_PURPLE));
            return true;
        }
        if (this.deposits.containsKey(string)) {
            player.sendMessage((Component)Component.text((String)"This Beacon is already filled.", (TextColor)NamedTextColor.RED));
            return true;
        }
        if(!((ForagerPaperPlugin)plugin).transactions().execute(player,Map.of("deepvault_sigil",1),List.of(),"beacon",player.getUniqueId()+";"+string))return true;
        player.getWorld().playSound(location, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.25f);
        player.getWorld().spawnParticle(Particle.REVERSE_PORTAL, location.clone().add(0.5, 1.2, 0.5), 90, 0.4, 0.8, 0.4, 0.02);
        this.announce("A Sigil Beacon awakens: " + this.deposits.size() + "/6. " + "Any explorer may prepare remaining Beacons. Activate the Plinth when ready.");
        this.save();
        ((ForagerPaperPlugin)this.plugin).placedVisuals().ensure(location, "sigil_beacon");

        return true;
    }

    public static double serverHealthCap() {
        double d = Bukkit.spigot().getSpigotConfig().getDouble("settings.attribute.maxHealth.max", 1024.0);
        return Double.isFinite(d) && d >= 1.0 ? d : 1024.0;
    }

    public static double effectiveHealth(double d, double d2, double d3) {
        return Math.min(Double.isFinite(d) && d >= 1.0 ? d : d2, d3);
    }

    private double healthSetting(String string, double d, double d2) {
        double d3;
        double d4 = this.plugin.getConfig().getDouble(string, d);
        if (d4 != (d3 = FinaleService.effectiveHealth(d4, d, d2))) {
            this.plugin.getLogger().warning(string + "=" + d4 + " is outside the server's health range; using " + d3 + ".");
        }
        return d3;
    }

    public boolean start() {
        if (this.startFailed || this.active() || this.arena==null || this.arena.getWorld()==null) return false;
        if (!testing && !readiness().equals("READY")) return false;
        List<Location> list;
        if(testing){list=new ArrayList<>();for(int i=0;i<6;i++){double angle=i*Math.PI/3;list.add(arena.clone().add(Math.cos(angle)*8,0,Math.sin(angle)*8));}}
        else{list=this.deposits.keySet().stream().map(this::parse).toList();if(list.stream().anyMatch(location->!validBeacon(location)))return false;}
        double d2 = FinaleService.serverHealthCap();
        double d3 = this.healthSetting("finale.sentinel-health", 1024.0, d2);
        double d4 = this.healthSetting("finale.conduit-health", 100.0, d2);
        ArrayList<Entity> arrayList = new ArrayList<Entity>();
        this.participants.clear();combatCredit.clear();supportCredit.clear();combatTouched.clear();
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
            for (Location location2 : list) {
                this.spawnConduit(location2.clone().add(0.5, 1.0, 0.5), d4, arrayList);
            }
            Ravager ravager2 = (Ravager)this.arena.getWorld().spawn(this.arena, Ravager.class, ravager -> {
                arrayList.add((Entity)ravager);
                ravager.getPersistentDataContainer().set(this.keys.finaleActor, PersistentDataType.STRING, "sentinel");
                ravager.customName((Component)Component.text((String)"Breach Sentinel", (TextColor)NamedTextColor.DARK_PURPLE));
                ravager.setCustomNameVisible(false);
                ravager.setPersistent(true);
                this.applyHealth((LivingEntity)ravager, d3);
                ravager.setRemoveWhenFarAway(false);
                ravager.setInvisible(true);
                var size=ravager.getAttribute(org.bukkit.attribute.Attribute.SCALE);if(size!=null)size.setBaseValue(1.45);
            });
            if (!ravager2.isValid()) {
                throw new IllegalStateException("Sentinel spawn was cancelled");
            }
            this.sentinelId = ravager2.getUniqueId();
            this.spawnVisual((LivingEntity)ravager2, "sentinel_entity", new Vector3f(3.2f/1.5f), arrayList);
            this.bar = Bukkit.createBossBar((String)"Breach Sentinel | Conduits 6/6", (BarColor)BarColor.PURPLE, (BarStyle)BarStyle.SEGMENTED_6, (BarFlag[])new BarFlag[0]);
            if(!testing)this.campaign.advance("finale");
            this.save();
        }
        catch (RuntimeException runtimeException) {
            this.startFailed = true;
            for (Entity entity : arrayList.reversed()) {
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
            this.plugin.getLogger().log(Level.SEVERE, "Finale start failed. Removed encounter actors and retained Sigils. Fix the cause, then run /forager finale reset.", runtimeException);
            this.announce("The Breach could not open. An admin can inspect the server log and reset the encounter.");
            return false;
        }
        this.announce("The Breach Sentinel rises. Destroy all six conduits before striking its core!");
        return true;
    }

    private void applyHealth(LivingEntity livingEntity, double d) {
        AttributeInstance attributeInstance = livingEntity.getAttribute(Attribute.MAX_HEALTH);
        if (attributeInstance == null) {
            throw new IllegalStateException("Encounter actor is missing its maximum health attribute");
        }
        attributeInstance.setBaseValue(d);
        livingEntity.setHealth(Math.min(d, attributeInstance.getValue()));
    }

    private void spawnConduit(Location location, double d, List<Entity> list) {
        Shulker shulker2 = (Shulker)location.getWorld().spawn(location, Shulker.class, shulker -> {
            list.add((Entity)shulker);
            shulker.getPersistentDataContainer().set(this.keys.finaleActor, PersistentDataType.STRING, "conduit");
            shulker.setAI(false);
            shulker.setInvisible(true);
            shulker.setPersistent(true);
            this.applyHealth((LivingEntity)shulker, d);
        });
        if (!shulker2.isValid()) {
            throw new IllegalStateException("Conduit spawn was cancelled");
        }
        this.conduitIds.add(shulker2.getUniqueId());
        this.spawnVisual((LivingEntity)shulker2, "conduit_entity", new Vector3f(1.25f, 1.25f, 1.25f), list);
    }

    private void spawnVisual(LivingEntity livingEntity, String string, Vector3f vector3f, List<Entity> list) {
        ItemDisplay itemDisplay2 = (ItemDisplay)livingEntity.getWorld().spawn(upright(livingEntity.getLocation()), ItemDisplay.class, itemDisplay -> {
            ItemStack itemStack;
            list.add((Entity)itemDisplay);
            try {
                itemStack = this.items.create(string);
            }
            catch (IllegalArgumentException illegalArgumentException) {
                itemStack = this.items.create(string.equals("sentinel_entity") ? "sentinel_shard" : "sigil_beacon");
            }
            itemDisplay.setItemStack(itemStack);
            itemDisplay.setTeleportDuration(1);
            itemDisplay.setPersistent(false);
            itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            itemDisplay.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), vector3f, new Quaternionf()));
            itemDisplay.getPersistentDataContainer().set(this.keys.finaleActor, PersistentDataType.STRING, ("visual:" + String.valueOf(livingEntity.getUniqueId())));
        });
        actorVisuals.put(livingEntity.getUniqueId(),itemDisplay2);
        if (!itemDisplay2.isValid()) {
            throw new IllegalStateException("Could not attach " + string + " display");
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
        int n;
        if (!this.active()) {
            if(countdown>=0){if(!readiness().equals("READY")){countdown=-1;announce("Breach countdown cancelled: "+readiness());}else if(--countdown==0){countdown=-1;start();if(active())return;}else{for(Player p:arena.getWorld().getNearbyEntitiesByType(Player.class,arena,plugin.getConfig().getDouble("finale.arena-radius",42)))p.sendActionBar(Component.text("Breach activation: "+countdown+" seconds"));}}
            if (this.bar != null) {
                this.bar.removeAll();
                this.bar = null;
            }
            return;
        }
        LivingEntity livingEntity = (LivingEntity)Bukkit.getEntity((UUID)this.sentinelId);
        int n2 = this.conduitsRemaining();
        if (this.bar == null) {
            this.bar = Bukkit.createBossBar((String)"Breach Sentinel", (BarColor)BarColor.PURPLE, (BarStyle)BarStyle.SEGMENTED_6, (BarFlag[])new BarFlag[0]);
        }
        this.bar.setTitle((String)((testing?"TEST | ":"") + (n2 > 0 ? "Breach Sentinel | Conduits " + n2 + "/6" : "Breach Sentinel | Core exposed")));
        this.bar.setProgress(Math.max(0.0, Math.min(1.0, livingEntity.getHealth() / livingEntity.getMaxHealth())));
        double d = this.plugin.getConfig().getDouble("finale.arena-radius", 42.0);
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean bl;
            boolean bl2 = bl = this.eligible(player) && player.getWorld().equals(this.arena.getWorld()) && player.getLocation().distanceSquared(this.arena) <= d * d;
            if (bl) {
                this.bar.addPlayer(player);
                // Presence shows the bar; damage/support events establish reward participation.
                continue;
            }
            this.bar.removePlayer(player);
        }
        int n3 = n = livingEntity.getHealth() <= livingEntity.getMaxHealth() * 0.5 ? this.plugin.getConfig().getInt("finale.enraged-ability-interval-seconds", 4) : this.plugin.getConfig().getInt("finale.ability-interval-seconds", 6);
        if (++this.abilityClock % Math.max(1, n) == 0) {
            this.castSentinelAbility(livingEntity);
        }
    }

    private void castSentinelAbility(LivingEntity livingEntity) {
        List<Player> list = livingEntity.getWorld().getNearbyEntitiesByType(Player.class, livingEntity.getLocation(), 32.0).stream().filter(this::eligible).toList();
        if (list.isEmpty()) {
            return;
        }
        Player player = list.get(ThreadLocalRandom.current().nextInt(list.size()));
        switch (ThreadLocalRandom.current().nextInt(4)) {
            case 0: {
                livingEntity.getWorld().strikeLightningEffect(player.getLocation());
                player.damage(9.0, (Entity)livingEntity);
                break;
            }
            case 1: {
                for (Player player2 : list) {
                    if (!(player2.getLocation().distanceSquared(livingEntity.getLocation()) < 64.0)) continue;
                    player2.damage(7.0, (Entity)livingEntity);
                    player2.setVelocity(player2.getLocation().toVector().subtract(livingEntity.getLocation().toVector()).normalize().multiply(2).setY(0.65));
                }
                break;
            }
            case 2: {
                player.setFireTicks(100);
                player.getWorld().spawnParticle(Particle.FLAME, player.getLocation(), 100, 1.0, 1.0, 1.0, 0.03);
                break;
            }
            default: {
                for (Player player3 : list) {
                    player3.getWorld().spawnParticle(Particle.SONIC_BOOM, player3.getLocation().add(0.0, 1.0, 0.0), 1);
                }
                player.damage(12.0, (Entity)livingEntity);
            }
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent entityDamageByEntityEvent) {
        Player player;
        Player player2;
        String string = (String)entityDamageByEntityEvent.getEntity().getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
        if (string == null) {
            return;
        }
        Entity entity = entityDamageByEntityEvent.getDamager();
        if(entity instanceof org.bukkit.entity.Projectile projectile && projectile.getShooter() instanceof Player shooter)entity=shooter;
        Player player3 = player2 = entity instanceof Player ? (player = (Player)entity) : null;

        if (string.equals("sentinel") && this.conduitsRemaining() > 0) {
            entityDamageByEntityEvent.setCancelled(true);
            if (player2 != null) {
                player2.sendActionBar((Component)Component.text((String)"The conduits shield the Sentinel.", (TextColor)NamedTextColor.LIGHT_PURPLE));
            }
        }
    }

    @EventHandler(priority=org.bukkit.event.EventPriority.MONITOR,ignoreCancelled=true)
    public void recordCombat(EntityDamageByEntityEvent event){
        if(!active()||event.getFinalDamage()<=0)return;
        String actor=event.getEntity().getPersistentDataContainer().get(keys.finaleActor,PersistentDataType.STRING);
        Entity source=event.getDamager();if(source instanceof org.bukkit.entity.Projectile projectile && projectile.getShooter() instanceof Entity shooter)source=shooter;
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
    public void onAnyDamage(EntityDamageEvent entityDamageEvent) {
        String string = (String)entityDamageEvent.getEntity().getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
        if ("sentinel".equals(string) && this.conduitsRemaining() > 0) {
            entityDamageEvent.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent entityDeathEvent) {
        String string = (String)entityDeathEvent.getEntity().getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
        if (string == null) {
            return;
        }
        entityDeathEvent.getEntity().getPassengers().forEach(Entity::remove);
        entityDeathEvent.getDrops().clear();
        entityDeathEvent.setDroppedExp(0);
        if (string.equals("conduit")) {
            this.conduitIds.remove(entityDeathEvent.getEntity().getUniqueId());
            this.announce((String)(this.conduitsRemaining() == 0 ? "The shield shatters. Strike the Sentinel!" : "Conduit shattered. " + this.conduitsRemaining() + " remain."));
            this.save();
        }
        if (string.equals("sentinel")) {
            this.complete();
        }
    }

    private void complete() {
        if(testing){announce("TEST encounter completed. No production progress or rewards changed.");stopTest();return;}
        this.releaseTickets();
        boolean repeat=this.victory;
        this.victory = true;
        if (this.bar != null) {
            this.bar.removeAll();
            this.bar = null;
        }
        LinkedHashSet<UUID> linkedHashSet = new LinkedHashSet<UUID>(this.participants);
        // Depositing alone is not combat participation.
        this.deposits.clear();this.beaconLocations.clear();roundId=UUID.randomUUID().toString();
        for(UUID id:linkedHashSet){var player=Bukkit.getPlayer(id);if(player!=null)((ForagerPaperPlugin)plugin).openProgression().earn(player,"finale/breach_broken");}
        if(repeat){String day=java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString();for(UUID id:linkedHashSet){var profile=profiles.get(id);String receipt="finale-repeat:"+day;if(profile.rewards().contains("chapter1:awaken_the_forge") && profile.rewards().add(receipt)){((ForagerPaperPlugin)plugin).deliveries().enqueue("finale-repeat-"+id+"-"+day,id,items.create("sentinel_shard"));profiles.save(profile);}}}
        this.rewardEligible.addAll(linkedHashSet);
        this.save();
        this.queueRewards();
        this.campaign.advance("complete");
        for (UUID uUID : linkedHashSet) {
            Player player = Bukkit.getPlayer((UUID)uUID);
            if (player == null) continue;
            this.claimReward(player);
        }
        this.openForgeDoors();
        this.announce("AWAKEN THE FORGE. The Breach Sentinel falls, and the ancient forge opens forever.");
        this.save();
    }

    private void queueRewards() {
        DeliveryService deliveryService = ((ForagerPaperPlugin)this.plugin).deliveries();
        for (UUID uUID : this.rewardEligible) {
            PlayerProfile playerProfile = this.profiles.get(uUID);
            if (playerProfile.rewards().contains("chapter1:awaken_the_forge")) continue;
            deliveryService.enqueue("finale-" + String.valueOf(uUID) + "-diamonds", uUID, new ItemStack(Material.DIAMOND, Math.min(64, Math.max(1, this.plugin.getConfig().getInt("campaign.diamond-reward", 25)))));
            deliveryService.enqueue("finale-" + String.valueOf(uUID) + "-shard", uUID, this.items.create("sentinel_shard"));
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

    private void giveOrDrop(Player player, ItemStack itemStack2) {
        player.getInventory().addItem(new ItemStack[]{itemStack2}).values().forEach(itemStack -> player.getWorld().dropItemNaturally(player.getLocation(), itemStack));
    }

    public void openForgeDoors() {
        for (Map.Entry<String, String> entry : this.objects.all().entrySet()) {
            Location location;
            if (!entry.getValue().equals("forge_doors") || (location = this.parse(entry.getKey())) == null) continue;
            location.getChunk().load();
            for (int i = -2; i <= 1; ++i) {
                for (int j = 0; j < 6; ++j) {
                    if (location.clone().add((double)i, (double)j, 0.0).getBlock().getType() != Material.BARRIER) continue;
                    location.clone().add((double)i, (double)j, 0.0).getBlock().setType(Material.AIR);
                }
            }
            for (ItemDisplay itemDisplay2 : location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, location, 8.0, itemDisplay -> "forge_doors".equals(itemDisplay.getPersistentDataContainer().get(this.keys.placedObject, PersistentDataType.STRING)))) {
                itemDisplay2.remove();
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
    public void onChunkLoad(ChunkLoadEvent chunkLoadEvent) {
        for (Entity entity : chunkLoadEvent.getChunk().getEntities()) {
            if (!entity.getPersistentDataContainer().has(this.keys.finaleActor, PersistentDataType.STRING)) continue;
            String string = (String)entity.getPersistentDataContainer().get(this.keys.finaleActor, PersistentDataType.STRING);
            if (entity.getUniqueId().equals(this.sentinelId) || this.conduitIds.contains(entity.getUniqueId()) || string.startsWith("visual:") && this.active()) continue;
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
        if(testing)throw new IllegalArgumentException("Stop the test encounter first");
        this.reset();
        DeliveryService deliveryService = ((ForagerPaperPlugin)this.plugin).deliveries();
        for (Map.Entry<String, UUID> entry : this.deposits.entrySet()) {
            deliveryService.enqueue("sigil-refund-" + roundId + "-" + entry.getKey().replace(':','_'), entry.getValue(), this.items.create("deepvault_sigil"));
        }
        this.deposits.clear();
        this.beaconLocations.clear();
        roundId=UUID.randomUUID().toString();
        this.save();
        ((ForagerPaperPlugin)this.plugin).placedVisuals().restoreLoaded();
    }

    public void reset() {
        countdown=-1;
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
        return (testing?"TEST | ":"") + "Arena " + (this.arena == null ? "not set" : this.key(this.arena)) + " | Sigils " + this.deposits.size() + "/6 | Conduits " + this.conduitsRemaining() + "/6 | " + (this.victory ? "victory" : (this.active() ? "active" : (this.startFailed ? "start failed; inspect the log and reset" : "dormant")));
    }

    private void announce(String string) {
        Bukkit.broadcast((Component)Component.text((String)string, (TextColor)NamedTextColor.LIGHT_PURPLE));
    }

    private String key(Location location) {
        return location.getWorld().getName() + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ();
    }

    private Location parse(String string) {
        String[] stringArray = string.split(":");
        if (stringArray.length != 4 || Bukkit.getWorld((String)stringArray[0]) == null) {
            return null;
        }
        return new Location(Bukkit.getWorld((String)stringArray[0]), Double.parseDouble(stringArray[1]), Double.parseDouble(stringArray[2]), Double.parseDouble(stringArray[3]));
    }

    private void load() {
        if (!this.file.isFile()) {
            return;
        }
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)this.file);
        this.arena = yamlConfiguration.getLocation("arena");
        this.victory = yamlConfiguration.getBoolean("victory");
        this.roundId=yamlConfiguration.getString("round-id",roundId);
        this.depositTransactions.addAll(yamlConfiguration.getStringList("deposit-transactions"));
        this.beaconLocations.addAll(yamlConfiguration.getStringList("beacons"));
        for (Object object : yamlConfiguration.getStringList("reward-eligible")) {
            try {
                this.rewardEligible.add(UUID.fromString((String)object));
            }
            catch (IllegalArgumentException illegalArgumentException) {}
        }
        ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("deposits");
        if (configurationSection != null) {
            for (String string : configurationSection.getKeys(false)) {
                try {
                    this.deposits.put(string.replace('|', ':'), UUID.fromString(configurationSection.getString(string, "")));
                }
                catch (IllegalArgumentException illegalArgumentException) {}
            }
        }
    }

    public void save() {
        if(testing)return;
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        yamlConfiguration.set("schema", 3);
        yamlConfiguration.set("round-id",roundId);
        yamlConfiguration.set("deposit-transactions",new ArrayList<>(depositTransactions));
        yamlConfiguration.set("arena", testing?productionArena:this.arena);
        yamlConfiguration.set("victory", this.victory);
        yamlConfiguration.set("beacons", new ArrayList<String>(this.beaconLocations));
        yamlConfiguration.set("reward-eligible", this.rewardEligible.stream().map(UUID::toString).toList());
        this.deposits.forEach((string, uUID) -> yamlConfiguration.set("deposits." + string.replace(':', '|'), uUID.toString()));
        com.skyborn.forager.paper.data.YamlFiles.save(yamlConfiguration,file);
    }
}
