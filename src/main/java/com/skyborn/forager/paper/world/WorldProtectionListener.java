package com.skyborn.forager.paper.world;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import java.util.List;

/** Keep custom carrier registrations aligned with physical blocks. */
public final class WorldProtectionListener implements Listener {
    private final ForagerPaperPlugin plugin;
    public WorldProtectionListener(ForagerPaperPlugin plugin) { this.plugin = plugin; }
    private boolean tracked(Block block) { return plugin.objects().get(block.getLocation()) != null || plugin.oreTracker().contains(block); }
    @EventHandler(ignoreCancelled=true) public void extend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::tracked)) event.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void retract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::tracked)) event.setCancelled(true);
    }
    private void explosion(List<Block> blocks) {
        blocks.removeIf(block -> plugin.objects().get(block.getLocation()) != null);
        blocks.forEach(block -> plugin.oreTracker().forget(block));
    }
    @EventHandler(ignoreCancelled=true) public void entityExplosion(EntityExplodeEvent event) { explosion(event.blockList()); }
    @EventHandler(ignoreCancelled=true) public void blockExplosion(BlockExplodeEvent event) { explosion(event.blockList()); }
}
