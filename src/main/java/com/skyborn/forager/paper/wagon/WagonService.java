package com.skyborn.forager.paper.wagon;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.compat.ProtectionService;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.ui.MenuService;
import com.skyborn.forager.paper.world.PlacedVisualService;
import io.papermc.paper.entity.TeleportFlag;
import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class WagonService
implements Listener {
    private final Plugin plugin;
    private final Keys keys;
    private final ForagerItems items;
    private final ProtectionService protection;
    private final File file;
    private final Map<UUID, Wagon> wagons = new HashMap<UUID, Wagon>();
    private final Map<String, Inventory> pages = new HashMap<String, Inventory>();
    private final Map<UUID, Input> inputs = new HashMap<UUID, Input>();
    private final Map<UUID, Float> headings = new HashMap<>();
    private boolean restoring;
    // Keep assignments while their entities are unloaded; invalid seat handles have no passengers.
    private final Map<UUID, Map<Integer, UUID>> passengerAssignments = new HashMap<>();
    private final Map<UUID, OpenStorage> openStorage = new HashMap<UUID, OpenStorage>();

    public WagonService(Plugin plugin, Keys keys, ForagerItems items, ProtectionService protection) {
        this.plugin = plugin;
        this.keys = keys;
        this.items = items;
        this.protection = protection;
        file = new File(plugin.getDataFolder(), "wagons.yml");
    }

    /** Places a new wagon if protection plugins allow building there and the player is under the per-player cap; null otherwise. */
    public UUID place(Player player, Location location, Block against) {
        if (!protection.canPlace(player, location.getBlock(), against, items.create("freight_wagon"))) {
            player.sendMessage(Component.text("You cannot place a wagon here.", NamedTextColor.RED));
            return null;
        }
        if (!player.hasPermission("forager.admin")) {
            int cap = plugin.getConfig().getInt("wagons.max-per-player", 10);
            String me = player.getUniqueId().toString();
            long owned = wagons.values().stream().filter(w -> me.equals(w.root().getPersistentDataContainer().get(keys.wagonOwner, PersistentDataType.STRING))).count();
            if (owned >= cap) {
                player.sendMessage(Component.text("You already own the maximum of " + cap + " freight wagons.", NamedTextColor.RED));
                return null;
            }
        }
        return spawnInternal(location, player.getUniqueId(), UUID.randomUUID(), new ItemStack[108], null);
    }

    private UUID spawnInternal(Location location, UUID ownerId, UUID wagonId, ItemStack[] contents, String horseId) {
        Minecart spawnedMinecart = location.getWorld().spawn(location, Minecart.class, minecart -> {
            minecart.setPersistent(true);
            minecart.setGravity(false);
            minecart.setInvulnerable(true);
            minecart.setInvisible(true);
            minecart.setVisibleByDefault(false);
            minecart.setNoPhysics(true);
            minecart.setDerailedVelocityMod(new Vector(1,1,1));
            minecart.setMaxSpeed(plugin.getConfig().getDouble("wagons.max-speed", 0.28));
            minecart.getPersistentDataContainer().set(keys.wagon, PersistentDataType.STRING, wagonId.toString());
            minecart.getPersistentDataContainer().set(keys.wagonOwner, PersistentDataType.STRING, ownerId.toString());
            if (horseId != null && !horseId.isBlank()) {
                minecart.getPersistentDataContainer().set(keys.wagonHorse, PersistentDataType.STRING, horseId);
            }
            minecart.customName(Component.text("Freight Wagon", NamedTextColor.GOLD));
            minecart.setCustomNameVisible(false);
        });
        ItemDisplay display = spawnDisplay(location, wagonId);
        Interaction interaction = spawnInteraction(location, wagonId);
        ArrayList<ArmorStand> seats = new ArrayList<ArmorStand>();
        for (int i = 0; i < 8; ++i) {
            seats.add(spawnSeat(location, wagonId, i));
        }
        headings.put(wagonId, location.getYaw());
        wagons.put(wagonId, new Wagon(wagonId, spawnedMinecart, display, interaction, seats, contents));
        if (!restoring) {
            save();
        }
        return wagonId;
    }

    private ItemDisplay spawnDisplay(Location location, UUID id) {
        return location.getWorld().spawn(location, ItemDisplay.class, itemDisplay -> {
            ItemStack itemStack;
            try {
                itemStack = items.create("wagon_entity");
            }
            catch (IllegalArgumentException illegalArgumentException) {
                itemStack = items.create("freight_wagon");
            }
            itemDisplay.setItemStack(itemStack);
            itemDisplay.setPersistent(true);
            itemDisplay.setInvulnerable(true);
            itemDisplay.setViewRange(1.4f);
            PlacedVisualService.scaleLargeModel(itemDisplay);
            itemDisplay.getPersistentDataContainer().set(keys.wagon, PersistentDataType.STRING, id.toString());
        });
    }

    private Interaction spawnInteraction(Location location, UUID wagonId) {
        return location.getWorld().spawn(location, Interaction.class, interaction -> {
            interaction.setInteractionWidth(1.9f);
            interaction.setInteractionHeight(1.8f);
            interaction.setResponsive(true);
            interaction.setPersistent(false);
            interaction.getPersistentDataContainer().set(keys.wagon, PersistentDataType.STRING, wagonId.toString());
        });
    }

    public void restore() {
        if (!file.isFile()) return;
        for (var world : Bukkit.getWorlds()) for (Entity entity : world.getEntities()) {
            var pdc = entity.getPersistentDataContainer();
            if (pdc.has(keys.wagon, PersistentDataType.STRING) || pdc.has(keys.wagonSeat, PersistentDataType.STRING)) entity.remove();
        }
        var yaml = YamlConfiguration.loadConfiguration(file);
        var section = yaml.getConfigurationSection("wagons");
        if (section == null) return;
        restoring = true;
        for (String idText : section.getKeys(false)) {
            try {
                UUID id = UUID.fromString(idText);
                Location location = yaml.getLocation("wagons." + idText + ".location");
                String ownerText = yaml.getString("wagons." + idText + ".owner");
                if (location == null || ownerText == null || location.getWorld() == null) continue;
                for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++) {
                    var chunk=location.getWorld().getChunkAt((location.getBlockX()>>4)+dx,(location.getBlockZ()>>4)+dz);
                    chunk.load(); chunk.getEntities();
                }
                Map<Integer, UUID> assigned=passengerAssignments.computeIfAbsent(id, ignored->new HashMap<>());
                for(String entry:yaml.getStringList("wagons."+idText+".passengers")) {
                    String[] bits=entry.split(":"); int slot=Integer.parseInt(bits[0]);
                    if(slot>0 && slot<8) assigned.put(slot,UUID.fromString(bits[1]));
                }
                for (Entity entity : new ArrayList<>(location.getWorld().getNearbyEntities(location, 16, 16, 16))) {
                    String wagonId = entity.getPersistentDataContainer().get(keys.wagon, PersistentDataType.STRING);
                    String seatId = entity.getPersistentDataContainer().get(keys.wagonSeat, PersistentDataType.STRING);
                    if (idText.equals(wagonId) || (seatId != null && seatId.startsWith(idText + ":"))) entity.remove();
                }
                List<?> stored = yaml.getList("wagons." + idText + ".contents", List.of());
                ItemStack[] contents = new ItemStack[108];
                for (int i = 0; i < Math.min(108, stored.size()); i++) if (stored.get(i) instanceof ItemStack item) contents[i] = item;
                spawnInternal(location, UUID.fromString(ownerText), id, contents, yaml.getString("wagons." + idText + ".horse"));
            } catch (RuntimeException exception) { plugin.getLogger().warning("Skipped invalid wagon " + idText + ": " + exception.getMessage()); }
        }
        restoring = false;
        Bukkit.getScheduler().runTask(plugin,()-> { tick(); save(); });
    }

    private void restorePassengers(Wagon wagon) {
        var assigned=passengerAssignments.get(wagon.id());
        if(assigned==null)return;
        for(var entry:new HashMap<>(assigned).entrySet()) {
            ArmorStand seat=wagon.seats().get(entry.getKey());
            Entity passenger=Bukkit.getEntity(entry.getValue());
            if(seat.isValid() && passenger instanceof Villager && passenger.isValid() && !passenger.isInsideVehicle()) seat.addPassenger(passenger);
        }
    }

    private ArmorStand spawnSeat(Location location, UUID wagonId, int seatIndex) {
        return location.getWorld().spawn(location, ArmorStand.class, armorStand -> {
            armorStand.setInvisible(true);
            armorStand.setInvulnerable(true);
            armorStand.setGravity(false);
            armorStand.setSmall(true);
            armorStand.setMarker(true);
            armorStand.setPersistent(true);
            armorStand.getPersistentDataContainer().set(keys.wagonSeat, PersistentDataType.STRING, (String.valueOf(wagonId) + ":" + seatIndex));
        });
    }

    public void tick() {
        for (Wagon wagon : new ArrayList<Wagon>(wagons.values())) {
            Horse horse;
            Entity entity;
            Minecart minecart = WagonService.loadedEntity(wagon.root(), Minecart.class);
            if (!minecart.isValid()) continue;
            minecart.setVisibleByDefault(false);
            minecart.setNoPhysics(true);
            for (Player viewer : Bukkit.getOnlinePlayers()) if (viewer.canSee(minecart)) viewer.hideEntity(plugin,minecart);
            Wagon current = reconnect(wagon, minecart);
            restorePassengers(current);
            Player player = current.seats().get(0).getPassengers().stream().filter(Player.class::isInstance).map(Player.class::cast).findFirst().orElse(null);
            if (player != null && inputs.containsKey(player.getUniqueId())) {
                drive(player, current.root(), inputs.get(player.getUniqueId()));
            } else { minecart.setVelocity(new Vector()); }
            Location location = current.root().getLocation();
            location.setYaw(headings.getOrDefault(current.id(), location.getYaw()));
            if (current.display().isValid() && needsMove(current.display(),location)) {
                current.display().teleport(location);
                current.display().setRotation(location.getYaw(), 0.0f);
            }
            if(needsMove(current.interaction(),location))current.interaction().teleport(location);
            Vector forward = location.getDirection().setY(0).normalize();
            Vector side = new Vector(-forward.getZ(), 0.0, forward.getX());
            for (int i = 0; i < current.seats().size(); ++i) {
                int row = Math.max(0,i-1) / 2;
                double lateral = i==0?0:(i % 2 == 0 ? -0.55 : 0.55);
                double back=i==0?0.65:-0.45-row*0.65;
                Location seatLocation = location.clone().add(forward.clone().multiply(back)).add(side.clone().multiply(lateral)).add(0.0,0.55,0.0);
                ArmorStand armorStand = current.seats().get(i);
                if (!armorStand.isValid()) continue;
                if(needsMove(armorStand,seatLocation))armorStand.teleport(seatLocation, new TeleportFlag[]{TeleportFlag.EntityState.RETAIN_PASSENGERS});
            }
            String horseId = current.root().getPersistentDataContainer().get(keys.wagonHorse, PersistentDataType.STRING);
            if (horseId == null || !((entity = Bukkit.getEntity(UUID.fromString(horseId))) instanceof Horse) || !(horse = (Horse)entity).isValid() || !horse.getWorld().equals(location.getWorld())) continue;
            lockHorse(horse);
            Location horseLocation = groundFootprint(location.clone().add(forward.clone().multiply(2.4)), location.getY(),0.7);
            if(horseLocation!=null && clearBody(horseLocation,horse.getWidth()/2,horse.getHeight())) {
                horseLocation.setYaw(location.getYaw()); if(needsMove(horse,horseLocation))horse.teleport(horseLocation);
                horse.setVelocity(new Vector());
            }
        }
    }

    private static boolean entitiesLoaded(Location location) {
        int x=location.getBlockX()>>4,z=location.getBlockZ()>>4;
        return location.getWorld().isChunkLoaded(x,z) && location.getWorld().getChunkAt(x,z).isEntitiesLoaded();
    }

    private static boolean needsMove(Entity entity,Location target) {
        if(!entity.isValid())return false;
        Location current=entity.getLocation();
        return !current.getWorld().equals(target.getWorld()) || current.distanceSquared(target)>0.0001
            || Math.abs(Math.IEEEremainder(current.getYaw()-target.getYaw(),360))>0.1
            || Math.abs(current.getPitch()-target.getPitch())>0.1;
    }

    private static <T extends Entity> T loadedEntity(T target, Class<T> type) {
        if (target.isValid()) {
            return target;
        }
        Entity entity = Bukkit.getEntity(target.getUniqueId());
        return type.isInstance(entity) && entity.isValid() ? type.cast(entity) : target;
    }

    private Wagon reconnect(Wagon wagon, Minecart minecart) {
        ItemDisplay itemDisplay = WagonService.loadedEntity(wagon.display(), ItemDisplay.class);
        if(!itemDisplay.isValid() && entitiesLoaded(wagon.display().getLocation())) itemDisplay=spawnDisplay(minecart.getLocation(),wagon.id());
        Interaction interaction = wagon.interaction().isValid() ? wagon.interaction() : spawnInteraction(minecart.getLocation(), wagon.id());
        List<ArmorStand> seatList = wagon.seats();
        for (int i = 0; i < seatList.size(); ++i) {
            ArmorStand armorStand = WagonService.loadedEntity(seatList.get(i), ArmorStand.class);
            if (!armorStand.isValid() && entitiesLoaded(seatList.get(i).getLocation())) {
                String seatId=wagon.id()+":"+i;
                armorStand=minecart.getWorld().getNearbyEntitiesByType(ArmorStand.class,minecart.getLocation(),8).stream()
                    .filter(e->seatId.equals(e.getPersistentDataContainer().get(keys.wagonSeat,PersistentDataType.STRING))).findFirst().orElse(null);
                if(armorStand==null)armorStand=spawnSeat(minecart.getLocation(),wagon.id(),i);
            }
            if(armorStand!=null && armorStand.isValid() && !armorStand.isPersistent())armorStand.setPersistent(true);
            if (armorStand == seatList.get(i)) continue;
            if (seatList == wagon.seats()) {
                seatList = new ArrayList<ArmorStand>(seatList);
            }
            seatList.set(i, armorStand);
        }
        if (minecart == wagon.root() && itemDisplay == wagon.display() && interaction == wagon.interaction() && seatList == wagon.seats()) {
            return wagon;
        }
        Wagon reconnected = new Wagon(wagon.id(), minecart, itemDisplay, interaction, seatList, wagon.contents());
        wagons.put(wagon.id(), reconnected);
        return reconnected;
    }

    @EventHandler(ignoreCancelled=true)
    public void onMount(EntityMountEvent event) {
        if(!(event.getEntity() instanceof Player player) || !(event.getMount() instanceof Horse horse))return;
        if(wagons.values().stream().anyMatch(w->horse.getUniqueId().toString().equals(w.root().getPersistentDataContainer().get(keys.wagonHorse,PersistentDataType.STRING)))) {
            event.setCancelled(true);player.sendMessage("This horse is hitched. Use the wagon's driver seat, or ask its owner to unhitch it.");
        }
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        inputs.put(event.getPlayer().getUniqueId(), event.getInput());
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) { if(event.getEntity() instanceof Player p && wagon(event.getDismounted())!=null) inputs.remove(p.getUniqueId()); }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        inputs.remove(event.getPlayer().getUniqueId());
    }

    private boolean validHorse(Minecart minecart) {
        String horseId = minecart.getPersistentDataContainer().get(keys.wagonHorse, PersistentDataType.STRING);
        try {
            Horse horse;
            Entity entity;
            return horseId != null && (entity = Bukkit.getEntity(UUID.fromString(horseId))) instanceof Horse && (horse = (Horse)entity).isValid() && !horse.isDead() && horse.getWorld().equals(minecart.getWorld());
        }
        catch (IllegalArgumentException illegalArgumentException) {
            return false;
        }
    }

    private void drive(Player player, Minecart minecart, Input input) {
        Wagon controlled = wagon(minecart);
        if(controlled==null || !controlled.seats().get(0).getPassengers().contains(player))return;
        double speedFactor;
        if (plugin.getConfig().getBoolean("wagons.require-horse", true) && !validHorse(minecart)) {
            player.sendActionBar(Component.text("Harness a horse before driving.", NamedTextColor.GRAY));
            minecart.setVelocity(new Vector(0,minecart.getVelocity().getY(),0));
            return;
        }
        float heading = headings.getOrDefault(controlled.id(), minecart.getYaw());
        if (input.isLeft()) {
            heading -= 4.5f;
        }
        if (input.isRight()) {
            heading += 4.5f;
        }

        speedFactor = input.isForward() ? 1.0 : input.isBackward() ? -0.55 : 0.0;
        if (speedFactor == 0.0) {
            Location turned=minecart.getLocation();turned.setYaw(heading);
            Location horseTurn=groundFootprint(turned.clone().add(turned.getDirection().setY(0).normalize().multiply(2.4)),turned.getY(),.7);
            if(clearHull(turned) && horseTurn!=null && clearBody(horseTurn,.7,2))moveAssembly(controlled,turned,horseTurn,heading);
            minecart.setVelocity(new Vector());return;
        }
        Location facing = minecart.getLocation(); facing.setYaw(heading); facing.setPitch(0);
        Vector motion = facing.getDirection().setY(0).normalize().multiply(plugin.getConfig().getDouble("wagons.max-speed",0.28)*speedFactor);
        Location target=ground(facing.clone().add(motion),facing.getY());
        // The horse's destination must have support and clearance independently of the wagon.
        Location horseTarget=groundFootprint(facing.clone().add(motion).add(facing.getDirection().setY(0).normalize().multiply(2.4)),facing.getY(),0.7);
        if(target==null || horseTarget==null || !clearHull(target) || !clearBody(horseTarget,0.7,2.0)) {
            minecart.setVelocity(new Vector()); return;
        }
        // Authoritative short steps avoid derailed-minecart physics and one-block jitter.
        // Rotation in place is also checked by clearHull before moving either actor.
        minecart.setVelocity(new Vector());
        moveAssembly(controlled,target,horseTarget,heading);
    }

    private Horse hitchedHorse(Minecart cart) {
        String id=cart.getPersistentDataContainer().get(keys.wagonHorse,PersistentDataType.STRING);
        try { return id!=null && Bukkit.getEntity(UUID.fromString(id)) instanceof Horse horse && horse.isValid() ? horse : null; }
        catch (IllegalArgumentException ignored) { return null; }
    }
    @EventHandler
    public void onHorseLoad(EntitiesLoadEvent event) {
        for(Entity entity:event.getEntities())if(entity instanceof Horse horse && horse.getPersistentDataContainer().has(horseStateKey(),PersistentDataType.STRING)) {
            boolean linked=wagons.values().stream().anyMatch(w->horse.getUniqueId().toString().equals(w.root().getPersistentDataContainer().get(keys.wagonHorse,PersistentDataType.STRING)));
            if(linked)lockHorse(horse);else releaseHorse(horse);
        }
    }
    private NamespacedKey horseStateKey() { return new NamespacedKey(plugin,"wagon_horse_state"); }
    private void lockHorse(Horse horse) {
        var pdc=horse.getPersistentDataContainer();
        if(!pdc.has(horseStateKey(),PersistentDataType.STRING))pdc.set(horseStateKey(),PersistentDataType.STRING,horse.hasAI()+","+horse.hasGravity());
        horse.setAI(false);horse.setGravity(false);horse.setVelocity(new Vector());
    }
    private void releaseHorse(Horse horse) {
        String previous=horse.getPersistentDataContainer().get(horseStateKey(),PersistentDataType.STRING);
        if(previous==null)return;
        String[] values=previous.split(",");
        horse.setAI(Boolean.parseBoolean(values[0]));horse.setGravity(values.length<2 || Boolean.parseBoolean(values[1]));
        horse.getPersistentDataContainer().remove(horseStateKey());
    }
    // Both positions have been checked. If a plugin cancels either teleport, restore the horse.
    private boolean moveAssembly(Wagon wagon,Location cartTarget,Location horseTarget,float yaw) {
        Horse horse=hitchedHorse(wagon.root()); Location previous=horse==null?null:horse.getLocation();
        if(horse!=null) {
            if(!horse.getWorld().equals(cartTarget.getWorld()))return false;
            lockHorse(horse);horseTarget.setYaw(yaw);horseTarget.setPitch(0);
            if(needsMove(horse,horseTarget) && !horse.teleport(horseTarget))return false;
        }
        cartTarget.setYaw(yaw);cartTarget.setPitch(0);
        if(!wagon.root().teleport(cartTarget,TeleportFlag.EntityState.RETAIN_PASSENGERS)) {
            if(horse!=null)horse.teleport(previous);return false;
        }
        headings.put(wagon.id(),yaw);return true;
    }

    private Location groundFootprint(Location target,double previousY,double radius) {
        Location highest=null;
        for(double x:new double[]{-radius,0,radius})for(double z:new double[]{-radius,0,radius}) {
            Location sample=ground(target.clone().add(x,0,z),previousY);
            if(sample!=null && (highest==null || sample.getY()>highest.getY()))highest=sample;
        }
        if(highest==null)return null;Location result=target.clone();result.setY(highest.getY());return result;
    }
    private Location ground(Location target,double previousY) {
        int top=(int)Math.floor(previousY+1.05),bottom=(int)Math.floor(previousY-1.1);
        for(int y=top;y>=bottom;y--) {
            Location probe=target.clone();probe.setY(y);
            if(!probe.isChunkLoaded())return null;
            var block=probe.getBlock();
            if(block.isLiquid() || Set.of(Material.MAGMA_BLOCK,Material.CACTUS,Material.CAMPFIRE,Material.SOUL_CAMPFIRE).contains(block.getType()))continue;
            double surface=Double.NEGATIVE_INFINITY;
            for(var box:block.getCollisionShape().getBoundingBoxes()) {
                double x=target.getX()-block.getX(),z=target.getZ()-block.getZ();
                if(x>=box.getMinX() && x<=box.getMaxX() && z>=box.getMinZ() && z<=box.getMaxZ())surface=Math.max(surface,y+box.getMaxY());
            }
            if(!Double.isFinite(surface) || surface-previousY>1.05 || previousY-surface>1.1)continue;
            Location result=target.clone();result.setY(surface+0.02);return result;
        }
        return null;
    }
    private boolean clearBody(Location center,double radius,double height) {
        var hull=new BoundingBox(center.getX()-radius,center.getY()+0.04,center.getZ()-radius,center.getX()+radius,center.getY()+height,center.getZ()+radius);
        for(int x=(int)Math.floor(hull.getMinX());x<=Math.floor(hull.getMaxX());x++)
        for(int y=(int)Math.floor(hull.getMinY());y<=Math.floor(hull.getMaxY());y++)
        for(int z=(int)Math.floor(hull.getMinZ());z<=Math.floor(hull.getMaxZ());z++) {
            if(!center.getWorld().isChunkLoaded(x>>4,z>>4))return false;
            var b=center.getWorld().getBlockAt(x,y,z);
            if(b.isLiquid())return false;
            for(var box:b.getCollisionShape().getBoundingBoxes())if(hull.overlaps(box.clone().shift(x,y,z)))return false;
        }
        return true;
    }
    private boolean clearHull(Location center) {
        Vector forward=center.getDirection().setY(0).normalize(),side=new Vector(-forward.getZ(),0,forward.getX());
        for(double back:new double[]{-2.8,-2,-1,0,1})for(double across:new double[]{-.85,0,.85}) {
            Location probe=center.clone().add(forward.clone().multiply(back)).add(side.clone().multiply(across));
            // Wheel/underbody may span a one-block rise; the passenger space must remain clear.
            if(!clearBody(probe.clone().add(0,1.05,0),0.18,1.5))return false;
            Location support=ground(probe,center.getY());if(support==null)return false;
        }
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        Horse horse;
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        Object target = event.getRightClicked();
        if (target instanceof Horse) {
            horse = (Horse)target;
            if (items.is(player.getInventory().getItemInMainHand(), "horse_harness")) {
                if(!horse.isEmpty()){event.setCancelled(true);player.sendMessage("Dismount the horse before hitching it to a wagon.");return;}
                Wagon linked=wagons.values().stream().filter(w -> horse.getUniqueId().toString().equals(w.root().getPersistentDataContainer().get(keys.wagonHorse,PersistentDataType.STRING))).findFirst().orElse(null);
                if(linked!=null) {
                    event.setCancelled(true);
                    if(owns(player,linked)) { lockHorse(horse);tick();player.sendMessage("Harness retained. Use wagon controls to drive or unhitch."); }
                    else player.sendMessage("That horse is already harnessed.");
                    return;
                }
                target = wagons.values().stream().filter(wagon -> wagon.root().getWorld().equals(horse.getWorld()) && wagon.root().getLocation().distanceSquared(horse.getLocation()) <= 64.0).min(Comparator.comparingDouble(wagon -> wagon.root().getLocation().distanceSquared(horse.getLocation()))).orElse(null);
                if (target != null && !owns(player, (Wagon)target)) {
                    event.setCancelled(true);
                    player.sendMessage("Only the owner can harness this wagon.");
                    return;
                }
                if (target == null) {
                    player.sendMessage(Component.text("No wagon is close enough.", NamedTextColor.RED));
                    return;
                }
                Horse previousHorse=hitchedHorse(((Wagon)target).root());
                if(previousHorse!=null) { event.setCancelled(true);player.sendMessage("Unhitch the existing horse first.");return; }
                Wagon selected=(Wagon)target;
                Location origin=selected.root().getLocation();origin.setYaw(headings.getOrDefault(selected.id(),origin.getYaw()));origin.setPitch(0);
                Location hitch=groundFootprint(origin.clone().add(origin.getDirection().multiply(2.4)),origin.getY(),.7);
                if(hitch==null || !clearBody(hitch,horse.getWidth()/2,horse.getHeight())) {
                    event.setCancelled(true);player.sendMessage("Move the wagon to clear, supported ground before hitching.");return;
                }
                hitch.setYaw(origin.getYaw());hitch.setPitch(0);
                if(!horse.teleport(hitch)) { event.setCancelled(true);player.sendMessage("Horse could not reach the hitch.");return; }
                lockHorse(horse);
                ((Wagon)target).root().getPersistentDataContainer().set(keys.wagonHorse, PersistentDataType.STRING, horse.getUniqueId().toString());
                event.setCancelled(true);
                player.sendMessage(Component.text("Horse harnessed to wagon.", NamedTextColor.GOLD));
                save();
                return;
            }
        }
        Entity clicked = event.getRightClicked();
        if (!(clicked instanceof Minecart) && !(clicked instanceof Interaction)) {
            return;
        }
        target = wagon(clicked);
        if (target == null) {
            return;
        }
        event.setCancelled(true);
        openControls(player, (Wagon)target);
    }

    private void openControls(Player player, Wagon wagon) {
        Inventory inventory = Bukkit.createInventory(new Controls(wagon.id()), 27, Component.text("Freight Wagon"));
        MenuService menuService = ((ForagerPaperPlugin)plugin).menus();
        boolean canDrive = validHorse(wagon.root()) || !plugin.getConfig().getBoolean("wagons.require-horse", true);
        inventory.setItem(4, menuService.icon(Material.BOOK, "Wagon controls", List.of("Pick a seat or open either cargo page.")));
        inventory.setItem(10, menuService.icon(canDrive ? Material.SADDLE : Material.BARRIER, "Drive", List.of(wagon.seats().get(0).isEmpty() ? "Take the raised front seat." : "The front seat is occupied.", canDrive ? "Use movement keys to steer." : "Use a Horse Harness on a nearby horse first.")));
        inventory.setItem(12, menuService.icon(Material.OAK_STAIRS, "Rear Seat", List.of("Ride as a passenger.")));
        inventory.setItem(14, menuService.icon(Material.CHEST, "Cargo 1", List.of("Open the first 54 slots.")));
        inventory.setItem(16, menuService.icon(Material.CHEST, "Cargo 2", List.of("Open the second 54 slots.")));
        inventory.setItem(21,menuService.icon(Material.LEAD,"Load villagers",List.of("Owner: board nearby adult villagers into rear seats.")));
        inventory.setItem(23,menuService.icon(Material.OAK_DOOR,"Unload passengers",List.of("Owner: unload safely onto nearby solid ground.")));
        inventory.setItem(25,menuService.icon(Material.SHEARS,"Unhitch horse",List.of("Owner: release the horse while the driver seat is empty.")));
        player.openInventory(inventory);
    }

    @EventHandler
    public void onControlClick(InventoryClickEvent event) {
        Controls controls;
        InventoryHolder holder;
        Inventory inventory;
        block6: {
            block5: {
                inventory = event.getView().getTopInventory();
                holder = inventory.getHolder();
                if (!(holder instanceof Controls)) {
                    return;
                }
                controls = (Controls)holder;
                event.setCancelled(true);
                HumanEntity clicker = event.getWhoClicked();
                if (!(clicker instanceof Player)) break block5;
                holder = (Player)clicker;
                if (event.isLeftClick() && !event.isShiftClick()) break block6;
            }
            return;
        }
        int slot = event.getRawSlot();
        if (slot != 10 && slot != 12 && slot != 14 && slot != 16 && slot != 21 && slot != 23 && slot != 25) {
            return;
        }
        Player clickedPlayer = (Player)holder;
        Bukkit.getScheduler().runTask(plugin, () -> applyControlClick(clickedPlayer, inventory, controls, slot));
    }

    @EventHandler
    public void onControlDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Controls) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCollision(VehicleEntityCollisionEvent event) {
        Minecart minecart;
        Vehicle vehicle = event.getVehicle();
        if (!(vehicle instanceof Minecart) || wagon((Entity)(minecart = (Minecart)vehicle)) == null) {
            return;
        }
        if (!(event.getEntity() instanceof Player)) {
            event.setCancelled(true);
            event.setCollisionCancelled(true);
            event.setPickupCancelled(true);
        }
    }

    public int loadNearby(Player player) {
        Wagon wagon = nearest(player.getLocation(), 8.0);
        if (wagon == null) {
            return 0;
        }
        if(!owns(player,wagon)) {player.sendMessage("Only the wagon owner may load villagers.");return 0;}
        int loaded = 0;
        for (Villager villagerToLoad : player.getWorld().getNearbyEntitiesByType(Villager.class, wagon.root().getLocation(), 6.0, villager -> !villager.isInsideVehicle() && villager.isAdult() && !villager.getPersistentDataContainer().has(keys.npcType, PersistentDataType.STRING) && protection.canHandleEntity(player, villager))) {
            ArmorStand armorStand = wagon.seats().stream().skip(1).filter(Entity::isValid).filter(Entity::isEmpty).findFirst().orElse(null);
            if (armorStand == null) break;
            if(armorStand.isValid() && armorStand.addPassenger(villagerToLoad)) {
                villagerToLoad.setPersistent(true);
                passengerAssignments.computeIfAbsent(wagon.id(),ignored->new HashMap<>()).put(wagon.seats().indexOf(armorStand),villagerToLoad.getUniqueId()); ++loaded;
            }
        }
        save(); return loaded;
    }
    public int unloadNearby(Player player) {
        Wagon w=nearest(player.getLocation(),8);if(w==null || !owns(player,w))return 0;
        int unloaded=0,refused=0;
        for(ArmorStand seat:w.seats())for(Entity passenger:new ArrayList<>(seat.getPassengers())) {
            Location safe=null;
            for(double dx:new double[]{2.5,-2.5,3.5,-3.5})for(double dz:new double[]{0,1,-1}) {
                Location candidate=ground(w.root().getLocation().add(dx,0,dz),w.root().getY());
                if(safe==null && candidate!=null && clearBody(candidate,passenger.getWidth()/2+.1,passenger.getHeight()))safe=candidate;
            }
            if(safe!=null && !(passenger instanceof Player) && !protection.canHandleAt(player,safe)){refused++;continue;} // dropping mobs into a claim needs the same trust as loading them
            if(safe!=null){
                seat.removePassenger(passenger);
                if(passenger.teleport(safe)) {
                    passengerAssignments.computeIfAbsent(w.id(),ignored->new HashMap<>()).remove(w.seats().indexOf(seat));unloaded++;
                } else seat.addPassenger(passenger);
            }
        }
        if(refused>0)player.sendMessage(Component.text(refused+" passenger(s) stayed aboard: you lack trust in the claim where they would be dropped.",NamedTextColor.RED));
        save();return unloaded;
    }

    public boolean board(Player player) {
        Wagon wagon = nearest(player.getLocation(), 8.0);
        return wagon != null && board(player, wagon);
    }

    private boolean board(Player player, Wagon wagon) {
        if (player.isInsideVehicle()) {
            return false;
        }
        ArmorStand freeSeat = wagon.seats().stream().skip(1).filter(armorStand -> armorStand.isValid() && armorStand.isEmpty()).findFirst().orElse(null);
        if (freeSeat == null) {
            return false;
        }
        return freeSeat.addPassenger(player);
    }

    private Wagon nearest(Location location, double radius) {
        return wagons.values().stream().filter(wagon -> wagon.root().isValid() && wagon.root().getWorld().equals(location.getWorld()) && wagon.root().getLocation().distanceSquared(location) <= radius * radius).min(Comparator.comparingDouble(wagon -> wagon.root().getLocation().distanceSquared(location))).orElse(null);
    }

    private Wagon wagon(Entity entity) {
        String wagonId = entity.getPersistentDataContainer().get(keys.wagon, PersistentDataType.STRING);
        if(wagonId==null){String seat=entity.getPersistentDataContainer().get(keys.wagonSeat,PersistentDataType.STRING);if(seat!=null)wagonId=seat.split(":")[0];}
        if (wagonId == null) {
            return null;
        }
        return wagons.get(UUID.fromString(wagonId));
    }



    public void openPage(Player player, int page) { Wagon wagon = nearest(player.getLocation(), 8); if (wagon != null) open(player, wagon, page); }

    private void open(Player player, Wagon wagon, int page) {
        int normalized = page == 2 ? 2 : 1;
        if (!canOpenCargo(player, wagon)) { player.sendMessage(Component.text("You do not have permission to open this wagon's cargo.", NamedTextColor.RED)); return; }
        String pageKey = wagon.id() + ":" + normalized;
        Inventory inventory = pages.computeIfAbsent(pageKey, ignored -> {
            Inventory shared = Bukkit.createInventory(new WagonHolder(wagon.id(), normalized),54,Component.text("Freight Wagon " + normalized + "/2"));
            int offset = (normalized-1)*54;
            for (int i=0;i<54;i++) shared.setItem(i,wagon.contents()[offset+i]);
            return shared;
        });
        player.openInventory(inventory);
        openStorage.put(player.getUniqueId(),new OpenStorage(wagon.id(),normalized,inventory));
    }

    private boolean owns(Player player, Wagon wagon) {
        return player.hasPermission("forager.admin") || player.getUniqueId().toString().equals(wagon.root().getPersistentDataContainer().get(keys.wagonOwner, PersistentDataType.STRING));
    }

    private boolean canOpenCargo(Player player, Wagon wagon) {
        return plugin.getConfig().getBoolean("wagons.public-storage", true) || owns(player, wagon);
    }

    private Wagon nearestOwned(Player player, double radius) {
        Location at = player.getLocation();
        return wagons.values().stream()
            .filter(w -> owns(player, w) && w.root().isValid() && w.root().getWorld().equals(at.getWorld()) && w.root().getLocation().distanceSquared(at) <= radius * radius)
            .min(Comparator.comparingDouble(w -> w.root().getLocation().distanceSquared(at))).orElse(null);
    }

    /** Dismantles the nearest wagon the player owns: cargo and the wagon item drop, occupants are ejected. */
    public boolean remove(Player player) {
        Wagon wagon = nearestOwned(player, 8.0);
        if (wagon == null) { player.sendMessage(Component.text("No wagon of yours is nearby.", NamedTextColor.RED)); return false; }
        UUID id = wagon.id();
        for (int page = 1; page <= 2; page++) {
            Inventory inv = pages.get(id + ":" + page);
            if (inv != null) new ArrayList<>(inv.getViewers()).forEach(HumanEntity::closeInventory); // onClose copies contents back
        }
        for (int page = 1; page <= 2; page++) {
            Inventory inv = pages.remove(id + ":" + page);
            if (inv == null) continue;
            int offset = (page - 1) * 54;
            for (int i = 0; i < 54; i++) wagon.contents()[offset + i] = inv.getItem(i);
        }
        Location location = wagon.root().getLocation();
        for (ItemStack stack : wagon.contents()) if (stack != null && !stack.getType().isAir()) location.getWorld().dropItemNaturally(location, stack);
        Horse horse = hitchedHorse(wagon.root());
        if (horse != null) releaseHorse(horse);
        wagon.root().eject();
        wagon.seats().forEach(Entity::eject);
        wagon.root().remove();
        if (wagon.display().isValid()) wagon.display().remove();
        wagon.interaction().remove();
        wagon.seats().forEach(Entity::remove);
        wagons.remove(id);
        headings.remove(id);
        passengerAssignments.remove(id);
        location.getWorld().dropItemNaturally(location, items.create("freight_wagon"));
        save();
        player.sendMessage(Component.text("Freight wagon dismantled.", NamedTextColor.GOLD));
        return true;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        OpenStorage open = openStorage.get(event.getPlayer().getUniqueId());
        if (open == null || open.inventory() != event.getInventory()) {
            return;
        }
        openStorage.remove(event.getPlayer().getUniqueId());
        Wagon wagon = wagons.get(open.wagonId());
        if (wagon == null) {
            return;
        }
        int offset = (open.page() - 1) * 54;
        for (int i = 0; i < 54; ++i) {
            wagon.contents()[offset + i] = event.getInventory().getItem(i);
        }
        save();
    }

    public void save() {
        Object scratch;
        for (Inventory pageInventory : pages.values()) {
            WagonHolder holder = (WagonHolder)pageInventory.getHolder();
            scratch = new OpenStorage(holder.wagonId(), holder.page(), pageInventory);
            Wagon wagon = wagons.get(((OpenStorage)scratch).wagonId());
            if (wagon == null) continue;
            int offset = (((OpenStorage)scratch).page() - 1) * 54;
            for (int i = 0; i < 54; ++i) {
                wagon.contents()[offset + i] = ((OpenStorage)scratch).inventory().getItem(i);
            }
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Wagon wagon : wagons.values()) {
            scratch = "wagons." + String.valueOf(wagon.id());
            Location savedLocation = wagon.root().getLocation();
            savedLocation.setYaw(headings.getOrDefault(wagon.id(), savedLocation.getYaw()));
            yaml.set((String)scratch + ".location", savedLocation);
            yaml.set((String)scratch + ".contents", new ArrayList<ItemStack>(Arrays.asList(wagon.contents().clone())));
            yaml.set((String)scratch + ".owner", wagon.root().getPersistentDataContainer().get(keys.wagonOwner, PersistentDataType.STRING));
            Map<Integer, UUID> assigned=passengerAssignments.computeIfAbsent(wagon.id(),ignored->new HashMap<>());
            for(int seat=1;seat<wagon.seats().size();seat++) {
                ArmorStand handle=wagon.seats().get(seat);if(!handle.isValid())continue;
                UUID rider=handle.getPassengers().stream().filter(Villager.class::isInstance).map(Entity::getUniqueId).findFirst().orElse(null);
                if(rider!=null)assigned.put(seat,rider);
                else {
                    Entity previous=assigned.containsKey(seat)?Bukkit.getEntity(assigned.get(seat)):null;
                    if(previous!=null && previous.isValid())assigned.remove(seat);
                }
            }
            List<String> passengers=new ArrayList<>();
            assigned.forEach((seat,rider)->passengers.add(seat+":"+rider));
            yaml.set((String)scratch+".passengers",passengers);
            yaml.set((String)scratch + ".horse", wagon.root().getPersistentDataContainer().get(keys.wagonHorse, PersistentDataType.STRING));
        }
        try {
            File temp=new File(file.getParentFile(),file.getName()+".tmp");
            yaml.save(temp);
            try { Files.move(temp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch(AtomicMoveNotSupportedException ex){Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);}
        }
        catch (IOException exception) {
            plugin.getLogger().severe("Could not save wagons: " + exception.getMessage());
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!event.getChunk().isLoaded()) {
                return;
            }
            for (Entity entity : event.getChunk().getEntities()) {
                Wagon wagon;
                String wagonId = entity.getPersistentDataContainer().get(keys.wagon, PersistentDataType.STRING);
                String seatId = entity.getPersistentDataContainer().get(keys.wagonSeat, PersistentDataType.STRING);
                if (wagonId == null && seatId == null) continue;
                if (wagonId == null) {
                    wagonId = seatId.substring(0, seatId.indexOf(58));
                }
                try {
                    wagon = wagons.get(UUID.fromString(wagonId));
                }
                catch (IllegalArgumentException illegalArgumentException) {
                    entity.remove();
                    continue;
                }
                if (wagon != null && (entity.getUniqueId().equals(wagon.root().getUniqueId()) || entity.getUniqueId().equals(wagon.display().getUniqueId()) || entity.getUniqueId().equals(wagon.interaction().getUniqueId()) || !wagon.seats().stream().noneMatch(armorStand -> armorStand.getUniqueId().equals(entity.getUniqueId())))) continue;
                entity.remove();
            }
        });
    }

    public void removeVisuals() {
        for(Wagon wagon:wagons.values()){Horse horse=hitchedHorse(wagon.root());if(horse!=null)releaseHorse(horse);}
        wagons.values().forEach(wagon -> {
            if (wagon.display().isValid()) {
                wagon.display().remove();
            }
            wagon.interaction().remove();
            wagon.seats().forEach(Entity::remove);
        });
    }

    private void applyControlClick(Player player, Inventory inventory, Controls controls, int slot) {
        if (!player.isOnline() || player.getOpenInventory().getTopInventory() != inventory) {
            return;
        }
        Wagon wagon = wagons.get(controls.wagonId());
        if (wagon == null || !wagon.root().isValid() || !wagon.root().getWorld().equals(player.getWorld()) || wagon.root().getLocation().distanceSquared(player.getLocation()) > 64.0) {
            player.closeInventory();
            player.sendMessage("Move closer to the wagon.");
            return;
        }
        switch (slot) {
            case 10: {
                if (!wagon.seats().get(0).isEmpty() || player.isInsideVehicle()) {
                    player.sendMessage("The front seat is unavailable.");
                    return;
                }
                if (plugin.getConfig().getBoolean("wagons.require-horse", true) && !validHorse(wagon.root())) {
                    player.sendMessage("Harness a horse before driving.");
                    return;
                }
                if (!wagon.seats().get(0).addPassenger(player)) break;
                player.closeInventory();
                player.sendMessage("Wagon view: press your Toggle Perspective key (F5 by default) for rear third person.");
                break;
            }
            case 12: {
                if (board(player, wagon)) {
                    player.closeInventory();
                    break;
                }
                player.sendMessage("No rear seat is available.");
                break;
            }
            case 21: { player.sendMessage("Loaded "+loadNearby(player)+" villagers.");break; }
            case 23: { player.sendMessage("Unloaded "+unloadNearby(player)+" passengers safely.");break; }
            case 25: {
                if(!owns(player,wagon)){player.sendMessage("Only the wagon owner may unhitch the horse.");break;}
                if(!wagon.seats().get(0).isEmpty()){player.sendMessage("Leave the driver seat before unhitching.");break;}
                Horse released=hitchedHorse(wagon.root());if(released!=null)releaseHorse(released);
                wagon.root().getPersistentDataContainer().remove(keys.wagonHorse);save();player.sendMessage("Horse unhitched.");break;
            }
            case 14:
            case 16: {
                open(player, wagon, slot == 14 ? 1 : 2);
            }
        }
    }

    private record Wagon(UUID id, Minecart root, ItemDisplay display, Interaction interaction, List<ArmorStand> seats, ItemStack[] contents) {
    }

    private record Controls(UUID wagonId) implements InventoryHolder
    {
        public Inventory getInventory() {
            return null;
        }
    }

    private record OpenStorage(UUID wagonId, int page, Inventory inventory) {
    }

    private record WagonHolder(UUID wagonId, int page) implements InventoryHolder
    {
        public Inventory getInventory() {
            return null;
        }
    }
}
