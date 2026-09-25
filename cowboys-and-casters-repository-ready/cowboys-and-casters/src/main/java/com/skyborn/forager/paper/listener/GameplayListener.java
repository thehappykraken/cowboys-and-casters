package com.skyborn.forager.paper.listener;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.magic.MagicAffinity;
import com.skyborn.forager.paper.magic.SpellCatalog;
import com.skyborn.forager.paper.ui.MenuService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class GameplayListener implements Listener {
    private static final Set<String> PLACEABLE = Set.of("arcane_workbench", "equipment_forge", "excavation_ledger", "ancient_evertorch", "sigil_beacon", "breach_plinth", "forge_doors");
    private static final int[] AFFINITY_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19};
    private final ForagerPaperPlugin plugin;
    private final PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();
    private final Map<UUID, Long> leapCharge = new java.util.HashMap<>();

    public GameplayListener(ForagerPaperPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.profiles().get(event.getPlayer().getUniqueId());
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        String hash = plugin.getConfig().getString("resource-pack.sha1", "").trim();
        if (!url.isEmpty() && hash.matches("[0-9a-f]{40}")) event.getPlayer().setResourcePack(url, hash, plugin.getConfig().getBoolean("resource-pack.required", true), Component.text(plugin.getConfig().getString("resource-pack.prompt", "FORAGER visuals")));
        event.getPlayer().sendMessage(Component.text("FORAGER Chapter I", NamedTextColor.GOLD).append(Component.text(" | /forager menu | " + plugin.campaign().objective(), NamedTextColor.GRAY)));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) { plugin.dynamicLights().remove(event.getPlayer()); plugin.profiles().unload(event.getPlayer().getUniqueId()); plugin.mana().hide(event.getPlayer()); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getItem() == null) return;
        Player player = event.getPlayer(); ItemStack held = event.getItem(); String id = plugin.items().id(held).orElse("");
        if (player.isSneaking() && plugin.equipment().isEnchantmentBook(held)) {
            event.setCancelled(true); plugin.equipment().applyBook(player, held, player.getInventory().getItemInOffHand()); return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked != null) {
            String object = plugin.objects().get(clicked.getLocation());
            if (object != null && handleObject(player, object, clicked, held)) { event.setCancelled(true); return; }
        }
        if (id.equals("freight_wagon") && clicked != null) {
            event.setCancelled(true); plugin.wagons().spawn(clicked.getRelative(event.getBlockFace()).getLocation().add(0.5, 0.2, 0.5), player); consume(player, held); return;
        }
        if (PLACEABLE.contains(id) && clicked != null) {
            event.setCancelled(true); placeObject(player, id, clicked.getRelative(event.getBlockFace()).getLocation()); consume(player, held); return;
        }
        if (id.startsWith("scroll_") && nearObject(player.getLocation(), "arcane_workbench", 5)) {
            event.setCancelled(true); String spellId = id.substring("scroll_".length()); var spell = SpellCatalog.get(spellId);
            if (spell == null) return; var profile = plugin.profiles().get(player.getUniqueId());
            if (profile.spells().add(spellId)) { consume(player, held); plugin.profiles().save(profile); player.sendMessage(Component.text("Learned " + spell.name() + ".", NamedTextColor.LIGHT_PURPLE)); }
            else player.sendMessage(Component.text("You already know this spell.", NamedTextColor.GRAY));
            return;
        }
        if (id.equals("evertorch") && clicked != null) {
            event.setCancelled(true); Block target = clicked.getRelative(event.getBlockFace()); if (!target.isEmpty()) return; target.setType(Material.TORCH); plugin.objects().put(target.getLocation(), "evertorch_flame"); damageEvertorch(held, player); return;
        }
        if (plugin.magic().isFocus(held) && event.getAction().name().startsWith("RIGHT")) {
            event.setCancelled(true); if (plugin.magic().cast(player, held)) plugin.campaign().record("cast", player.getUniqueId());
        }
    }

    private boolean handleObject(Player player, String object, Block block, ItemStack held) {
        return switch (object) {
            case "arcane_workbench" -> { plugin.menus().openArcane(player); yield true; }
            case "equipment_forge" -> { plugin.menus().openForge(player); yield true; }
            case "excavation_ledger" -> { openLedger(player); yield true; }
            case "sigil_beacon" -> plugin.finale().deposit(player, block.getLocation(), held);
            case "breach_plinth" -> { if (!plugin.finale().active()) plugin.finale().start(); yield true; }
            default -> false;
        };
    }

    private void placeObject(Player player, String id, Location base) {
        if (id.equals("forge_doors")) {
            for (int x = -2; x <= 1; x++) for (int y = 0; y < 6; y++) base.clone().add(x, y, 0).getBlock().setType(Material.BARRIER);
            ItemDisplay display = base.getWorld().spawn(base.clone().add(-0.5, 0, 0.5), ItemDisplay.class, entity -> {
                ItemStack visual; try { visual = plugin.items().create("forge_doors_entity"); } catch (IllegalArgumentException ignored) { visual = plugin.items().create("forge_doors"); }
                entity.setItemStack(visual); entity.setPersistent(true); entity.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1, 1, 1), new Quaternionf()));
                entity.getPersistentDataContainer().set(plugin.keys().placedObject, PersistentDataType.STRING, "forge_doors");
            });
        } else base.getBlock().setType(plugin.objects().blockMaterial(id));
        plugin.objects().put(base, id); player.getWorld().playSound(base, Sound.BLOCK_COPPER_PLACE, 1, 0.8f);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        String object = plugin.objects().remove(event.getBlock().getLocation());
        if (object != null) {
            event.setDropItems(false);
            if (object.equals("evertorch_flame")) return;
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), plugin.items().create(object)); return;
        }
        if (event.getBlock().getType() == Material.PEARLESCENT_FROGLIGHT) {
            event.setDropItems(false);
            boolean silk = event.getPlayer().getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH);
            if (silk) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), plugin.items().create("ancient_evertorch"));
            else if (ThreadLocalRandom.current().nextDouble() < 0.35) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), plugin.items().create("evertorch_ember"));
            return;
        }
        String shard = switch (event.getBlock().getType()) {
            case ORANGE_GLAZED_TERRACOTTA -> "flame_shard";
            case LIGHT_BLUE_GLAZED_TERRACOTTA -> "frost_shard";
            case LIME_GLAZED_TERRACOTTA -> "wind_shard";
            case YELLOW_GLAZED_TERRACOTTA -> "light_shard";
            case BLUE_GLAZED_TERRACOTTA -> "defense_shard";
            case RED_GLAZED_TERRACOTTA -> "blast_shard";
            case PURPLE_GLAZED_TERRACOTTA -> "strike_shard";
            case BLACK_GLAZED_TERRACOTTA -> "darkness_shard";
            default -> null;
        };
        if (shard != null) {
            event.setDropItems(false); int fortune = event.getPlayer().getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.FORTUNE);
            int amount = 1 + (fortune > 0 ? ThreadLocalRandom.current().nextInt(fortune + 1) : 0);
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), plugin.items().create(shard, amount));
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && event.getEntity() instanceof LivingEntity target) plugin.equipment().onHit(player, target, player.getInventory().getItemInMainHand());
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        Player player = event.getPlayer(); int level = plugin.equipment().enchantment(player.getInventory().getBoots(), "charging_leap"); if (level <= 0) return;
        if (event.getInput().isSprint() && !event.getInput().isJump()) leapCharge.putIfAbsent(player.getUniqueId(), System.currentTimeMillis());
        if (event.getInput().isJump() && leapCharge.containsKey(player.getUniqueId())) {
            long elapsed = Math.min(1800, System.currentTimeMillis() - leapCharge.remove(player.getUniqueId())); double charge = elapsed / 1800.0;
            player.setVelocity(player.getLocation().getDirection().multiply(0.35 + charge * 0.3).setY(0.45 + charge * (0.35 + level * 0.12)));
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 30, 0.5, 0.1, 0.5, 0.03);
        }
    }

    @EventHandler
    public void onLoot(LootGenerateEvent event) {
        String key = event.getLootTable().getKey().toString();
        if (!(key.contains("desert_pyramid") || key.contains("jungle_temple") || key.contains("ancient_city") || key.contains("stronghold") || key.contains("end_city") || key.contains("deepvault"))) return;
        if (ThreadLocalRandom.current().nextDouble() < (key.contains("deepvault") ? 0.75 : 0.18)) {
            List<String> spells = new ArrayList<>(SpellCatalog.all().keySet()); String spell = spells.get(ThreadLocalRandom.current().nextInt(spells.size())); event.getLoot().add(plugin.items().create("scroll_" + spell));
        }
        if (key.contains("deepvault") && ThreadLocalRandom.current().nextDouble() < 0.32) event.getLoot().add(plugin.items().create("deepvault_sigil"));
        if (ThreadLocalRandom.current().nextDouble() < (key.contains("deepvault") ? 0.10 : 0.025)) {
            String[] enchantments = {"combo", "charging_leap", "soul_bound", "potency", "conservation", "quickcasting", "expansion", "reservoir", "channeling", "warding", "lingering"};
            String enchantment = enchantments[ThreadLocalRandom.current().nextInt(enchantments.length)];
            int level = enchantment.equals("soul_bound") ? 1 : ThreadLocalRandom.current().nextInt(1, 4);
            event.getLoot().add(plugin.equipment().enchantmentBook(enchantment, level));
        }
        if (event.getEntity() instanceof Player player && (key.contains("aurelian") || key.contains("deepvault"))) plugin.campaign().record("ruin", player.getUniqueId());
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        String id = plugin.items().id(event.getItem().getItemStack()).orElse("");
        if (id.equals("relic_shard") || id.equals("aurelian_tablet") || id.equals("aurelian_insignia")) plugin.campaign().record("ruin", player.getUniqueId());
    }

    @EventHandler
    public void onMenu(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return; String title = plain.serialize(event.getView().title());
        if (!(title.equals(MenuService.CHAPTER) || title.equals(MenuService.SKILLS) || title.equals(MenuService.ARCANE) || title.equals(MenuService.FORGE) || title.equals("Orin the Antiquarian") || title.equals("Excavation Ledger"))) return;
        event.setCancelled(true); if (event.getRawSlot() < 0 || event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;
        if (title.equals(MenuService.CHAPTER) && event.getRawSlot() == 12) plugin.menus().openSkills(player);
        else if (title.equals(MenuService.SKILLS)) clickSkill(player, event.getCurrentItem());
        else if (title.equals(MenuService.ARCANE)) clickArcane(player, event.getRawSlot(), event.getCurrentItem());
        else if (title.equals(MenuService.FORGE) && (event.getRawSlot() == 11 || event.getRawSlot() == 13)) { if (plugin.equipment().upgradeHeld(player, event.getRawSlot() == 11 ? "damage" : "defense")) plugin.campaign().record("upgrade", player.getUniqueId()); }
        else if (title.equals("Orin the Antiquarian")) clickOrin(player, event.getRawSlot(), event.getCurrentItem());
    }

    private void clickSkill(Player player, ItemStack clicked) { String id = loreValue(clicked, "ID: "); if (id != null) plugin.progression().unlock(player, id); }
    private void clickArcane(Player player, int slot, ItemStack clicked) {
        ItemStack stack = player.getInventory().getItemInMainHand(); if (!plugin.magic().isFocus(stack)) { player.closeInventory(); return; }
        var focus = plugin.magic().focus(stack);
        int affinityIndex = -1; for (int i = 0; i < AFFINITY_SLOTS.length; i++) if (AFFINITY_SLOTS[i] == slot) affinityIndex = i;
        if (affinityIndex >= 0) {
            MagicAffinity affinity = MagicAffinity.values()[affinityIndex]; int cost = focus.nextShardCost(affinity); String shard = affinity.id() + "_shard";
            if (plugin.items().count(player.getInventory(), shard) < cost) { player.sendMessage(Component.text("Requires " + cost + " " + shard + ".", NamedTextColor.RED)); return; }
            plugin.items().consume(player.getInventory(), shard, cost); focus.improve(affinity); plugin.magic().save(stack, focus); plugin.menus().openArcane(player); return;
        }
        String spellId = loreValue(clicked, "Spell: "); if (spellId == null) return; var spell = SpellCatalog.get(spellId); if (spell == null || !focus.qualifies(spell)) { player.sendMessage(Component.text("This focus does not meet the spell requirements.", NamedTextColor.RED)); return; }
        boolean staff = plugin.items().id(stack).orElse("").contains("staff"); if ((spell.focusType().name().equals("STAFF")) != staff) { player.sendMessage(Component.text("That spell belongs to the other focus tree.", NamedTextColor.RED)); return; }
        int capacity = staff ? 6 : 4; if (!focus.loadedSpells().contains(spellId) && focus.loadedSpells().size() >= capacity) { player.sendMessage(Component.text("This focus has no open spell slot.", NamedTextColor.RED)); return; }
        focus.loadedSpells().add(spellId); focus.selectedSpell(spellId); plugin.magic().save(stack, focus); player.sendMessage(Component.text("Selected " + spell.name() + ".", NamedTextColor.LIGHT_PURPLE)); plugin.menus().openArcane(player);
    }

    private void clickOrin(Player player, int slot, ItemStack clicked) {
        if (clicked == null) return; int cost = switch (slot) { case 10 -> 8; case 12 -> 12; case 14 -> 24; case 16 -> 6; default -> 0; }; if (cost == 0) return;
        if (plugin.items().count(player.getInventory(), "relic_shard") < cost) { player.sendMessage(Component.text("Orin requires " + cost + " Relic Shards.", NamedTextColor.RED)); return; }
        plugin.items().consume(player.getInventory(), "relic_shard", cost); player.getInventory().addItem(clicked.clone()); plugin.campaign().record("meet_orin", player.getUniqueId()); player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 1, 1);
    }

    private void openLedger(Player player) {
        var inventory = org.bukkit.Bukkit.createInventory(null, 27, Component.text("Excavation Ledger")); var stage = plugin.community().current();
        if (stage == null) inventory.setItem(13, plugin.menus().icon(Material.LIME_DYE, "Sealed Depths Open", List.of("All four community stages are complete.")));
        else { inventory.setItem(4, plugin.menus().icon(Material.WRITABLE_BOOK, stage.title(), List.of("At least three distinct players must contribute."))); int slot = 10; for (var entry : stage.requirements().entrySet()) inventory.setItem(slot++, plugin.menus().icon(Material.CHEST, entry.getKey(), List.of(plugin.community().totals().getOrDefault(entry.getKey(), 0) + "/" + entry.getValue(), "/forager contribute " + entry.getKey() + " <amount>"))); }
        player.openInventory(inventory);
    }

    private String loreValue(ItemStack item, String prefix) { if (item == null || !item.hasItemMeta() || item.getItemMeta().lore() == null) return null; for (Component line : item.getItemMeta().lore()) { String text = plain.serialize(line); if (text.startsWith(prefix)) return text.substring(prefix.length()); } return null; }
    private boolean nearObject(Location location, String type, int radius) { for (var entry : plugin.objects().all().entrySet()) if (entry.getValue().equals(type)) { String[] p = entry.getKey().split(":"); if (p.length == 4 && p[0].equals(location.getWorld().getName())) { double dx = Double.parseDouble(p[1]) - location.getX(), dy = Double.parseDouble(p[2]) - location.getY(), dz = Double.parseDouble(p[3]) - location.getZ(); if (dx * dx + dy * dy + dz * dz <= radius * radius) return true; } } return false; }
    private void consume(Player player, ItemStack stack) { if (player.getGameMode() != GameMode.CREATIVE) stack.setAmount(stack.getAmount() - 1); }
    private void damageEvertorch(ItemStack stack, Player player) { var meta = stack.getItemMeta(); int charges = meta.getPersistentDataContainer().getOrDefault(plugin.keys().itemRevision, PersistentDataType.INTEGER, 64) - 1; if (charges <= 0) stack.setAmount(0); else { meta.getPersistentDataContainer().set(plugin.keys().itemRevision, PersistentDataType.INTEGER, charges); meta.lore(List.of(Component.text("Charges: " + charges + "/64", NamedTextColor.LIGHT_PURPLE))); stack.setItemMeta(meta); } player.sendActionBar(Component.text("Evertorch charges: " + Math.max(0, charges) + "/64")); }
}
