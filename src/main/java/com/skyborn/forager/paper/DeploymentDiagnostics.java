package com.skyborn.forager.paper;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.World;

/** Read-only checks that distinguish a loaded plugin from a playable installation. */
public final class DeploymentDiagnostics {
    private DeploymentDiagnostics() { }

    public static void report(ForagerPaperPlugin plugin, CommandSender receiver) {
        receiver.sendMessage("FORAGER " + plugin.getPluginMeta().getVersion() + " deployment check");
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        String sha1 = plugin.getConfig().getString("resource-pack.sha1", "").trim();
        boolean packConfigured = url.startsWith("https://") && sha1.matches("[0-9a-f]{40}");
        receiver.sendMessage((packConfigured ? "OK" : "MISSING") + " resource pack URL and SHA-1" +
                (packConfigured ? " | client response still needs verification" : " | visuals cannot be delivered"));
        if (receiver instanceof Player player) receiver.sendMessage("Your last resource pack status: " + player.getResourcePackStatus());
        for (String id : new String[]{"aurelian_sunroad_shrine", "aurelian_fallen_watchpost", "aurelian_burial_vault", "grand_arcanum_deepvault"}) {
            boolean loaded = Registry.STRUCTURE.get(new NamespacedKey("forager", id)) != null;
            receiver.sendMessage((loaded ? "OK" : "MISSING") + " structure registry forager:" + id);
        }
        for (String id : new String[]{"runebound", "stargazer"}) {
            boolean loaded = Registry.TRIM_PATTERN.get(new NamespacedKey("forager", id)) != null;
            receiver.sendMessage((loaded ? "OK" : "MISSING") + " trim pattern forager:" + id);
        }
        receiver.sendMessage("Loaded worlds: " + Bukkit.getWorlds().stream().map(world -> world.getName() + " [" + world.getEnvironment() + "]").toList());
        receiver.sendMessage("Structure registry presence does not prove terrain generation. Use /locate in new terrain.");
        receiver.sendMessage("Admins can run /forager doctor worldgen to search and inspect generated pieces.");
    }

    @SuppressWarnings("deprecation")
    public static void worldgen(ForagerPaperPlugin plugin, CommandSender receiver) {
        World world = receiver instanceof Player player ? player.getWorld() : Bukkit.getWorlds().getFirst();
        if (world.getEnvironment() != World.Environment.NORMAL) {
            receiver.sendMessage("Run this check in the Overworld."); return;
        }
        for (String id : new String[]{"aurelian_sunroad_shrine", "grand_arcanum_deepvault"}) {
            var structure = Registry.STRUCTURE.get(new NamespacedKey("forager", id));
            if (structure == null) { receiver.sendMessage("MISSING registry forager:" + id); continue; }
            var origin = receiver instanceof Player player ? player.getLocation() : world.getSpawnLocation();
            var found = world.locateNearestStructure(origin, structure, 192, false);
            if (found == null) { receiver.sendMessage("NOT FOUND within 192 chunks: forager:" + id); continue; }
            var location = found.getLocation();
            int pieces = world.getChunkAt(location).getStructures().stream()
                    .filter(generated -> generated.getStructure().equals(structure))
                    .mapToInt(generated -> generated.getPieces().size()).max().orElse(0);
            receiver.sendMessage("forager:" + id + " near X " + location.getBlockX() + ", Z " + location.getBlockZ() + "; pieces visible in start chunk: " + pieces +
                    (pieces > 0 ? " | inspect in client" : " | check generated terrain and datapack"));
        }
    }

    public static boolean packConfigured(ForagerPaperPlugin plugin) {
        return plugin.getConfig().getString("resource-pack.url", "").trim().startsWith("https://")
                && plugin.getConfig().getString("resource-pack.sha1", "").trim().matches("[0-9a-f]{40}");
    }
}
