package com.skyborn.forager.paper.world;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.world.StationCarrierPolicy;
import java.util.Collection;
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
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class PlacedVisualService
implements Listener {
    private final ForagerPaperPlugin plugin;

    public PlacedVisualService(ForagerPaperPlugin foragerPaperPlugin) {
        this.plugin = foragerPaperPlugin;
        StationCarrierPolicy.install(foragerPaperPlugin);
    }

    public static void scaleLargeModel(ItemDisplay itemDisplay) {
        float f;
        ItemStack itemStack = itemDisplay.getItemStack();
        if (itemStack == null || !itemStack.hasItemMeta()) {
            return;
        }
        NamespacedKey namespacedKey = itemStack.getItemMeta().getItemModel();
        if (namespacedKey == null || !namespacedKey.getNamespace().equals("forager")) {
            return;
        }
        f = switch (namespacedKey.getKey()) {
            case "wagon_entity" -> 2.5f;
            case "forge_doors_entity" -> 4.0f;
            case "sentinel_entity" -> 0.0f;
            default -> 0.0f;
        };
        if (f == 0.0f) {
            return;
        }
        var transform = itemDisplay.getTransformation();
        itemDisplay.setTransformation(new Transformation(transform.getTranslation(), transform.getLeftRotation(), new Vector3f(f), transform.getRightRotation()));
    }

    @EventHandler
    public void onDisplayAdded(EntityAddToWorldEvent entityAddToWorldEvent) {
        Entity entity = entityAddToWorldEvent.getEntity();
        if (!(entity instanceof ItemDisplay)) {
            return;
        }
        ItemDisplay itemDisplay = (ItemDisplay)entity;
        PlacedVisualService.scaleLargeModel(itemDisplay);
        if (this.isNpcVisual(itemDisplay)) {
            Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.alignNpcDisplay(itemDisplay));
        }
    }

    private boolean isNpcVisual(ItemDisplay itemDisplay) {
        String string = (String)itemDisplay.getPersistentDataContainer().get(this.plugin.keys().npcType, PersistentDataType.STRING);
        return string != null && string.startsWith("visual:");
    }

    private void alignNpcDisplay(ItemDisplay itemDisplay) {
        Entity entity;
        if (!itemDisplay.isValid() || !((entity = itemDisplay.getVehicle()) instanceof Villager)) {
            return;
        }
        Villager villager = (Villager)entity;
        double d = itemDisplay.getLocation().getY() - villager.getLocation().getY();
        Transformation transformation = itemDisplay.getTransformation();
        Vector3f vector3f = new Vector3f((Vector3fc)transformation.getTranslation());
        vector3f.y = (float)(0.5 - d);
        itemDisplay.setTransformation(new Transformation(vector3f, transformation.getLeftRotation(), transformation.getScale(), transformation.getRightRotation()));
    }

    public void restoreLoaded() {
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                this.restore(chunk);
            }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent chunkLoadEvent) {
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.restore(chunkLoadEvent.getChunk()));
    }

    public void restore(Chunk chunk) {
        StationCarrierPolicy.migrateChunk(chunk, this.plugin);
        for (Entity entity : chunk.getEntities()) {
            Object object;
            String string;
            if (!(entity instanceof ItemDisplay)) continue;
            ItemDisplay itemDisplay = (ItemDisplay)entity;
            if (this.isNpcVisual(itemDisplay)) {
                this.alignNpcDisplay(itemDisplay);
            }
            if ("forge_doors".equals(string = (String)itemDisplay.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING))) {
                object = itemDisplay.getLocation().add(0.5, 0.0, -0.5).getBlock().getLocation();
                if (!"forge_doors".equals(this.plugin.objects().get((Location)object)) || ((Location)object).getBlock().getType() != Material.BARRIER || this.plugin.finale().victory()) {
                    itemDisplay.remove();
                    continue;
                }
                PlacedVisualService.scaleLargeModel(itemDisplay);
                continue;
            }
            if (string == null || !string.startsWith("visual:")) continue;
            object = string.substring("visual:".length());
            Location location = itemDisplay.getLocation().subtract(0.5, 0.5, 0.5).getBlock().getLocation();
            if (((String)object).equals(this.plugin.objects().get(location)) && location.getBlock().getType() == this.plugin.objects().blockMaterial((String)object)) continue;
            itemDisplay.remove();
        }
        for (Map.Entry entry : this.plugin.objects().all().entrySet()) {
            String[] stringArray = ((String)entry.getKey()).split(":", 4);
            if (stringArray.length != 4 || !stringArray[0].equals(chunk.getWorld().getName())) continue;
            try {
                int n = Integer.parseInt(stringArray[1]);
                int n2 = Integer.parseInt(stringArray[2]);
                int n3 = Integer.parseInt(stringArray[3]);
                if (n >> 4 != chunk.getX() || n3 >> 4 != chunk.getZ()) continue;
                this.ensure(chunk.getWorld().getBlockAt(n, n2, n3).getLocation(), (String)entry.getValue());
            }
            catch (NumberFormatException numberFormatException) {}
        }
    }

    public void ensure(Location location, String string) {
        ItemStack itemStack;
        StationCarrierPolicy.migrateAt(location, string, this.plugin);
        if (string.equals("evertorch_flame")) {
            StationCarrierPolicy.refreshAt(location, string, this.plugin);
            return;
        }
        if (string.equals("forge_doors")) {
            this.ensureDoor(location);
            StationCarrierPolicy.refreshAt(location, string, this.plugin);
            return;
        }
        if (location.getBlock().getType() != this.plugin.objects().blockMaterial(string)) {
            StationCarrierPolicy.refreshAt(location, string, this.plugin);
            return;
        }
        Location location2 = location.clone().add(0.5, 0.5, 0.5);
        String string2 = "visual:" + string;
        var collection = location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, location2, 0.7, itemDisplay -> string2.equals(itemDisplay.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING)));
        if (!collection.isEmpty()) {
            for (ItemDisplay itemDisplay2 : collection) {
                this.updateBeacon(itemDisplay2, location, string);
            }
            StationCarrierPolicy.refreshAt(location, string, this.plugin);
            return;
        }
        try {
            itemStack = this.plugin.items().create(string);
        }
        catch (IllegalArgumentException illegalArgumentException) {
            this.plugin.getLogger().warning("Missing placed model for " + string);
            StationCarrierPolicy.refreshAt(location, string, this.plugin);
            return;
        }
        location.getWorld().spawn(location2, ItemDisplay.class, itemDisplay -> {
            itemDisplay.setItemStack(itemStack);
            this.updateBeacon((ItemDisplay)itemDisplay, location, string);
            itemDisplay.setPersistent(true);
            itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            itemDisplay.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.04f, 1.04f, 1.04f), new Quaternionf()));
            itemDisplay.getPersistentDataContainer().set(this.plugin.keys().placedObject, PersistentDataType.STRING, string2);
        });
        StationCarrierPolicy.refreshAt(location, string, this.plugin);
    }

    private void ensureDoor(Location location) {
        if (location.getBlock().getType() != Material.BARRIER || this.plugin.finale().victory()) {
            return;
        }
        Location location2 = location.clone().add(-0.5, 0.0, 0.5);
        var collection = location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, location2, 0.4, itemDisplay -> "forge_doors".equals(itemDisplay.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING)));
        if (!collection.isEmpty()) {
            collection.forEach(PlacedVisualService::scaleLargeModel);
            return;
        }
        location.getWorld().spawn(location2, ItemDisplay.class, itemDisplay -> {
            itemDisplay.setItemStack(this.plugin.items().create("forge_doors_entity"));
            itemDisplay.setPersistent(true);
            itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            itemDisplay.getPersistentDataContainer().set(this.plugin.keys().placedObject, PersistentDataType.STRING, "forge_doors");
            PlacedVisualService.scaleLargeModel(itemDisplay);
        });
    }

    private void updateBeacon(ItemDisplay itemDisplay, Location location, String string) {
        if (!string.equals("sigil_beacon") || this.plugin.finale() == null) {
            return;
        }
        ItemStack itemStack = this.plugin.items().create(string);
        ItemMeta itemMeta = itemStack.getItemMeta();
        boolean bl = this.plugin.finale().isFilledBeacon(location);
        if (bl) {
            itemMeta.setItemModel(new NamespacedKey("forager", "sigil_beacon_filled"));
        }
        itemStack.setItemMeta(itemMeta);
        itemDisplay.setItemStack(itemStack);
        itemDisplay.setGlowing(bl);
    }

    public void remove(Location location, String string) {
        Location location2 = location.clone().add(0.5, 0.5, 0.5);
        for (ItemDisplay itemDisplay2 : location.getWorld().getNearbyEntitiesByType(ItemDisplay.class, location2, 0.7, itemDisplay -> ("visual:" + string).equals(itemDisplay.getPersistentDataContainer().get(this.plugin.keys().placedObject, PersistentDataType.STRING)))) {
            itemDisplay2.remove();
        }
    }
}
