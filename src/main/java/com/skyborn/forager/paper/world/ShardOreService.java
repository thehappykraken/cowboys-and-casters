package com.skyborn.forager.paper.world;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkPopulateEvent;

import java.util.List;
import java.util.Random;
import java.util.Set;

/** Generates the eight Paper carrier ores in new overworld chunks. */
public final class ShardOreService implements Listener {
    private final OreTracker tracker;
    public ShardOreService(OreTracker tracker) { this.tracker = tracker; }
    private record Ore(Material block, int minY, int maxY, Set<String> biomes) { }

    private static final List<Ore> ORES = List.of(
            new Ore(Material.ORANGE_GLAZED_TERRACOTTA, -32, 64, Set.of("desert", "badlands", "eroded_badlands", "wooded_badlands")),
            new Ore(Material.LIGHT_BLUE_GLAZED_TERRACOTTA, -32, 64, Set.of("snowy_plains", "ice_spikes", "frozen_ocean", "frozen_peaks")),
            new Ore(Material.LIME_GLAZED_TERRACOTTA, -32, 128, Set.of("windswept_hills", "windswept_forest", "jagged_peaks", "stony_peaks")),
            new Ore(Material.YELLOW_GLAZED_TERRACOTTA, -32, 64, Set.of("lush_caves", "desert", "dripstone_caves")),
            new Ore(Material.BLUE_GLAZED_TERRACOTTA, -64, 32, Set.of("stony_peaks", "jagged_peaks", "deep_dark")),
            new Ore(Material.RED_GLAZED_TERRACOTTA, -32, 64, Set.of("badlands", "dripstone_caves", "eroded_badlands")),
            new Ore(Material.PURPLE_GLAZED_TERRACOTTA, -32, 64, Set.of("plains", "savanna", "windswept_savanna")),
            new Ore(Material.BLACK_GLAZED_TERRACOTTA, -64, 32, Set.of("deep_dark", "swamp", "mangrove_swamp"))
    );

    @EventHandler
    public void onPopulate(ChunkPopulateEvent event) {
        World world = event.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL) return;
        Chunk chunk = event.getChunk();
        long seed = world.getSeed() ^ ((long) chunk.getX() * 341873128712L) ^ ((long) chunk.getZ() * 132897987541L) ^ 0x464F52414745524CL;
        Random random = new Random(seed);
        for (Ore ore : ORES) for (int attempt = 0; attempt < 4; attempt++) {
            int x = chunk.getX() * 16 + random.nextInt(16);
            int z = chunk.getZ() * 16 + random.nextInt(16);
            int lower = Math.max(world.getMinHeight() + 1, ore.minY());
            int upper = Math.min(world.getMaxHeight() - 2, ore.maxY());
            if (upper < lower) continue;
            int y = lower + random.nextInt(upper - lower + 1);
            String biome = world.getBiome(x, y, z).getKey().getKey();
            if (!ore.biomes().contains(biome)) continue;
            generateVein(world, x, y, z, ore.block(), random);
        }
    }

    private void generateVein(World world, int x, int y, int z, Material ore, Random random) {
        int size = 3 + random.nextInt(3);
        for (int i = 0; i < size; i++) {
            var block = world.getBlockAt(x, y, z);
            if (block.getType() == Material.STONE || block.getType() == Material.DEEPSLATE || block.getType() == Material.TUFF) {
                block.setType(ore, false);
                tracker.mark(block);
            }
            x += random.nextInt(3) - 1;
            y += random.nextInt(3) - 1;
            z += random.nextInt(3) - 1;
        }
    }
}
