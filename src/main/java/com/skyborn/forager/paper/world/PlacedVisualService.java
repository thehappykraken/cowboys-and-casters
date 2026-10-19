package com.skyborn.forager.paper.world;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Item displays render custom station models over their interactive vanilla carriers. */
public final class PlacedVisualService implements Listener {
    private final ForagerPaperPlugin plugin;

    public PlacedVisualService(ForagerPaperPlugin plugin) { this.plugin = plugin; }

    public void restoreLoaded() {
        for (var world : Bukkit.getWorlds()) for (Chunk chunk : world.getLoadedChunks()) restore(chunk);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> restore(event.getChunk()));
    }

    public void restore(Chunk chunk) {
        for (var entity : chunk.getEntities()) {
            if (!(entity instanceof ItemDisplay display)) continue;
            String marker = display.getPersistentDataContainer().get(plugin.keys().placedObject, PersistentDataType.STRING);
            if (marker == null || !marker.startsWith("visual:")) continue;
            String id = marker.substring("visual:".length());
            Location base = display.getLocation().subtract(0.5, 0.5, 0.5).getBlock().getLocation();
            if (!id.equals(plugin.objects().get(base)) || base.getBlock().getType() != plugin.objects().blockMaterial(id)) display.remove();
        }
        for (var entry : plugin.objects().all().entrySet()) {
            String[] coordinates = entry.getKey().split(":", 4);
            if (coordinates.length != 4 || !coordinates[0].equals(chunk.getWorld().getName())) continue;
            try {
                int x = Integer.parseInt(coordinates[1]), y = Integer.parseInt(coordinates[2]), z = Integer.parseInt(coordinates[3]);
                if ((x >> 4) == chunk.getX() && (z >> 4) == chunk.getZ()) ensure(chunk.getWorld().getBlockAt(x, y, z).getLocation(), entry.getValue());
            } catch (NumberFormatException ignored) { }
        }
    }

    public void ensure(Location block, String id) {
        if (id.equals("forge_doors") || id.equals("evertorch_flame")) return;
        if (block.getBlock().getType() != plugin.objects().blockMaterial(id)) return;
        Location center = block.clone().add(0.5, 0.5, 0.5);
        String marker = "visual:" + id;
        var existing=block.getWorld().getNearbyEntitiesByType(ItemDisplay.class,center,0.7,
                display -> marker.equals(display.getPersistentDataContainer().get(plugin.keys().placedObject,PersistentDataType.STRING)));
        if (!existing.isEmpty()) { for (ItemDisplay display : existing) updateBeacon(display,block,id); return; }
        ItemStack item;
        try { item = plugin.items().create(id); }
        catch (IllegalArgumentException missing) { plugin.getLogger().warning("Missing placed model for " + id); return; }
        block.getWorld().spawn(center, ItemDisplay.class, display -> {
            display.setItemStack(item);
            updateBeacon(display,block,id);
            display.setPersistent(true);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.04f, 1.04f, 1.04f), new Quaternionf()));
            display.getPersistentDataContainer().set(plugin.keys().placedObject, PersistentDataType.STRING, marker);
        });
    }

    private void updateBeacon(ItemDisplay display,Location block,String id) {
        if (!id.equals("sigil_beacon") || plugin.finale()==null) return;
        ItemStack item=plugin.items().create(id); var meta=item.getItemMeta();
        boolean filled=plugin.finale().isFilledBeacon(block);
        if (filled) meta.setItemModel(new org.bukkit.NamespacedKey("forager","sigil_beacon_filled"));
        item.setItemMeta(meta); display.setItemStack(item); display.setGlowing(filled);
    }
    public void remove(Location block, String id) {
        Location center = block.clone().add(0.5, 0.5, 0.5);
        for (ItemDisplay display : block.getWorld().getNearbyEntitiesByType(ItemDisplay.class, center, 0.7,
                entity -> ("visual:" + id).equals(entity.getPersistentDataContainer().get(plugin.keys().placedObject, PersistentDataType.STRING)))) display.remove();
    }
}
