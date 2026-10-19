package com.skyborn.forager.paper.wagon;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.item.ForagerItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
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
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WagonService implements Listener {
    private final Plugin plugin;
    private final Keys keys;
    private final ForagerItems items;
    private final File file;
    private final Map<UUID, Wagon> wagons = new HashMap<>();
    private final Map<String, Inventory> pages = new HashMap<>();
    private final Map<UUID, org.bukkit.Input> inputs = new HashMap<>();
    private boolean restoring;
    private final Map<UUID, OpenStorage> openStorage = new HashMap<>();

    private record Wagon(UUID id, Minecart root, ItemDisplay display, List<ArmorStand> seats, ItemStack[] contents) { }
    private record OpenStorage(UUID wagonId, int page, Inventory inventory) { }
    private record WagonHolder(UUID wagonId, int page) implements InventoryHolder { @Override public Inventory getInventory() { return null; } }

    public WagonService(Plugin plugin, Keys keys, ForagerItems items) {
        this.plugin = plugin; this.keys = keys; this.items = items; this.file = new File(plugin.getDataFolder(), "wagons.yml");
    }

    public UUID spawn(Location location, Player owner) {
        return spawnInternal(location, owner.getUniqueId(), UUID.randomUUID(), new ItemStack[108], null);
    }

    private UUID spawnInternal(Location location, UUID ownerId, UUID id, ItemStack[] contents, String horseId) {
        Minecart root = location.getWorld().spawn(location, Minecart.class, cart -> {
            cart.setPersistent(true); cart.setInvulnerable(true); cart.setMaxSpeed(plugin.getConfig().getDouble("wagons.max-speed", 0.28));
            cart.getPersistentDataContainer().set(keys.wagon, PersistentDataType.STRING, id.toString());
            cart.getPersistentDataContainer().set(keys.wagonOwner, PersistentDataType.STRING, ownerId.toString());
            if (horseId != null && !horseId.isBlank()) cart.getPersistentDataContainer().set(keys.wagonHorse, PersistentDataType.STRING, horseId);
            cart.customName(Component.text("Freight Wagon", NamedTextColor.GOLD)); cart.setCustomNameVisible(false);
        });
        ItemDisplay display = location.getWorld().spawn(location.clone().add(0, -0.6, 0), ItemDisplay.class, entity -> {
            ItemStack visual;
            try { visual = items.create("wagon_entity"); } catch (IllegalArgumentException ignored) { visual = items.create("freight_wagon"); }
            entity.setItemStack(visual); entity.setPersistent(true); entity.setInvulnerable(true); entity.setViewRange(1.4f);
            entity.setTransformation(new Transformation(new Vector3f(0, 0, 0), new Quaternionf(), new Vector3f(1, 1, 1), new Quaternionf()));
            entity.getPersistentDataContainer().set(keys.wagon, PersistentDataType.STRING, id.toString());
        });
        List<ArmorStand> seats = new ArrayList<>();
        for (int i = 0; i < 7; i++) seats.add(spawnSeat(location, id, i));
        wagons.put(id, new Wagon(id, root, display, seats, contents));
        if (!restoring) save();
        return id;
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
                location.getChunk().load();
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
        restoring = false; save();
    }

    private ArmorStand spawnSeat(Location location, UUID wagonId, int index) {
        return location.getWorld().spawn(location, ArmorStand.class, seat -> {
            seat.setInvisible(true); seat.setInvulnerable(true); seat.setGravity(false); seat.setSmall(true); seat.setPersistent(true);
            seat.getPersistentDataContainer().set(keys.wagonSeat, PersistentDataType.STRING, wagonId + ":" + index);
        });
    }

    public void tick() {
        for (Wagon wagon : new ArrayList<>(wagons.values())) {
            if (!wagon.root().isValid()) continue;
            Player driver = wagon.root().getPassengers().stream().filter(Player.class::isInstance).map(Player.class::cast).findFirst().orElse(null);
            if (driver != null && inputs.containsKey(driver.getUniqueId())) drive(driver,wagon.root(),inputs.get(driver.getUniqueId()));
            Location root = wagon.root().getLocation();
            wagon.display().teleport(root.clone().add(0, -0.65, 0));
            wagon.display().setRotation(root.getYaw(), 0);
            Vector forward = root.getDirection().setY(0).normalize();
            Vector side = new Vector(-forward.getZ(), 0, forward.getX());
            for (int i = 0; i < wagon.seats().size(); i++) {
                int row = i / 2; double lateral = i % 2 == 0 ? -0.65 : 0.65;
                Location seatLocation = root.clone().add(forward.clone().multiply(-1.2 - row * 0.75)).add(side.clone().multiply(lateral)).add(0, 0.15, 0);
                wagon.seats().get(i).teleport(seatLocation, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS);
            }
            String horseId = wagon.root().getPersistentDataContainer().get(keys.wagonHorse, PersistentDataType.STRING);
            if (horseId != null) {
                Entity found = Bukkit.getEntity(UUID.fromString(horseId));
                if (found instanceof Horse horse && horse.isValid()) {
                    Location harness = root.clone().add(forward.clone().multiply(2.4));
                    harness.setYaw(root.getYaw()); horse.teleport(harness);
                }
            }
        }
    }

    @EventHandler public void onInput(PlayerInputEvent event) { inputs.put(event.getPlayer().getUniqueId(),event.getInput()); }
    @EventHandler public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) { inputs.remove(event.getPlayer().getUniqueId()); }
    private boolean validHorse(Minecart cart) {
        String id = cart.getPersistentDataContainer().get(keys.wagonHorse,PersistentDataType.STRING);
        try { return id != null && Bukkit.getEntity(UUID.fromString(id)) instanceof Horse horse && horse.isValid() && !horse.isDead() && horse.getWorld().equals(cart.getWorld()); }
        catch (IllegalArgumentException ignored) { return false; }
    }
    private void drive(Player player, Minecart cart, org.bukkit.Input input) {
        Wagon wagon = wagon(cart);
        if (wagon == null || cart.getPassengers().stream().filter(Player.class::isInstance).findFirst().orElse(null) != player) return;
        if (plugin.getConfig().getBoolean("wagons.require-horse", true) && !validHorse(cart)) {
            player.sendActionBar(Component.text("Harness a horse before driving.", NamedTextColor.GRAY)); return;
        }
        float yaw = cart.getYaw();
        if (input.isLeft()) yaw -= 4.5f;
        if (input.isRight()) yaw += 4.5f;
        cart.setRotation(yaw, 0);
        double throttle = input.isForward() ? 1 : input.isBackward() ? -0.55 : 0;
        if (throttle == 0) { cart.setVelocity(cart.getVelocity().multiply(0.6)); return; }
        Vector direction = cart.getLocation().getDirection().setY(0).normalize();
        Location ahead = cart.getLocation().clone().add(direction.clone().multiply(1.1));
        if (ahead.getBlock().getType().isSolid() && !ahead.clone().add(0, 1, 0).getBlock().getType().isSolid()) cart.teleport(cart.getLocation().add(0, 1, 0), io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS);
        cart.setVelocity(direction.multiply(plugin.getConfig().getDouble("wagons.max-speed", 0.28) * throttle));
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (event.getRightClicked() instanceof Horse horse && items.is(player.getInventory().getItemInMainHand(), "horse_harness")) {
            Wagon nearest = wagons.values().stream().filter(w -> w.root().getWorld().equals(horse.getWorld()) && w.root().getLocation().distanceSquared(horse.getLocation()) <= 64).min(java.util.Comparator.comparingDouble(w -> w.root().getLocation().distanceSquared(horse.getLocation()))).orElse(null);
            if (nearest != null && !owns(player,nearest)) { event.setCancelled(true); return; }
            if (nearest == null) { player.sendMessage(Component.text("No wagon is close enough.", NamedTextColor.RED)); return; }
            nearest.root().getPersistentDataContainer().set(keys.wagonHorse, PersistentDataType.STRING, horse.getUniqueId().toString());
            event.setCancelled(true); player.sendMessage(Component.text("Horse harnessed to wagon.", NamedTextColor.GOLD)); save(); return;
        }
        if (!(event.getRightClicked() instanceof Minecart cart)) return;
        Wagon wagon = wagon(cart); if (wagon == null) return;
        event.setCancelled(true);
        if (player.isSneaking()) { open(player, wagon, 2); return; }
        boolean hasDriver = cart.getPassengers().stream().anyMatch(Player.class::isInstance);
        if (!hasDriver) { cart.addPassenger(player); return; }
        open(player, wagon, 1);
    }

    @EventHandler
    public void onCollision(VehicleEntityCollisionEvent event) {
        if (!(event.getVehicle() instanceof Minecart cart) || wagon(cart) == null) return;
        if (!(event.getEntity() instanceof Player)) { event.setCancelled(true); event.setCollisionCancelled(true); event.setPickupCancelled(true); }
    }

    public int loadNearby(Player player) {
        Wagon wagon = nearest(player.getLocation(), 8); if (wagon == null) return 0;
        int loaded = 0;
        for (Villager villager : player.getWorld().getNearbyEntitiesByType(Villager.class, wagon.root().getLocation(), 6, villager -> !villager.getPersistentDataContainer().has(keys.npcType,PersistentDataType.STRING))) {
            ArmorStand seat = wagon.seats().stream().filter(Entity::isEmpty).findFirst().orElse(null); if (seat == null) break;
            seat.addPassenger(villager); loaded++;
        }
        return loaded;
    }

    public boolean board(Player player) {
        Wagon wagon = nearest(player.getLocation(), 8); if (wagon == null) return false;
        ArmorStand seat = wagon.seats().stream().filter(Entity::isEmpty).findFirst().orElse(null); if (seat == null) return false;
        return seat.addPassenger(player);
    }

    private Wagon nearest(Location location, double radius) { return wagons.values().stream().filter(w -> w.root().isValid() && w.root().getWorld().equals(location.getWorld()) && w.root().getLocation().distanceSquared(location) <= radius * radius).min(java.util.Comparator.comparingDouble(w -> w.root().getLocation().distanceSquared(location))).orElse(null); }
    private Wagon wagon(Minecart root) { String id = root.getPersistentDataContainer().get(keys.wagon, PersistentDataType.STRING); if (id == null) return null; return wagons.get(UUID.fromString(id)); }

    public void openPage(Player player, int page) { Wagon wagon = nearest(player.getLocation(), 8); if (wagon != null) open(player, wagon, page); }
    private void open(Player player, Wagon wagon, int page) {
        int normalized = page == 2 ? 2 : 1;
        if (!plugin.getConfig().getBoolean("wagons.public-storage",true) && !owns(player,wagon)) { player.sendMessage(Component.text("Only the wagon owner may open cargo.",NamedTextColor.RED)); return; }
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
    private boolean owns(Player player,Wagon wagon) {
        return player.hasPermission("forager.admin") || player.getUniqueId().toString().equals(wagon.root().getPersistentDataContainer().get(keys.wagonOwner,PersistentDataType.STRING));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        OpenStorage open = openStorage.get(event.getPlayer().getUniqueId()); if (open == null || open.inventory() != event.getInventory()) return;
        openStorage.remove(event.getPlayer().getUniqueId());
        Wagon wagon = wagons.get(open.wagonId()); if (wagon == null) return;
        int offset = (open.page() - 1) * 54;
        for (int i = 0; i < 54; i++) wagon.contents()[offset + i] = event.getInventory().getItem(i);
        save();
    }

    public void save() {
        for (Inventory inventory : pages.values()) {
            WagonHolder holder = (WagonHolder) inventory.getHolder();
            OpenStorage open = new OpenStorage(holder.wagonId(),holder.page(),inventory);
            Wagon wagon = wagons.get(open.wagonId()); if (wagon == null) continue;
            int offset = (open.page() - 1) * 54;
            for (int i = 0; i < 54; i++) wagon.contents()[offset + i] = open.inventory().getItem(i);
        }
        var yaml = new YamlConfiguration();
        for (Wagon wagon : wagons.values()) {
            String base = "wagons." + wagon.id();
            yaml.set(base + ".location", wagon.root().getLocation());
            // List.of rejects the null slots used by inventories and caused new wagons to fail on save.
            yaml.set(base + ".contents", new ArrayList<>(Arrays.asList(wagon.contents().clone())));
            yaml.set(base + ".owner", wagon.root().getPersistentDataContainer().get(keys.wagonOwner, PersistentDataType.STRING));
            yaml.set(base + ".horse", wagon.root().getPersistentDataContainer().get(keys.wagonHorse, PersistentDataType.STRING));
        }
        try { yaml.save(file); } catch (IOException exception) { plugin.getLogger().severe("Could not save wagons: " + exception.getMessage()); }
    }

    @EventHandler public void onChunkLoad(org.bukkit.event.world.ChunkLoadEvent event) {
        Bukkit.getScheduler().runTask(plugin,() -> {
            if (!event.getChunk().isLoaded()) return;
            for (Entity entity:event.getChunk().getEntities()) {
                String id=entity.getPersistentDataContainer().get(keys.wagon,PersistentDataType.STRING);
                String seat=entity.getPersistentDataContainer().get(keys.wagonSeat,PersistentDataType.STRING);
                if (id==null && seat==null) continue;
                if (id==null) id=seat.substring(0,seat.indexOf(':'));
                Wagon current; try { current=wagons.get(UUID.fromString(id)); } catch (IllegalArgumentException bad) { entity.remove();continue; }
                if (current==null || !entity.getUniqueId().equals(current.root().getUniqueId()) && !entity.getUniqueId().equals(current.display().getUniqueId()) && current.seats().stream().noneMatch(existing -> existing.getUniqueId().equals(entity.getUniqueId()))) entity.remove();
            }
        });
    }
    public void removeVisuals() { wagons.values().forEach(w -> { if (w.display().isValid()) w.display().remove(); w.seats().forEach(Entity::remove); }); }
}
