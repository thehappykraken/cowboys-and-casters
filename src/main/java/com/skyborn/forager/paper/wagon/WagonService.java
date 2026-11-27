package com.skyborn.forager.paper.wagon;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.compat.ProtectionService;
import com.skyborn.forager.paper.ui.MenuService;
import com.skyborn.forager.paper.world.PlacedVisualService;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.bukkit.util.BoundingBox;

public final class WagonService
implements Listener {
    private final Plugin plugin;
    private final Keys keys;
    private final ForagerItems items;
    private final File file;
    private final Map<UUID, Wagon> wagons = new HashMap<>();
    private final Map<String, Inventory> pages = new HashMap<>();
    private final Map<UUID, Input> inputs = new HashMap<>();
    private boolean restoring;
    private final Map<UUID, OpenStorage> openStorage = new HashMap<>();

    private final ProtectionService protection;

    public WagonService(Plugin plugin, Keys keys, ForagerItems items, ProtectionService protection) {
        this.plugin = plugin;
        this.keys = keys;
        this.items = items;
        this.protection = protection;
        this.file = new File(plugin.getDataFolder(), "wagons.yml");
    }

    /** Places a new wagon if protection plugins allow building there and the player is under the per-player cap; null otherwise. */
    public UUID place(Player player, Location location, Block against) {
        Block target = location.getBlock();
        if (!this.protection.canPlace(player, target, against, this.items.create("freight_wagon"))) {
            player.sendMessage(Component.text("You cannot place a wagon here.", NamedTextColor.RED));
            return null;
        }
        if (!player.hasPermission("forager.admin")) {
            int cap = this.plugin.getConfig().getInt("wagons.max-per-player", 10);
            if (this.wagons.values().stream().filter(wagon -> player.getUniqueId().equals(wagon.owner())).count() >= cap) {
                player.sendMessage(Component.text("You already own the maximum of " + cap + " freight wagons.", NamedTextColor.RED));
                return null;
            }
        }
        return this.spawnInternal(location, player.getUniqueId(), UUID.randomUUID(), new ItemStack[108], null);
    }

    private UUID spawnInternal(Location location, UUID ownerId, UUID wagonId, ItemStack[] contents, String horseId) {
        Minecart root = location.getWorld().spawn(location, Minecart.class, cart -> {
            cart.setPersistent(true);
            cart.setInvulnerable(true);
            cart.setInvisible(true);
            cart.setMaxSpeed(this.plugin.getConfig().getDouble("wagons.max-speed", 0.28));
            cart.getPersistentDataContainer().set(this.keys.wagon, PersistentDataType.STRING, wagonId.toString());
            cart.getPersistentDataContainer().set(this.keys.wagonOwner, PersistentDataType.STRING, ownerId.toString());
            if (horseId != null && !horseId.isBlank()) {
                cart.getPersistentDataContainer().set(this.keys.wagonHorse, PersistentDataType.STRING, horseId);
            }
            cart.customName(Component.text("Freight Wagon", NamedTextColor.GOLD));
            cart.setCustomNameVisible(false);
        });
        ItemDisplay display = location.getWorld().spawn(location, ItemDisplay.class, model -> {
            ItemStack stack;
            try {
                stack = this.items.create("wagon_entity");
            }
            catch (IllegalArgumentException e) {
                stack = this.items.create("freight_wagon");
            }
            model.setItemStack(stack);
            model.setPersistent(true);
            model.setInvulnerable(true);
            model.setViewRange(1.4f);
            PlacedVisualService.scaleLargeModel(model);
            model.getPersistentDataContainer().set(this.keys.wagon, PersistentDataType.STRING, wagonId.toString());
        });
        Interaction interaction = this.spawnInteraction(location, wagonId);
        List<ArmorStand> seats = new ArrayList<>();
        for (int i = 0; i < 7; ++i) {
            seats.add(this.spawnSeat(location, wagonId, i));
        }
        this.wagons.put(wagonId, new Wagon(wagonId, ownerId, root, display, interaction, seats, contents));
        if (!this.restoring) {
            this.save();
        }
        return wagonId;
    }

    private Interaction spawnInteraction(Location location, UUID wagonId) {
        return location.getWorld().spawn(location, Interaction.class, interaction -> {
            interaction.setInteractionWidth(1.9f);
            interaction.setInteractionHeight(1.8f);
            interaction.setResponsive(true);
            interaction.setPersistent(false);
            interaction.getPersistentDataContainer().set(this.keys.wagon, PersistentDataType.STRING, wagonId.toString());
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
            seat.setInvisible(true);
            seat.setInvulnerable(true);
            seat.setGravity(false);
            seat.setSmall(true);
            seat.setPersistent(true);
            seat.getPersistentDataContainer().set(this.keys.wagonSeat, PersistentDataType.STRING, wagonId + ":" + index);
        });
    }

    public void tick() {
        for (Wagon wagon : new ArrayList<>(this.wagons.values())) {
            Minecart minecart = WagonService.loadedEntity(wagon.root(), Minecart.class);
            if (!minecart.isValid()) continue;
            Wagon current = this.reconnect(wagon, minecart);
            Player player = current.root().getPassengers().stream().filter(Player.class::isInstance).map(Player.class::cast).findFirst().orElse(null);
            if (player != null && this.inputs.containsKey(player.getUniqueId())) {
                this.drive(player, current.root(), this.inputs.get(player.getUniqueId()));
            }
            Location location = current.root().getLocation();
            if (current.display().isValid()) {
                current.display().teleport(location);
                current.display().setRotation(location.getYaw(), 0.0f);
            }
            current.interaction().teleport(location);
            Vector forward = location.getDirection().setY(0).normalize();
            Vector right = new Vector(-forward.getZ(), 0.0, forward.getX());
            for (int i = 0; i < current.seats().size(); ++i) {
                int row = i / 2;
                double side = i % 2 == 0 ? -0.65 : 0.65;
                Location seatLocation = location.clone().add(forward.clone().multiply(-1.2 - row * 0.75)).add(right.clone().multiply(side)).add(0.0, 0.15, 0.0);
                ArmorStand seat = current.seats().get(i);
                if (!seat.isValid()) continue;
                seat.teleport(seatLocation);
            }
            String horseId = current.root().getPersistentDataContainer().get(this.keys.wagonHorse, PersistentDataType.STRING);
            if (horseId == null || !(Bukkit.getEntity(UUID.fromString(horseId)) instanceof Horse horse) || !horse.isValid()) continue;
            Location horseLocation = location.clone().add(forward.clone().multiply(2.4));
            horseLocation.setYaw(location.getYaw());
            if (!horse.getWorld().equals(location.getWorld())) continue;
            // Never teleport the horse into blocks (for example a wall behind the wagon): leave it in place for this tick.
            BoundingBox box = horse.getBoundingBox().clone().shift(horseLocation.toVector().subtract(horse.getLocation().toVector()));
            if (location.getWorld().hasCollisionsIn(box)) continue;
            horse.teleport(horseLocation);
        }
    }

    private static <T extends Entity> T loadedEntity(T entity, Class<T> type) {
        if (entity.isValid()) {
            return entity;
        }
        Entity reloaded = Bukkit.getEntity(entity.getUniqueId());
        return type.isInstance(reloaded) && reloaded.isValid() ? type.cast(reloaded) : entity;
    }

    private Wagon reconnect(Wagon wagon, Minecart minecart) {
        ItemDisplay display = WagonService.loadedEntity(wagon.display(), ItemDisplay.class);
        Interaction interaction = wagon.interaction().isValid() ? wagon.interaction() : this.spawnInteraction(minecart.getLocation(), wagon.id());
        List<ArmorStand> seats = wagon.seats();
        for (int i = 0; i < seats.size(); ++i) {
            ArmorStand seat = WagonService.loadedEntity(seats.get(i), ArmorStand.class);
            if (seat == seats.get(i)) continue;
            if (seats == wagon.seats()) {
                seats = new ArrayList<>(seats);
            }
            seats.set(i, seat);
        }
        if (minecart == wagon.root() && display == wagon.display() && interaction == wagon.interaction() && seats == wagon.seats()) {
            return wagon;
        }
        Wagon reconnected = new Wagon(wagon.id(), wagon.owner(), minecart, display, interaction, seats, wagon.contents());
        this.wagons.put(wagon.id(), reconnected);
        return reconnected;
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        this.inputs.put(event.getPlayer().getUniqueId(), event.getInput());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.inputs.remove(event.getPlayer().getUniqueId());
    }

    private boolean validHorse(Minecart minecart) {
        String horseId = minecart.getPersistentDataContainer().get(this.keys.wagonHorse, PersistentDataType.STRING);
        try {
            return horseId != null && Bukkit.getEntity(UUID.fromString(horseId)) instanceof Horse horse && horse.isValid() && !horse.isDead() && horse.getWorld().equals(minecart.getWorld());
        }
        catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void drive(Player player, Minecart minecart, Input input) {
        if (this.wagon(minecart) == null || minecart.getPassengers().stream().filter(Player.class::isInstance).findFirst().orElse(null) != player) {
            return;
        }
        if (this.plugin.getConfig().getBoolean("wagons.require-horse", true) && !this.validHorse(minecart)) {
            player.sendActionBar(Component.text("Harness a horse before driving.", NamedTextColor.GRAY));
            return;
        }
        float yaw = minecart.getYaw();
        if (input.isLeft()) {
            yaw -= 4.5f;
        }
        if (input.isRight()) {
            yaw += 4.5f;
        }
        minecart.setRotation(yaw, 0.0f);
        double throttle = input.isForward() ? 1.0 : input.isBackward() ? -0.55 : 0.0;
        if (throttle == 0.0) {
            minecart.setVelocity(minecart.getVelocity().multiply(0.6));
            return;
        }
        Vector forward = minecart.getLocation().getDirection().setY(0).normalize();
        Location ahead = minecart.getLocation().clone().add(forward.clone().multiply(1.1));
        if (ahead.getBlock().getType().isSolid() && !ahead.clone().add(0.0, 1.0, 0.0).getBlock().getType().isSolid()) {
            minecart.teleport(minecart.getLocation().add(0.0, 1.0, 0.0));
        }
        minecart.setVelocity(forward.multiply(this.plugin.getConfig().getDouble("wagons.max-speed", 0.28) * throttle));
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (event.getRightClicked() instanceof Horse horse && this.items.is(player.getInventory().getItemInMainHand(), "horse_harness")) {
            event.setCancelled(true);
            if (!horse.isTamed() || !player.getUniqueId().equals(horse.getOwnerUniqueId())) {
                player.sendMessage(Component.text("You can only harness a horse you have tamed.", NamedTextColor.RED));
                return;
            }
            Wagon target = this.wagons.values().stream().filter(wagon -> this.owns(player, wagon) && wagon.root().getWorld().equals(horse.getWorld()) && wagon.root().getLocation().distanceSquared(horse.getLocation()) <= 64.0).min(Comparator.comparingDouble(wagon -> wagon.root().getLocation().distanceSquared(horse.getLocation()))).orElse(null);
            if (target == null) {
                player.sendMessage(Component.text("No wagon of yours is close enough.", NamedTextColor.RED));
                return;
            }
            String horseId = horse.getUniqueId().toString();
            for (Wagon other : this.wagons.values()) {
                if (other != target && horseId.equals(other.root().getPersistentDataContainer().get(this.keys.wagonHorse, PersistentDataType.STRING))) {
                    other.root().getPersistentDataContainer().remove(this.keys.wagonHorse);
                }
            }
            target.root().getPersistentDataContainer().set(this.keys.wagonHorse, PersistentDataType.STRING, horseId);
            player.sendMessage(Component.text("Horse harnessed to wagon.", NamedTextColor.GOLD));
            this.save();
            return;
        }
        Entity clicked = event.getRightClicked();
        if (!(clicked instanceof Minecart) && !(clicked instanceof Interaction)) {
            return;
        }
        Wagon wagon = this.wagon(clicked);
        if (wagon == null) {
            return;
        }
        event.setCancelled(true);
        this.openControls(player, wagon);
    }

    private void openControls(Player player, Wagon wagon) {
        Inventory inventory = Bukkit.createInventory(new Controls(wagon.id()), 27, Component.text("Freight Wagon"));
        MenuService menuService = ((ForagerPaperPlugin)this.plugin).menus();
        boolean canDrive = this.validHorse(wagon.root()) || !this.plugin.getConfig().getBoolean("wagons.require-horse", true);
        inventory.setItem(4, menuService.icon(Material.BOOK, "Wagon controls", List.of("Pick a seat or open either cargo page.")));
        inventory.setItem(10, menuService.icon(canDrive ? Material.SADDLE : Material.BARRIER, "Drive", List.of(wagon.root().isEmpty() ? "Take the front seat." : "The front seat is occupied.", canDrive ? "Use movement keys to steer." : "Use a Horse Harness on a nearby horse first.")));
        inventory.setItem(12, menuService.icon(Material.OAK_STAIRS, "Rear Seat", List.of("Ride as a passenger.")));
        inventory.setItem(14, menuService.icon(Material.CHEST, "Cargo 1", List.of("Open the first 54 slots.")));
        inventory.setItem(16, menuService.icon(Material.CHEST, "Cargo 2", List.of("Open the second 54 slots.")));
        if (this.owns(player, wagon) && wagon.root().getPersistentDataContainer().has(this.keys.wagonHorse, PersistentDataType.STRING)) {
            inventory.setItem(22, menuService.icon(Material.LEAD, "Release Horse", List.of("Unharness the current horse.")));
        }
        player.openInventory(inventory);
    }

    @EventHandler
    public void onControlClick(InventoryClickEvent event) {
        Inventory inventory = event.getView().getTopInventory();
        if (!(inventory.getHolder() instanceof Controls controls)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player clicker)) {
            return;
        }
        if (!event.isLeftClick() || event.isShiftClick()) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot != 10 && slot != 12 && slot != 14 && slot != 16 && slot != 22) {
            return;
        }
        Bukkit.getScheduler().runTask(this.plugin, () -> this.applyControlClick(clicker, inventory, controls, slot));
    }

    @EventHandler
    public void onControlDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Controls) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCollision(VehicleEntityCollisionEvent event) {
        if (!(event.getVehicle() instanceof Minecart minecart) || this.wagon(minecart) == null) {
            return;
        }
        if (!(event.getEntity() instanceof Player)) {
            event.setCancelled(true);
        }
    }

    public int loadNearby(Player player) {
        Wagon wagon = this.nearestOwned(player, 8.0);
        if (wagon == null) {
            player.sendMessage(Component.text("No wagon of yours is nearby.", NamedTextColor.RED));
            return 0;
        }
        int loaded = 0;
        for (Villager villager : player.getWorld().getNearbyEntitiesByType(Villager.class, wagon.root().getLocation(), 6.0, candidate -> !candidate.getPersistentDataContainer().has(this.keys.npcType, PersistentDataType.STRING) && !candidate.isInsideVehicle() && this.protection.canHandleEntity(player, candidate))) {
            ArmorStand seat = wagon.seats().stream().filter(Entity::isEmpty).findFirst().orElse(null);
            if (seat == null) break;
            seat.addPassenger(villager);
            ++loaded;
        }
        return loaded;
    }

    public boolean board(Player player) {
        Wagon wagon = this.nearest(player.getLocation(), 8.0);
        return wagon != null && this.board(player, wagon);
    }

    private boolean board(Player player, Wagon wagon) {
        if (player.isInsideVehicle()) {
            return false;
        }
        ArmorStand seat = wagon.seats().stream().filter(candidate -> candidate.isValid() && candidate.isEmpty()).findFirst().orElse(null);
        if (seat == null) {
            return false;
        }
        return seat.addPassenger(player);
    }

    private Wagon nearest(Location location, double radius) {
        return this.wagons.values().stream().filter(wagon -> wagon.root().isValid() && wagon.root().getWorld().equals(location.getWorld()) && wagon.root().getLocation().distanceSquared(location) <= radius * radius).min(Comparator.comparingDouble(wagon -> wagon.root().getLocation().distanceSquared(location))).orElse(null);
    }

    private Wagon nearestOwned(Player player, double radius) {
        Location location = player.getLocation();
        return this.wagons.values().stream().filter(wagon -> this.owns(player, wagon) && wagon.root().isValid() && wagon.root().getWorld().equals(location.getWorld()) && wagon.root().getLocation().distanceSquared(location) <= radius * radius).min(Comparator.comparingDouble(wagon -> wagon.root().getLocation().distanceSquared(location))).orElse(null);
    }

    /** Dismantles the nearest wagon the player owns: cargo and the wagon item drop, occupants are ejected. */
    public boolean remove(Player player) {
        Wagon wagon = this.nearestOwned(player, 8.0);
        if (wagon == null) {
            player.sendMessage(Component.text("No wagon of yours is nearby.", NamedTextColor.RED));
            return false;
        }
        UUID id = wagon.id();
        for (int page = 1; page <= 2; page++) {
            Inventory inventory = this.pages.get(id + ":" + page);
            if (inventory != null) new ArrayList<>(inventory.getViewers()).forEach(HumanEntity::closeInventory); // onClose copies the contents back
        }
        for (int page = 1; page <= 2; page++) {
            Inventory inventory = this.pages.remove(id + ":" + page);
            if (inventory == null) continue;
            int offset = (page - 1) * 54;
            for (int i = 0; i < 54; ++i) wagon.contents()[offset + i] = inventory.getItem(i);
        }
        Location location = wagon.root().getLocation();
        for (ItemStack stack : wagon.contents()) if (stack != null && !stack.getType().isAir()) location.getWorld().dropItemNaturally(location, stack);
        wagon.root().eject();
        wagon.seats().forEach(Entity::eject);
        wagon.root().remove();
        if (wagon.display().isValid()) wagon.display().remove();
        wagon.interaction().remove();
        wagon.seats().forEach(Entity::remove);
        this.wagons.remove(id);
        location.getWorld().dropItemNaturally(location, this.items.create("freight_wagon"));
        this.save();
        player.sendMessage(Component.text("Freight wagon dismantled.", NamedTextColor.GOLD));
        return true;
    }

    private Wagon wagon(Entity entity) {
        String wagonId = entity.getPersistentDataContainer().get(this.keys.wagon, PersistentDataType.STRING);
        if (wagonId == null) {
            return null;
        }
        return this.wagons.get(UUID.fromString(wagonId));
    }

    public void openPage(Player player, int page) { Wagon wagon = nearest(player.getLocation(), 8); if (wagon != null) open(player, wagon, page); }

    private void open(Player player, Wagon wagon, int page) {
        int normalized = page == 2 ? 2 : 1;
        if (!canOpenCargo(player, wagon)) { player.sendMessage(Component.text("You do not have permission to open this wagon's cargo.",NamedTextColor.RED)); return; }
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
        return player.hasPermission("forager.admin") || player.getUniqueId().equals(wagon.owner());
    }

    private boolean canOpenCargo(Player player, Wagon wagon) {
        if (player.hasPermission("forager.admin")) return true;
        if (protection.griefPreventionActive()) return protection.canOpenContainer(player, wagon.root().getLocation());
        return plugin.getConfig().getBoolean("wagons.public-storage", true) || owns(player, wagon);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        OpenStorage open = this.openStorage.get(event.getPlayer().getUniqueId());
        if (open == null || open.inventory() != event.getInventory()) {
            return;
        }
        this.openStorage.remove(event.getPlayer().getUniqueId());
        Wagon wagon = this.wagons.get(open.wagonId());
        if (wagon == null) {
            return;
        }
        int offset = (open.page() - 1) * 54;
        for (int i = 0; i < 54; ++i) {
            wagon.contents()[offset + i] = event.getInventory().getItem(i);
        }
        this.save();
    }

    public void save() {
        for (Inventory inventory : this.pages.values()) {
            WagonHolder holder = (WagonHolder)inventory.getHolder();
            Wagon wagon = this.wagons.get(holder.wagonId());
            if (wagon == null) continue;
            int offset = (holder.page() - 1) * 54;
            for (int i = 0; i < 54; ++i) {
                wagon.contents()[offset + i] = inventory.getItem(i);
            }
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Wagon wagon : this.wagons.values()) {
            String path = "wagons." + wagon.id();
            yaml.set(path + ".location", wagon.root().getLocation());
            yaml.set(path + ".contents", new ArrayList<>(Arrays.asList(wagon.contents().clone())));
            yaml.set(path + ".owner", wagon.owner().toString());
            yaml.set(path + ".horse", wagon.root().getPersistentDataContainer().get(this.keys.wagonHorse, PersistentDataType.STRING));
        }
        try {
            yaml.save(this.file);
        }
        catch (IOException e) {
            this.plugin.getLogger().severe("Could not save wagons: " + e.getMessage());
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (!event.getChunk().isLoaded()) {
                return;
            }
            for (Entity entity : event.getChunk().getEntities()) {
                String wagonId = entity.getPersistentDataContainer().get(this.keys.wagon, PersistentDataType.STRING);
                String seatId = entity.getPersistentDataContainer().get(this.keys.wagonSeat, PersistentDataType.STRING);
                if (wagonId == null && seatId == null) continue;
                if (wagonId == null) {
                    wagonId = seatId.substring(0, seatId.indexOf(58));
                }
                Wagon wagon;
                try {
                    wagon = this.wagons.get(UUID.fromString(wagonId));
                }
                catch (IllegalArgumentException e) {
                    entity.remove();
                    continue;
                }
                if (wagon != null && (entity.getUniqueId().equals(wagon.root().getUniqueId()) || entity.getUniqueId().equals(wagon.display().getUniqueId()) || entity.getUniqueId().equals(wagon.interaction().getUniqueId()) || wagon.seats().stream().anyMatch(seat -> seat.getUniqueId().equals(entity.getUniqueId())))) continue;
                entity.remove();
            }
        });
    }

    public void removeVisuals() {
        this.wagons.values().forEach(wagon -> {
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
        Wagon wagon = this.wagons.get(controls.wagonId());
        if (wagon == null || !wagon.root().isValid() || !wagon.root().getWorld().equals(player.getWorld()) || wagon.root().getLocation().distanceSquared(player.getLocation()) > 64.0) {
            player.closeInventory();
            player.sendMessage("Move closer to the wagon.");
            return;
        }
        switch (slot) {
            case 10 -> {
                if (!this.owns(player, wagon)) {
                    player.sendMessage("Only the wagon owner may drive it.");
                    return;
                }
                if (!wagon.root().isEmpty() || player.isInsideVehicle()) {
                    player.sendMessage("The front seat is unavailable.");
                    return;
                }
                if (this.plugin.getConfig().getBoolean("wagons.require-horse", true) && !this.validHorse(wagon.root())) {
                    player.sendMessage("Harness a horse before driving.");
                    return;
                }
                if (wagon.root().addPassenger(player)) {
                    player.closeInventory();
                }
            }
            case 12 -> {
                if (this.board(player, wagon)) {
                    player.closeInventory();
                } else {
                    player.sendMessage("No rear seat is available.");
                }
            }
            case 14, 16 -> this.open(player, wagon, slot == 14 ? 1 : 2);
            case 22 -> {
                if (!this.owns(player, wagon)) {
                    player.sendMessage("Only the wagon owner may release the horse.");
                    return;
                }
                wagon.root().getPersistentDataContainer().remove(this.keys.wagonHorse);
                this.save();
                player.sendMessage("Horse released.");
                player.closeInventory();
            }
            default -> {
            }
        }
    }

    private record Wagon(UUID id, UUID owner, Minecart root, ItemDisplay display, Interaction interaction, List<ArmorStand> seats, ItemStack[] contents) {
    }

    private record Controls(UUID wagonId) implements InventoryHolder {
        public Inventory getInventory() {
            return null;
        }
    }

    private record OpenStorage(UUID wagonId, int page, Inventory inventory) {
    }

    private record WagonHolder(UUID wagonId, int page) implements InventoryHolder {
        public Inventory getInventory() {
            return null;
        }
    }
}
