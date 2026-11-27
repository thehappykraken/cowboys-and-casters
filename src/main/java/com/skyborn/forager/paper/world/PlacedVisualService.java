package com.skyborn.forager.paper.world;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PlacedVisualService
implements Listener {
    private final ForagerPaperPlugin plugin;

    public PlacedVisualService(ForagerPaperPlugin plugin) {
        this.plugin = plugin;
        StationCarrierPolicy.install(plugin);
    }

    public static void scaleLargeModel(ItemDisplay display) {
        ItemStack stack = display.getItemStack();
        if (stack == null || !stack.hasItemMeta()) {
            return;
        }
        NamespacedKey model = stack.getItemMeta().getItemModel();
        if (model == null || !model.getNamespace().equals("forager")) {
            return;
        }
        float scale = switch (model.getKey()) {
            case "wagon_entity" -> 2.5f;
            case "forge_doors_entity" -> 4.0f;
            case "sentinel_entity" -> 2.0f;
            default -> 0.0f;
        };
        if (scale == 0.0f) {
            return;
        }
        var transform = display.getTransformation();
        display.setTransformation(new Transformation(transform.getTranslation(), transform.getLeftRotation(), new Vector3f(scale), transform.getRightRotation()));
    }

    @EventHandler
    public void onDisplayAdded(EntityAddToWorldEvent event) {
        if (!(event.getEntity() instanceof ItemDisplay display)) {
            return;
        }
        PlacedVisualService.scaleLargeModel(display);
        if (this.isNpcVisual(display)) {
            Bukkit.getScheduler().runTask(this.plugin, () -> this.alignNpcDisplay(display));
        }
    }

    private boolean isNpcVisual(ItemDisplay display) {
        String npcType = display.getPersistentDataContainer().get(this.plugin.keys().npcType, PersistentDataType.STRING);
        return npcType != null && npcType.startsWith("visual:");
    }

    private void alignNpcDisplay(ItemDisplay display) {
        if (!display.isValid() || !(display.getVehicle() instanceof Villager villager)) {
            return;
        }
        double offset = display.getLocation().getY() - villager.getLocation().getY();
        Transformation transformation = display.getTransformation();
        Vector3f translation = new Vector3f(transformation.getTranslation());
        translation.y = (float)(0.5 - offset);
        display.setTransformation(new Transformation(translation, transformation.getLeftRotation(), transformation.getScale(), transformation.getRightRotation()));
    }

    public void restoreLoaded() {
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                this.restore(chunk);
            }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Bukkit.getScheduler().runTask(this.plugin, () -> this.restore(event.getChunk()));
    }

    public void restore(Chunk chunk) {
        StationCarrierPolicy.migrateChunk(chunk, this.plugin);
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof ItemDisplay display)) continue;
            if (this.isNpcVisual(display)) {
                this.alignNpcDisplay(display);
            }
            String placed = display.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING);
            if ("forge_doors".equals(placed)) {
                Location doorBlock = display.getLocation().add(0.5, 0.0, -0.5).getBlock().getLocation();
                if (!"forge_doors".equals(this.plugin.objects().get(doorBlock)) || doorBlock.getBlock().getType() != Material.BARRIER || this.plugin.finale().victory()) {
                    display.remove();
                    continue;
                }
                PlacedVisualService.scaleLargeModel(display);
                continue;
            }
            if (placed == null || !placed.startsWith("visual:")) continue;
            String objectId = placed.substring("visual:".length());
            Location location = display.getLocation().subtract(0.5, 0.5, 0.5).getBlock().getLocation();
            if (objectId.equals(this.plugin.objects().get(location)) && location.getBlock().getType() == this.plugin.objects().blockMaterial(objectId)) continue;
            display.remove();
        }
        for (Map.Entry<String, String> entry : this.plugin.objects().all().entrySet()) {
            String[] parts = entry.getKey().split(":", 4);
            if (parts.length != 4 || !parts[0].equals(chunk.getWorld().getName())) continue;
            try {
                int x = Integer.parseInt(parts[1]);
                int y = Integer.parseInt(parts[2]);
                int z = Integer.parseInt(parts[3]);
                if (x >> 4 != chunk.getX() || z >> 4 != chunk.getZ()) continue;
                this.ensure(chunk.getWorld().getBlockAt(x, y, z).getLocation(), entry.getValue());
            }
            catch (NumberFormatException ignored) {}
        }
    }

    public void ensure(Location location, String id) {
        StationCarrierPolicy.migrateAt(location, id, this.plugin);
        if (id.equals("evertorch_flame")) {
            StationCarrierPolicy.refreshAt(location, id, this.plugin);
            return;
        }
        if (id.equals("forge_doors")) {
            this.ensureDoor(location);
            StationCarrierPolicy.refreshAt(location, id, this.plugin);
            return;
        }
        if (location.getBlock().getType() != this.plugin.objects().blockMaterial(id)) {
            StationCarrierPolicy.refreshAt(location, id, this.plugin);
            return;
        }
        Location center = location.clone().add(0.5, 0.5, 0.5);
        String visualId = "visual:" + id;
        var existing = location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, center, 0.7, display -> visualId.equals(display.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING)));
        if (!existing.isEmpty()) {
            for (ItemDisplay display : existing) {
                this.updateBeacon(display, location, id);
            }
            StationCarrierPolicy.refreshAt(location, id, this.plugin);
            return;
        }
        ItemStack stack;
        try {
            stack = this.plugin.items().create(id);
        }
        catch (IllegalArgumentException e) {
            this.plugin.getLogger().warning("Missing placed model for " + id);
            StationCarrierPolicy.refreshAt(location, id, this.plugin);
            return;
        }
        location.getWorld().spawn(center, ItemDisplay.class, display -> {
            display.setItemStack(stack);
            this.updateBeacon(display, location, id);
            display.setPersistent(true);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.04f, 1.04f, 1.04f), new Quaternionf()));
            display.getPersistentDataContainer().set(this.plugin.keys().placedObject, PersistentDataType.STRING, visualId);
        });
        StationCarrierPolicy.refreshAt(location, id, this.plugin);
    }

    private void ensureDoor(Location location) {
        if (location.getBlock().getType() != Material.BARRIER || this.plugin.finale().victory()) {
            return;
        }
        Location center = location.clone().add(-0.5, 0.0, 0.5);
        var existing = location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, center, 0.4, display -> "forge_doors".equals(display.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING)));
        if (!existing.isEmpty()) {
            existing.forEach(PlacedVisualService::scaleLargeModel);
            return;
        }
        location.getWorld().spawn(center, ItemDisplay.class, display -> {
            display.setItemStack(this.plugin.items().create("forge_doors_entity"));
            display.setPersistent(true);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.getPersistentDataContainer().set(this.plugin.keys().placedObject, PersistentDataType.STRING, "forge_doors");
            PlacedVisualService.scaleLargeModel(display);
        });
    }

    private void updateBeacon(ItemDisplay display, Location location, String id) {
        if (!id.equals("sigil_beacon") || this.plugin.finale() == null) {
            return;
        }
        ItemStack stack = this.plugin.items().create(id);
        ItemMeta meta = stack.getItemMeta();
        boolean filled = this.plugin.finale().isFilledBeacon(location);
        if (filled) {
            meta.setItemModel(new NamespacedKey("forager", "sigil_beacon_filled"));
        }
        stack.setItemMeta(meta);
        display.setItemStack(stack);
        display.setGlowing(filled);
    }

    public void remove(Location location, String id) {
        Location center = location.clone().add(0.5, 0.5, 0.5);
        for (ItemDisplay display : location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, center, 0.7, candidate -> ("visual:" + id).equals(candidate.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING)))) {
            display.remove();
        }
    }
}
