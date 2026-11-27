package com.skyborn.forager.paper;

import com.skyborn.forager.paper.finale.FinaleService;
import com.skyborn.forager.paper.npc.NpcService;
import java.util.HashSet;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.generator.structure.Structure;
import org.bukkit.persistence.PersistentDataType;

public final class DeploymentDiagnostics {
    private DeploymentDiagnostics() {
    }

    public static void report(ForagerPaperPlugin plugin, CommandSender sender) {
        sender.sendMessage("FORAGER " + plugin.getPluginMeta().getVersion() + " deployment check");
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        String sha1 = plugin.getConfig().getString("resource-pack.sha1", "").trim();
        boolean packReady = url.startsWith("https://") && sha1.matches("[0-9a-f]{40}");
        sender.sendMessage((packReady ? "OK" : "MISSING") + " resource pack URL and SHA-1" + (packReady ? " | client response still needs verification" : " | visuals cannot be delivered"));
        if (sender instanceof Player player) {
            sender.sendMessage("Your last resource pack status: " + player.getResourcePackStatus());
        }
        for (String id : new String[]{"aurelian_sunroad_shrine", "aurelian_fallen_watchpost", "aurelian_burial_vault", "grand_arcanum_deepvault"}) {
            boolean present = Registry.STRUCTURE.get(new NamespacedKey("forager", id)) != null;
            sender.sendMessage((present ? "OK" : "MISSING") + " structure registry forager:" + id);
        }
        for (String id : new String[]{"runebound", "stargazer"}) {
            boolean present = Registry.TRIM_PATTERN.get(new NamespacedKey("forager", id)) != null;
            sender.sendMessage((present ? "OK" : "MISSING") + " trim pattern forager:" + id);
        }
        if (sender.hasPermission("forager.admin")) {
            DeploymentDiagnostics.reportChapterSetup(plugin, sender);
        }
        sender.sendMessage("Loaded worlds: " + Bukkit.getWorlds().stream().map(world -> world.getName() + " [" + world.getEnvironment() + "]").toList());
        sender.sendMessage("Structure registry presence does not prove terrain generation. Use /locate in new terrain.");
        sender.sendMessage("Admins can run /forager doctor worldgen to search and inspect generated pieces.");
    }

    private static void reportChapterSetup(ForagerPaperPlugin plugin, CommandSender sender) {
        Location mine = plugin.campaign().mine();
        sender.sendMessage(mine != null && mine.isWorldLoaded() ? "OK Chapter I mine marker" : "MISSING Chapter I mine marker; use /forager campaign setmine");
        boolean arenaReady = plugin.finale().arena() != null && plugin.finale().arena().isWorldLoaded();
        sender.sendMessage(arenaReady ? "OK finale arena marker" : "MISSING finale arena marker; use /forager finale setarena");
        var seen = new HashSet<String>();
        for (World world : Bukkit.getWorlds()) for (Villager npc : world.getEntitiesByClass(Villager.class)) {
            String type = npc.getPersistentDataContainer().get(plugin.keys().npcType, PersistentDataType.STRING);
            if (type != null) seen.add(type);
        }
        var missing = NpcService.TYPES.stream().filter(type -> !seen.contains(type)).sorted().toList();
        sender.sendMessage(missing.isEmpty() ? "OK all six Chapter I NPCs" : "NOT SEEN in loaded chunks: " + String.join(", ", missing) + "; visit the town and rerun this check");
        var objects = plugin.objects().all().entrySet().stream()
            .map(entry -> new RegisteredObject(objectLocation(entry.getKey()), entry.getValue()))
            .filter(object -> object.location() != null).toList();
        for (String id : List.of("arcane_workbench", "equipment_forge", "excavation_ledger", "breach_plinth", "forge_doors")) {
            if (id.equals("forge_doors") && plugin.finale().victory()) { sender.sendMessage("OK Forge Doors opened by finale victory"); continue; }
            var matches = objects.stream().filter(object -> id.equals(object.type())).toList();
            Material material = plugin.objects().blockMaterial(id);
            if (matches.stream().anyMatch(object -> object.loaded() && object.location().getBlock().getType() == material)) sender.sendMessage("OK Chapter I station " + id);
            else if (matches.stream().anyMatch(object -> !object.loaded())) sender.sendMessage("UNVERIFIED Chapter I station " + id + "; load its chunk and rerun this check");
            else sender.sendMessage("MISSING Chapter I station " + id + "; place the FORAGER item");
        }
        if (arenaReady) {
            int loaded = 0, unloaded = 0;
            for (var object : objects) {
                if (!object.type().equals("sigil_beacon") || !plugin.finale().validBeacon(object.location())) continue;
                if (!object.loaded()) unloaded++;
                else if (object.location().getBlock().getType() == Material.BEACON) loaded++;
            }
            String status = loaded >= 6 ? "OK" : loaded + unloaded >= 6 ? "UNVERIFIED" : "MISSING";
            sender.sendMessage(status + " in-arena Sigil Beacons: " + loaded + " loaded, " + unloaded + " registered in unloaded chunks; need six");
        }
        double cap = FinaleService.serverHealthCap();
        for (String actor : List.of("sentinel", "conduit")) {
            double fallback = actor.equals("sentinel") ? 1024.0 : 100.0;
            double configured = plugin.getConfig().getDouble("finale." + actor + "-health", fallback);
            double effective = FinaleService.effectiveHealth(configured, fallback, cap);
            sender.sendMessage((configured == effective ? "OK " : "ADJUSTED ") + "finale " + actor + " health: " + effective + " (configured " + configured + "; server cap " + cap + ")");
        }
    }

    private static Location objectLocation(String encoded) {
        String[] parts = encoded.split(":");
        if (parts.length != 4) {
            return null;
        }
        World world = Bukkit.getWorld(parts[0]);
        if (world == null) {
            return null;
        }
        try {
            return new Location(world, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        }
        catch (NumberFormatException e) {
            return null;
        }
    }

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
        return plugin.getConfig().getString("resource-pack.url", "").trim().startsWith("https://") && plugin.getConfig().getString("resource-pack.sha1", "").trim().matches("[0-9a-f]{40}");
    }

    private record RegisteredObject(Location location, String type) {
        boolean loaded() {
            return location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4);
        }
    }
}
