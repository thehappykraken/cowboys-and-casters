package com.skyborn.forager.paper.command;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.DeploymentDiagnostics;
import com.skyborn.forager.paper.magic.MagicAffinity;
import com.skyborn.forager.paper.magic.SpellCatalog;
import com.skyborn.forager.paper.npc.NpcService;
import com.skyborn.forager.paper.testing.SoloTestMode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class ForagerCommand implements CommandExecutor, TabCompleter {
    private final ForagerPaperPlugin plugin;
    public ForagerCommand(ForagerPaperPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("menu")) { Player player = player(sender); if (player != null) plugin.menus().openChapter(player); return true; }
        String root = args[0].toLowerCase(Locale.ROOT);
        if (root.equals("help")) { help(sender); return true; }
        if (root.equals("status")) { status(sender, args.length > 1 ? target(sender, args[1]) : player(sender)); return true; }
        if (root.equals("story") || root.equals("rewards") || root.equals("ancientforge")) { if(!(sender instanceof Player) && root.equals("story")){sender.sendMessage(plugin.campaign().objective());sender.sendMessage(plugin.community().status());sender.sendMessage("Discoveries needed: "+plugin.openProgression().blockers());return true;}Player p=player(sender);if(p!=null){if(root.equals("story"))plugin.openProgression().openStory(p);else if(root.equals("rewards"))plugin.openProgression().openRewards(p);else plugin.openProgression().ancientForge(p);}return true; }
        if (root.equals("campaign") && args.length==2 && args[1].equalsIgnoreCase("objective")){sender.sendMessage(plugin.campaign().objective());return true;}
        if (root.equals("contribute")) { Player player = player(sender); if (player != null && args.length >= 3) plugin.community().contribute(player, args[1], integer(args[2], 1)); else sender.sendMessage("Usage: /forager contribute <item> <amount>"); return true; }
        if(root.equals("talk") || root.equals("trade") || root.equals("service")) {
            Player p=player(sender);if(p==null)return true;
            if(args.length<2){sender.sendMessage("/forager "+root+" <npc role>");return true;}
            if(root.equals("talk"))plugin.openProgression().dialogue(p,args[1],args.length>2?args[2]:"greeting");
            else if(root.equals("trade"))plugin.openProgression().shop(p,args[1]);
            else plugin.openProgression().service(p,args[1]);return true;
        }
        if (root.equals("evertorch")) {
            sender.sendMessage("Evertorch: combine an Evertorch Ember, Blaze Rod and Stick vertically in a crafting table, or ask the Mine Foreman to assemble it after the first excavation stage.");
            sender.sendMessage("The Mine Foreman sells embers at that stage. Hold the Evertorch in either hand for light; right-click a block with it in your main hand to place a torch (64 charges).");
            if(plugin.getConfig().getBoolean("compatibility.disable-automatic-world-edits",false))sender.sendMessage("Held light is disabled by this server's automatic-world-edits setting.");
            return true;
        }
        if (root.equals("wagon")) return wagon(sender, Arrays.copyOfRange(args, 1, args.length));
        if (!sender.hasPermission("forager.admin")) { sender.sendMessage(Component.text("You do not have permission.", NamedTextColor.RED)); return true; }
        try {
            switch (root) {
                case "give" -> { if (args.length < 3) throw new IllegalArgumentException("/forager give <player> <item> [amount]"); Player target = target(sender, args[1]); require(target); target.getInventory().addItem(plugin.items().create(args[2], args.length > 3 ? integer(args[3], 1) : 1)); }
                case "build" -> sender.sendMessage("FORAGER release " + plugin.release().release() + " | build " + plugin.getPluginMeta().getVersion() + " | state schema " + plugin.release().stateSchema() + " | clothing revision " + plugin.release().clothingRevision());
                case "inspect" -> {Player p=player(sender);require(p);var stack=p.getInventory().getItemInMainHand();sender.sendMessage("Item: "+plugin.items().id(stack).orElse("vanilla")+" | carrier "+stack.getType());if(stack.hasItemMeta()){var meta=stack.getItemMeta();sender.sendMessage("Model: "+meta.getItemModel()+" | revision "+meta.getPersistentDataContainer().getOrDefault(plugin.keys().itemRevision,PersistentDataType.INTEGER,0));if(meta.hasEquippable())sender.sendMessage("Equipment: "+meta.getEquippable().getSlot()+" | asset "+meta.getEquippable().getModel());}}

                case "setup" -> { DeploymentDiagnostics.report(plugin,sender); sender.sendMessage("Finale blockers: "+plugin.openProgression().blockers()); sender.sendMessage("Party capacity: "+Bukkit.getMaxPlayers()+" slots; required "+plugin.getConfig().getInt("campaign.minimum-finale-players",6)); }
                case "excavation" -> {if(args.length!=3 || !args[1].equals("returnlegacy"))throw new IllegalArgumentException("/forager excavation returnlegacy <recipient>");Player p=target(sender,args[2]);require(p);plugin.community().returnLegacy(p);}
                case "grant" -> grant(sender, args);
                case "skill" -> { if (args.length < 3 || !args[1].equalsIgnoreCase("unlock")) throw new IllegalArgumentException("/forager skill unlock <skill> [player]"); Player target = args.length > 3 ? target(sender, args[3]) : player(sender); require(target); plugin.progression().unlock(target, args[2]); }
                case "awaken_magic" -> { Player target = args.length > 1 ? target(sender, args[1]) : player(sender); require(target); var profile = plugin.profiles().get(target.getUniqueId()); profile.magicAwakened(true); plugin.campaign().advance("magic_awakened"); plugin.profiles().save(profile); target.sendMessage(Component.text("World magic awakened by an administrator.", NamedTextColor.LIGHT_PURPLE)); }
                case "npc" -> npc(sender, args);
                case "finale" -> finale(sender, args);
                case "campaign" -> campaign(sender, args);
                case "enchant" -> enchant(sender, args);
                case "selftest" -> selfTest(sender);
                case "testmode" -> testmode(sender, args);
                case "event" -> { if (args.length<2) throw new IllegalArgumentException("/forager event start <type> | finish"); if (args[1].equals("finish")) plugin.weeklyEvents().finish(); else if (args.length>2 && args[1].equals("start")) plugin.weeklyEvents().start(args[2]); }
                case "reload" -> { plugin.reloadConfig(); plugin.protection().reload(); sender.sendMessage("FORAGER configuration reloaded."); }
                case "doctor" -> { if (args.length > 1 && args[1].equalsIgnoreCase("worldgen")) DeploymentDiagnostics.worldgen(plugin, sender); else DeploymentDiagnostics.report(plugin, sender); }
                default -> help(sender);
            }
        } catch (IllegalArgumentException exception) { sender.sendMessage(Component.text(exception.getMessage(), NamedTextColor.RED)); }
        return true;
    }

    private void testmode(CommandSender sender, String[] args) {
        if (args.length == 1 || (args.length == 2 && args[1].equalsIgnoreCase("status"))) {
            sender.sendMessage("Solo progression testing: " + (SoloTestMode.enabled(plugin) ? "ON" : "OFF"));
            return;
        }
        if (args.length != 3 || !args[1].equalsIgnoreCase("solo") || !(args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            throw new IllegalArgumentException("/forager testmode <status|solo on|solo off>");
        }
        boolean enabled = args[2].equalsIgnoreCase("on");
        if(enabled)throw new IllegalArgumentException("Legacy progression bypass retired. Use /forager finale test start for an isolated encounter.");
        plugin.getConfig().set("testing.solo-progression", enabled);
        plugin.saveConfig();
        plugin.campaign().reevaluate();
        plugin.community().reevaluate();
        sender.sendMessage("Solo progression testing " + (enabled ? "ON: one explorer can satisfy player-count gates and fill all six separate Beacons." : "OFF: normal multiplayer requirements restored."));
        sender.sendMessage("Campaign progress and consumed items persist. Turning this mode off does not rewind the test.");
        plugin.getLogger().info("Solo progression testing " + (enabled ? "enabled" : "disabled") + " by " + sender.getName());
    }

    private void grant(CommandSender sender, String[] args) {
        if (args.length < 4) throw new IllegalArgumentException("/forager grant <knowledge|artisan|mastery> <player> [culture] <amount>");
        Player target = target(sender, args[2]); require(target); var profile = plugin.profiles().get(target.getUniqueId());
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "knowledge" -> profile.grantKnowledge(integer(args[3], 0));
            case "artisan" -> profile.grantArtisanPoints(integer(args[3], 0));
            case "mastery" -> { if (args.length < 5) throw new IllegalArgumentException("/forager grant mastery <player> <culture> <amount>"); profile.grantMastery(args[3].toLowerCase(Locale.ROOT), integer(args[4], 0)); }
            default -> throw new IllegalArgumentException("Unknown progression resource.");
        }
        plugin.profiles().save(profile); status(sender, target);
    }

    private boolean wagon(CommandSender sender, String[] args) {
        Player player = player(sender); if (player == null) return true;
        if (args.length == 0) { sender.sendMessage("/forager wagon <spawn|load|unload|board|storage|remove>"); return true; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "spawn" -> {
                boolean admin = sender.hasPermission("forager.admin");
                if (!admin && plugin.items().count(player.getInventory(), "freight_wagon") < 1) { sender.sendMessage("You need a Freight Wagon item."); return true; }
                var id = plugin.wagons().place(player, player.getLocation(), player.getLocation().getBlock().getRelative(BlockFace.DOWN));
                if (id != null) { if (!admin) plugin.items().consume(player.getInventory(), "freight_wagon", 1); sender.sendMessage("Freight wagon placed."); }
            }
            case "load" -> sender.sendMessage("Loaded " + plugin.wagons().loadNearby(player) + " villagers into rear seats.");
            case "unload" -> sender.sendMessage("Unloaded "+plugin.wagons().unloadNearby(player)+" passengers safely.");
            case "board" -> sender.sendMessage(plugin.wagons().board(player) ? "You board the rear bench." : "No open wagon seat nearby.");
            case "storage" -> plugin.wagons().openPage(player, args.length > 1 ? integer(args[1], 1) : 1);
            case "remove" -> plugin.wagons().remove(player);
            default -> sender.sendMessage("/forager wagon <spawn|load|unload|board|storage 1|2|remove>");
        }
        return true;
    }

    private void npc(CommandSender sender, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("spawn")) throw new IllegalArgumentException("/forager npc spawn <type>");
        Player player = player(sender); require(player); plugin.npcs().spawn(player.getLocation(), args[2]); sender.sendMessage("Spawned " + args[2] + ".");
    }

    private void finale(CommandSender sender, String[] args) {
        if (args.length < 2) throw new IllegalArgumentException("/forager finale <setarena|status|start|reset>");
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "setarena" -> { Player player = player(sender); require(player); plugin.finale().setArena(player.getLocation()); sender.sendMessage("Finale arena center saved."); }
            case "status" -> sender.sendMessage(plugin.finale().status());
            case "test" -> {if(args.length!=3)throw new IllegalArgumentException("/forager finale test start|stop");if(args[2].equals("start")){Player p=player(sender);require(p);sender.sendMessage(plugin.finale().startTest(p)?"TEST encounter started. No campaign rewards or unlocks.":"A production encounter is already active.");}else if(args[2].equals("stop"))plugin.finale().stopTest();else throw new IllegalArgumentException("Use start or stop");}
            case "start" -> sender.sendMessage(plugin.finale().requestStart() ? "Ten-second countdown started." : plugin.finale().readiness());
            case "clear" -> { plugin.finale().clearDeposits(); sender.sendMessage("Sigils queued for return to their owners; deposits cleared."); }
            case "reset" -> { plugin.finale().reset(); sender.sendMessage("Active finale actors reset; Sigil deposits retained."); }
            default -> throw new IllegalArgumentException("/forager finale <setarena|status|start|reset>");
        }
    }

    private void campaign(CommandSender sender, String[] args) {
        if (args.length < 2) throw new IllegalArgumentException("/forager campaign <setmine|objective>");
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "setmine" -> { Player player = player(sender); require(player); plugin.campaign().setMine(player.getLocation()); sender.sendMessage("Mine discovery center saved."); }
            case "objective" -> sender.sendMessage(plugin.campaign().objective());
            default -> throw new IllegalArgumentException("/forager campaign <setmine|objective>");
        }
    }

    private void enchant(CommandSender sender, String[] args) {
        if (args.length < 2) throw new IllegalArgumentException("/forager enchant <id> [level]");
        Player player = player(sender); require(player); var stack = player.getInventory().getItemInMainHand(); String id = args[1].toLowerCase(Locale.ROOT); int level = args.length > 2 ? integer(args[2], 1) : 1;
        if (id.equals("soul_bound")) { var meta = stack.getItemMeta(); meta.getPersistentDataContainer().set(plugin.keys().soulbound, PersistentDataType.BYTE, (byte) 1); meta.setEnchantmentGlintOverride(true); stack.setItemMeta(meta); }
        else plugin.equipment().setEnchantment(stack, id, Math.max(1, Math.min(3, level)));
        sender.sendMessage("Applied " + id + " " + level + ".");
    }

    private void selfTest(CommandSender sender) {
        var failures = new ArrayList<String>();
        var warnings = new ArrayList<String>();
        int checks = 0;

        for (String id : plugin.items().knownIds()) {
            checks++;
            try {
                var stack = plugin.items().create(id);
                if (stack.getType().isAir()) failures.add("Item is air: " + id);
                else if (!plugin.items().id(stack).orElse("").equals(id)) failures.add("Item ID did not round-trip: " + id);
            } catch (RuntimeException exception) {
                failures.add("Item failed to construct: " + id + " (" + exception.getMessage() + ")");
            }
        }

        for (var entry : SpellCatalog.all().entrySet()) {
            checks++;
            var spell = entry.getValue();
            if (!entry.getKey().equals(spell.id())) failures.add("Spell map key mismatch: " + entry.getKey());
            if (spell.manaCost() <= 0 || spell.tier() < 1 || spell.tier() > 4) failures.add("Invalid spell cost or tier: " + spell.id());
            if (SpellCatalog.summary(spell.id()).startsWith("Undocumented")) failures.add("Missing spell summary: " + spell.id());
        }

        var recipeIds = List.of(
                "arcane_hood", "arcane_robe", "freight_wagon", "horse_harness", "arcane_workbench", "equipment_forge", "evertorch",
                "flame_orb", "flame_wand", "flame_staff", "frost_orb", "frost_wand", "frost_staff",
                "wind_orb", "wind_wand", "wind_staff", "light_orb", "light_wand", "light_staff",
                "defense_orb", "defense_wand", "defense_staff", "blast_orb", "blast_wand", "blast_staff",
                "strike_orb", "strike_wand", "strike_staff", "darkness_orb", "darkness_wand", "darkness_staff",
                "arcane_leggings", "arcane_fabric", "excavation_ledger", "sigil_beacon", "breach_plinth", "runebound_trim", "stargazer_trim"
        );
        for (String id : recipeIds) {
            checks++;
            if (Bukkit.getRecipe(new NamespacedKey(plugin, id)) == null) failures.add("Recipe is not registered: " + id);
        }

        for (String id : List.of("flame", "frost", "wind", "light", "defense", "blast", "strike", "darkness")) {
            checks++;
            if (Registry.TRIM_MATERIAL.get(new NamespacedKey("forager", id)) == null) failures.add("Trim material is not loaded: forager:" + id);
        }
        for (String id : List.of("runebound", "stargazer")) {
            checks++;
            if (Registry.TRIM_PATTERN.get(new NamespacedKey("forager", id)) == null) failures.add("Trim pattern is not loaded: forager:" + id);
        }

        for (var stage : plugin.community().stages()) for (String id : stage.requirements().keySet()) {
            checks++;
            if (id.startsWith("forager:")) {
                if (!plugin.items().knownIds().contains(id.substring(8))) failures.add("Unknown Ledger item in " + stage.id() + ": " + id);
            } else {
                var material = Material.matchMaterial(id);
                if (material == null || !material.isItem()) failures.add("Invalid Ledger material in " + stage.id() + ": " + id);
            }
        }
        checks++;
        if (Bukkit.getWorlds().isEmpty()) failures.add("No server world is loaded");
        checks++;
        if (plugin.getConfig().getInt("campaign.minimum-finale-players", 0) < 2) failures.add("campaign.minimum-finale-players must be at least two");
        checks++;
        if (plugin.getConfig().getInt("campaign.sigils-required", 0) != 6) failures.add("Chapter I requires exactly six Sigil Beacons");
        checks++;
        if (plugin.getConfig().getInt("wagons.inventory-size", 0) != 108) failures.add("Wagon storage must be 108 slots");
        checks++;
        if (plugin.getConfig().getString("resource-pack.url", "").isBlank()) warnings.add("Resource-pack URL is blank; expected in an isolated smoke test");

        for (String failure : failures) sender.sendMessage("[FORAGER-SELFTEST] FAIL: " + failure);
        for (String warning : warnings) sender.sendMessage("[FORAGER-SELFTEST] WARN: " + warning);
        String result = failures.isEmpty() ? "PASS" : "FAIL";
        sender.sendMessage("FORAGER_SELFTEST_RESULT=" + result + " checks=" + checks + " failures=" + failures.size() + " warnings=" + warnings.size());
    }

    private void status(CommandSender sender, Player player) {
        if (player == null) return; var profile = plugin.profiles().get(player.getUniqueId());
        sender.sendMessage(Component.text("FORAGER | " + player.getName(), NamedTextColor.GOLD));
        sender.sendMessage("Knowledge " + profile.knowledge() + " | Artisan " + profile.artisanPoints() + " | Mana " + (int) profile.mana() + "/" + (int) profile.maximumMana());
        sender.sendMessage("Mastery " + profile.mastery() + " | Skills " + profile.skills().size() + " | Spells " + profile.spells().size());
        sender.sendMessage("Shared objective: " + plugin.campaign().objective()); sender.sendMessage("Finale: " + plugin.finale().status());
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Component.text("FORAGER Paper", NamedTextColor.GOLD));
        sender.sendMessage("/forager menu, status, contribute <item> <amount>");
        sender.sendMessage("/forager wagon load|board|storage 1|2");
        if (sender.hasPermission("forager.admin")) sender.sendMessage("Admin: testmode, doctor, give, grant, awaken_magic, npc spawn, campaign, finale, event, enchant, selftest, reload");
    }

    private Player player(CommandSender sender) { if (sender instanceof Player player) return player; sender.sendMessage("This command requires a player."); return null; }
    private Player target(CommandSender sender, String name) { return name.equals("@s") ? player(sender) : Bukkit.getPlayerExact(name); }
    private void require(Object value) { if (value == null) throw new IllegalArgumentException("Player not found."); }
    private int integer(String value, int fallback) { try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return fallback; } }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            var commands = new ArrayList<>(List.of("menu", "story", "rewards", "ancientforge", "build", "inspect", "setup", "status", "contribute", "wagon", "give", "grant", "skill", "awaken_magic", "npc", "campaign", "finale", "enchant", "selftest", "testmode", "reload"));
            if (sender.hasPermission("forager.admin")) commands.add("doctor");
            return filter(args[0], commands);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("testmode")) return filter(args[1], List.of("status", "solo"));
        if (args.length == 3 && args[0].equalsIgnoreCase("testmode") && args[1].equalsIgnoreCase("solo")) return filter(args[2], List.of("on", "off"));
        if (args.length == 2 && args[0].equalsIgnoreCase("npc")) return List.of("spawn");
        if (args.length == 3 && args[0].equalsIgnoreCase("npc")) return filter(args[2], new ArrayList<>(NpcService.TYPES));
        if (args.length == 2 && args[0].equalsIgnoreCase("wagon")) return filter(args[1], List.of("spawn", "load", "unload", "board", "storage", "remove"));
        if (args.length == 2 && args[0].equalsIgnoreCase("finale")) return filter(args[1], List.of("setarena", "status", "start", "reset", "test"));
        if (args.length == 3 && args[0].equalsIgnoreCase("finale") && args[1].equals("test")) return filter(args[2],List.of("start","stop"));
        if (args.length == 2 && args[0].equalsIgnoreCase("campaign")) return filter(args[1], List.of("setmine", "objective"));
        if (args.length == 2 && args[0].equalsIgnoreCase("enchant")) return filter(args[1], List.of("combo", "charging_leap", "soul_bound", "potency", "conservation", "quickcasting", "expansion", "reservoir", "channeling", "warding", "lingering"));
        return List.of();
    }
    private List<String> filter(String prefix, List<String> values) { String lower = prefix.toLowerCase(Locale.ROOT); return values.stream().filter(value -> value.startsWith(lower)).sorted().toList(); }
}
