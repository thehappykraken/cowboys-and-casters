package com.skyborn.forager.paper.world;

import org.bukkit.block.Block;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/** Records player-built vanilla froglights so vault carrier lights cannot be spoofed. */
public final class PlacedFroglightTracker {
    private final NamespacedKey key;
    public PlacedFroglightTracker(Plugin plugin) { key = new NamespacedKey(plugin, "placed_vanilla_froglights"); }

    public void mark(Block block) { update(block, true); }
    public boolean take(Block block) { return update(block, false); }
    private boolean update(Block block, boolean add) {
        var data = block.getChunk().getPersistentDataContainer();
        String old = data.get(key, PersistentDataType.STRING);
        Set<String> entries = new LinkedHashSet<>();
        if (old != null && !old.isBlank()) entries.addAll(Arrays.asList(old.split(";")));
        String position = (block.getX() & 15) + "," + block.getY() + "," + (block.getZ() & 15);
        boolean changed = add ? entries.add(position) : entries.remove(position);
        if (changed) {
            if (entries.isEmpty()) data.remove(key);
            else data.set(key, PersistentDataType.STRING, String.join(";", entries));
        }
        return !add && changed;
    }
}
