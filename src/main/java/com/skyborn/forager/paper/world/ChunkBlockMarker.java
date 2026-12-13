package com.skyborn.forager.paper.world;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Marks individual blocks in chunk persistent data so the marks live and die with the chunk. Format: "x&15,y,z&15;...". */
public final class ChunkBlockMarker {
    private final NamespacedKey key;

    public ChunkBlockMarker(Plugin plugin, String keyName) { key = new NamespacedKey(plugin, keyName); }

    public void mark(Block block) { update(block, true); }

    /** Removes the mark; true if the block was marked. */
    public boolean take(Block block) { return update(block, false); }

    public boolean contains(Block block) {
        return entries(block.getChunk()).contains(position(block));
    }

    public List<Block> blocks(Chunk chunk) {
        List<Block> result = new ArrayList<>();
        for (String entry : entries(chunk)) {
            String[] parts = entry.split(",");
            if (parts.length != 3) continue;
            try {
                int x = Integer.parseInt(parts[0]), y = Integer.parseInt(parts[1]), z = Integer.parseInt(parts[2]);
                if (x < 0 || x > 15 || z < 0 || z > 15) continue;
                result.add(chunk.getBlock(x, y, z));
            } catch (IllegalArgumentException ignored) { // NumberFormatException included
                // Malformed or out-of-world entry: skip it.
            }
        }
        return result;
    }

    private Set<String> entries(Chunk chunk) {
        String old = chunk.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        Set<String> entries = new LinkedHashSet<>();
        if (old != null && !old.isBlank()) entries.addAll(Arrays.asList(old.split(";")));
        return entries;
    }

    private static String position(Block block) { return (block.getX() & 15) + "," + block.getY() + "," + (block.getZ() & 15); }

    private boolean update(Block block, boolean add) {
        Chunk chunk = block.getChunk();
        var data = chunk.getPersistentDataContainer();
        Set<String> entries = entries(chunk);
        String position = position(block);
        boolean changed = add ? entries.add(position) : entries.remove(position);
        if (changed) {
            if (entries.isEmpty()) data.remove(key);
            else data.set(key, PersistentDataType.STRING, String.join(";", entries));
        }
        return !add && changed;
    }
}
