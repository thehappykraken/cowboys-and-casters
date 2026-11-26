package com.skyborn.forager.paper.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.magic.MagicAffinity;
import com.skyborn.forager.paper.npc.NpcService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class ForagerCommand implements BasicCommand {
    private final ForagerPaperPlugin plugin;
    public ForagerCommand(ForagerPaperPlugin plugin) { this.plugin = plugin; }

    @Override
    public void execute(CommandSourceStack source, String[] args) { run(source.getSender(), args); }

    private boolean run(CommandSender sender, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("menu")) { Player player = player(sender); if (player != null) plugin.menus().openChapter(player); return true; }
        String root = args[0].toLowerCase(Locale.ROOT);
        if (root.equals("help")) { help(sender); return true; }
        if (root.equals("status")) { status(sender, args.length > 1 ? target(sender, args[1]) : player(sender)); return true; }
        if (root.equals("contribute")) { Player player = player(sender); if (player != null && args.length >= 3) plugin.community().contribute(player, args[1], integer(args[2], 1)); else sender.sendMessage("Usage: /forager contribute <item> <amount>"); return true; }
        if (root.equals("wagon")) return wagon(sender, Arrays.copyOfRange(args, 1, args.length));
        if (!sender.hasPermission("forager.admin")) { sender.sendMessage(Component.text("You do not have permission.", NamedTextColor.RED)); return true; }
        try {
            switch (root) {
                case "give" -> { if (args.length < 3) throw new IllegalArgumentException("/forager give <player> <item> [amount]"); Player target = target(sender, args[1]); require(target); target.getInventory().addItem(plugin.items().create(args[2], args.length > 3 ? integer(args[3], 1) : 1)); }
                case "grant" -> grant(sender, args);
                case "skill" -> { if (args.length < 3 || !args[1].equalsIgnoreCase("unlock")) throw new IllegalArgumentException("/forager skill unlock <skill> [player]"); Player target = args.length > 3 ? target(sender, args[3]) : player(sender); require(target); plugin.progression().unlock(target, args[2]); }
                case "awaken_magic" -> { Player target = args.length > 1 ? target(sender, args[1]) : player(sender); require(target); var profile = plugin.profiles().get(target.getUniqueId()); profile.magicAwakened(true); plugin.profiles().save(profile); target.sendMessage(Component.text("Your mana awakens.", NamedTextColor.LIGHT_PURPLE)); }
                case "npc" -> npc(sender, args);
                case "finale" -> finale(sender, args);
                case "campaign" -> campaign(sender, args);
                case "enchant" -> enchant(sender, args);
                case "reload" -> { plugin.reloadConfig(); sender.sendMessage("FORAGER configuration reloaded."); }
                default -> help(sender);
            }
        } catch (IllegalArgumentException exception) { sender.sendMessage(Component.text(exception.getMessage(), NamedTextColor.RED)); }
        return true;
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
        if (args.length == 0) { sender.sendMessage("/forager wagon <spawn|load|board|storage>"); return true; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "spawn" -> { if (!sender.hasPermission("forager.admin") && !plugin.items().consume(player.getInventory(), "freight_wagon", 1)) { sender.sendMessage("You need a Freight Wagon item."); return true; } plugin.wagons().spawn(player.getLocation(), player); sender.sendMessage("Freight wagon placed."); }
            case "load" -> sender.sendMessage("Loaded " + plugin.wagons().loadNearby(player) + " villagers into rear seats.");
            case "board" -> sender.sendMessage(plugin.wagons().board(player) ? "You board the rear bench." : "No open wagon seat nearby.");
            case "storage" -> plugin.wagons().openPage(player, args.length > 1 ? integer(args[1], 1) : 1);
            default -> sender.sendMessage("/forager wagon <spawn|load|board|storage 1|2>");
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
            case "start" -> sender.sendMessage(plugin.finale().start() ? "Finale started." : "Finale requirements are not met.");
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
        if (sender.hasPermission("forager.admin")) sender.sendMessage("Admin: give, grant, awaken_magic, npc spawn, campaign, finale, enchant, reload");
    }

    private Player player(CommandSender sender) { if (sender instanceof Player player) return player; sender.sendMessage("This command requires a player."); return null; }
    private Player target(CommandSender sender, String name) { return name.equals("@s") ? player(sender) : Bukkit.getPlayerExact(name); }
    private void require(Object value) { if (value == null) throw new IllegalArgumentException("Player not found."); }
    private int integer(String value, int fallback) { try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return fallback; } }

    @Override
    public List<String> suggest(CommandSourceStack source, String[] args) {
        if (args.length == 1) return filter(args[0], List.of("menu", "status", "contribute", "wagon", "give", "grant", "skill", "awaken_magic", "npc", "campaign", "finale", "enchant", "reload"));
        if (args.length == 2 && args[0].equalsIgnoreCase("npc")) return List.of("spawn");
        if (args.length == 3 && args[0].equalsIgnoreCase("npc")) return filter(args[2], new ArrayList<>(NpcService.TYPES));
        if (args.length == 2 && args[0].equalsIgnoreCase("wagon")) return filter(args[1], List.of("spawn", "load", "board", "storage"));
        if (args.length == 2 && args[0].equalsIgnoreCase("finale")) return filter(args[1], List.of("setarena", "status", "start", "reset"));
        if (args.length == 2 && args[0].equalsIgnoreCase("campaign")) return filter(args[1], List.of("setmine", "objective"));
        if (args.length == 2 && args[0].equalsIgnoreCase("enchant")) return filter(args[1], List.of("combo", "charging_leap", "soul_bound", "potency", "conservation", "quickcasting", "expansion", "reservoir", "channeling", "warding", "lingering"));
        return List.of();
    }
    private List<String> filter(String prefix, List<String> values) { String lower = prefix.toLowerCase(Locale.ROOT); return values.stream().filter(value -> value.startsWith(lower)).sorted().toList(); }
}
