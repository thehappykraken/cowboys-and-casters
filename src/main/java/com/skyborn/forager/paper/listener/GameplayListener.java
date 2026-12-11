package com.skyborn.forager.paper.listener;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.community.WeeklyEventService;
import com.skyborn.forager.paper.magic.MagicAffinity;
import com.skyborn.forager.paper.magic.SpellCatalog;
import com.skyborn.forager.paper.item.StoredStats;
import com.skyborn.forager.paper.magic.SpellPresentation;
import com.skyborn.forager.paper.ui.ForagerMenu;
import com.skyborn.forager.paper.ui.MenuService;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.world.ChunkPopulateEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.StructureSearchResult;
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
    private final NamespacedKey generatedLights;
    private final Map<UUID, Long> leapCharge = new HashMap<>();
    private final Map<UUID, Long> surveyCooldown = new HashMap<>();
    private long globalSurveyReady;

    public GameplayListener(ForagerPaperPlugin plugin) { this.plugin = plugin; this.generatedLights=new NamespacedKey(plugin,"generated_vault_lights"); }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player joining = event.getPlayer();
        var joinedProfile=plugin.profiles().get(joining.getUniqueId());
        if (joinedProfile.rewards().add("migration:0.16-magic-initiates")) {
            if (joinedProfile.magicAwakened()) { joinedProfile.skills().add("forager:arcanum/wand_initiate"); joinedProfile.skills().add("forager:arcanum/staff_initiate"); }
            plugin.profiles().save(joinedProfile);
        }
        plugin.finale().claimReward(joining);
        plugin.deliveries().claim(joining);
        for (int slot=0;slot<joining.getInventory().getSize();slot++) {
            ItemStack old=joining.getInventory().getItem(slot); if (old!=null) joining.getInventory().setItem(slot,normalizeLoot(old));
        }
        discoverCoreRecipes(joining);
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        String hash = plugin.getConfig().getString("resource-pack.sha1", "").trim();
        if (!url.isEmpty() && hash.matches("[0-9a-f]{40}")) event.getPlayer().setResourcePack(url, hash, plugin.getConfig().getBoolean("resource-pack.required", true), Component.text(plugin.getConfig().getString("resource-pack.prompt", "FORAGER visuals")));
        else event.getPlayer().sendMessage(Component.text("FORAGER visuals are not configured on this server. Ask an admin to run /forager doctor.", NamedTextColor.RED));
        event.getPlayer().sendMessage(Component.text("FORAGER Chapter I", NamedTextColor.GOLD).append(Component.text(" | /forager menu | " + plugin.campaign().objective(), NamedTextColor.GRAY)));
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        plugin.getLogger().info("Resource pack for " + event.getPlayer().getName() + ": " + event.getStatus());
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD
                || event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED) {
            event.getPlayer().sendMessage(Component.text("FORAGER models will be missing until the server resource pack loads.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) { plugin.dynamicLights().remove(event.getPlayer()); plugin.profiles().unload(event.getPlayer().getUniqueId()); plugin.mana().hide(event.getPlayer()); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().name().startsWith("RIGHT")) return;
        if (event.useItemInHand() == Event.Result.DENY || event.getClickedBlock() != null && event.useInteractedBlock() == Event.Result.DENY) return;
        Player player = event.getPlayer(); ItemStack held = event.getItem() == null ? new ItemStack(Material.AIR) : event.getItem(); String id = plugin.items().id(held).orElse("");
        if (player.isSneaking() && plugin.equipment().isEnchantmentBook(held)) {
            event.setCancelled(true); plugin.equipment().applyBook(player, held, player.getInventory().getItemInOffHand()); return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked != null) {
            String object = plugin.objects().get(clicked.getLocation());
            boolean studyingScroll = "arcane_workbench".equals(object) && id.startsWith("scroll_");
            if (object != null && !studyingScroll && handleObject(player, object, clicked, held)) { event.setCancelled(true); return; }
        }
        if (id.equals("solar_fragment") && player.isSneaking()) {
            event.setCancelled(true); ItemStack target=player.getInventory().getItemInOffHand();
            String targetId=plugin.items().id(target).orElse("");
            if (!(targetId.contains("blade") || targetId.equals("aurelian_sunrise") || targetId.equals("obsidian_messenger"))) { player.sendMessage(Component.text("Hold a FORAGER weapon in your offhand.",NamedTextColor.RED)); return; }
            var meta=target.getItemMeta(); var core=new NamespacedKey("forager","solar_core");
            if (meta.getPersistentDataContainer().has(core,PersistentDataType.BYTE)) return;
            meta.getPersistentDataContainer().set(core,PersistentDataType.BYTE,(byte)1);target.setItemMeta(meta);consume(player,held);
            player.sendMessage(Component.text("Solar Fragment attached: 10% chance of +2 damage against undead, with a 2-second cooldown.",NamedTextColor.GOLD)); return;
        }
        if (id.equals("expedition_supply_crate") || id.equals("aurelian_coin_cache")) {
            event.setCancelled(true); consume(player,held);
            var rewards = id.equals("aurelian_coin_cache") ? List.of(plugin.items().create("relic_shard",4)) : List.of(new ItemStack(Material.BREAD,8),new ItemStack(Material.TORCH,16),new ItemStack(Material.COOKED_BEEF,4));
            for (ItemStack reward : rewards) player.getInventory().addItem(reward).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(),left));
            return;
        }
        if (id.equals("antiquarians_bell")) {
            event.setCancelled(true);
            boolean nearby=player.getWorld().getNearbyEntitiesByType(Villager.class,player.getLocation(),12).stream().anyMatch(npc -> "orin".equals(npc.getPersistentDataContainer().get(plugin.keys().npcType,PersistentDataType.STRING)));
            if (nearby) plugin.npcs().openOrin(player); else player.sendMessage(Component.text("Ring this bell near Orin.",NamedTextColor.GRAY)); return;
        }
        if (id.equals("freight_wagon") && clicked != null) {
            event.setCancelled(true);
            Block face = clicked.getRelative(event.getBlockFace());
            if (plugin.wagons().place(player, face.getLocation().add(0.5, 0.2, 0.5), clicked) != null) consume(player, held);
            return;
        }
        if (PLACEABLE.contains(id) && clicked != null) {
            event.setCancelled(true);
            if (placeObject(player, id, clicked.getRelative(event.getBlockFace()).getLocation(), clicked, held)) consume(player, held);
            return;
        }
        if (id.startsWith("scroll_") && nearObject(player.getLocation(), "arcane_workbench", 5)) {
            if (!plugin.campaign().has("magic_awakened")) {
                event.setCancelled(true); player.sendMessage(Component.text("Discover a FORAGER structure to awaken world magic first.", NamedTextColor.GRAY)); return;
            }
            event.setCancelled(true); String spellId = id.substring("scroll_".length()); var spell = SpellCatalog.get(spellId);
            if (spell == null) return; var profile = plugin.profiles().get(player.getUniqueId());
            if (profile.spells().add(spellId)) { plugin.progression().discover(player,"chapter1:learned_"+spellId,"arcanum",1,3,0); consume(player, held); plugin.profiles().save(profile); player.sendMessage(Component.text("Learned " + spell.name() + ".", NamedTextColor.LIGHT_PURPLE)); }
            else player.sendMessage(Component.text("You already know this spell.", NamedTextColor.GRAY));
            return;
        }
        if (id.equals("evertorch") && clicked != null) {
            event.setCancelled(true); Block target = clicked.getRelative(event.getBlockFace()); if (!target.isEmpty()) return;
            var old=target.getState(); target.setType(Material.TORCH,false);
            BlockPlaceEvent placement=new BlockPlaceEvent(target,old,clicked,held.clone(),player,true,EquipmentSlot.HAND);
            plugin.getServer().getPluginManager().callEvent(placement);
            old.update(true,false);
            if (placement.isCancelled() || !placement.canBuild()) { old.update(true,false); return; } target.setType(Material.TORCH); plugin.evertorchTorches().mark(target); damageEvertorch(held, player); return;
        }
        if (id.equals("deepvault_survey") && event.getAction().name().startsWith("RIGHT")) {
            event.setCancelled(true); locateDeepvault(player); return;
        }
        if (plugin.magic().isFocus(held) && event.getAction().name().startsWith("RIGHT")) {
            event.setCancelled(true); if (plugin.magic().cast(player, held)) { plugin.campaign().record("cast", player.getUniqueId()); plugin.openProgression().earn(player,"arcane/first_spell"); }
        }
    }

    private boolean handleObject(Player player, String object, Block block, ItemStack held) {
        return switch (object) {
            case "arcane_workbench" -> { if (!plugin.campaign().has("magic_awakened")) player.sendMessage("Magic is dormant. Discover a generated FORAGER structure to awaken it for everyone."); else plugin.menus().openArcane(player); yield true; }
            case "equipment_forge" -> { plugin.menus().openForge(player); yield true; }
            case "excavation_ledger" -> { plugin.openProgression().openStory(player); yield true; }
            case "sigil_beacon" -> plugin.finale().deposit(player, block.getLocation(), held);
            case "breach_plinth" -> { plugin.openProgression().readiness(player); yield true; }
            default -> false;
        };
    }

    private boolean placeObject(Player player, String id, Location base, Block clicked, ItemStack held) {
        List<Block> footprint = new ArrayList<>();
        if (id.equals("forge_doors")) {
            for (int x = -2; x <= 1; x++) for (int y = 0; y < 6; y++) footprint.add(base.clone().add(x, y, 0).getBlock());
        } else footprint.add(base.getBlock());
        for (Block target : footprint) {
            if (!target.isEmpty() || plugin.objects().get(target.getLocation()) != null) {
                player.sendMessage(Component.text("The placement area must be clear.", NamedTextColor.RED)); return false;
            }
            var old=target.getState();
            target.setType(id.equals("forge_doors") ? Material.BARRIER : plugin.objects().blockMaterial(id),false);
            BlockPlaceEvent placement = new BlockPlaceEvent(target, old, clicked, held.clone(), player, true, EquipmentSlot.HAND);
            plugin.getServer().getPluginManager().callEvent(placement);
            old.update(true,false);
            if (placement.isCancelled() || !placement.canBuild()) {
                player.sendMessage(Component.text("You cannot place that here.", NamedTextColor.RED)); return false;
            }
        }
        if (id.equals("forge_doors")) {
            for (int x = -2; x <= 1; x++) for (int y = 0; y < 6; y++) base.clone().add(x, y, 0).getBlock().setType(Material.BARRIER);
        } else base.getBlock().setType(plugin.objects().blockMaterial(id));
        plugin.objects().put(base, id);
        plugin.placedVisuals().ensure(base, id);
        if (id.equals("forge_doors") && plugin.finale().victory()) plugin.finale().openForgeDoors();
        player.getWorld().playSound(base, Sound.BLOCK_COPPER_PLACE, 1, 0.8f);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (plugin.finale().isFilledBeacon(event.getBlock().getLocation())) { event.setCancelled(true); return; }
        Block broken = event.getBlock();
        if ((broken.getType() == Material.TORCH || broken.getType() == Material.WALL_TORCH) && plugin.evertorchTorches().take(broken)) { event.setDropItems(false); return; }
        Location objectBase=plugin.objects().anchor(event.getBlock().getLocation());
        String object = plugin.objects().remove(objectBase);
        if (object != null) {
            plugin.placedVisuals().remove(objectBase, object);
            event.setDropItems(false);
            if (object.equals("forge_doors")) {
                Location base = objectBase;
                for (int x = -2; x <= 1; x++) for (int y = 0; y < 6; y++) if (base.clone().add(x, y, 0).getBlock().getType() == Material.BARRIER) base.clone().add(x, y, 0).getBlock().setType(Material.AIR);
                for (ItemDisplay display : base.getWorld().getNearbyEntitiesByType(ItemDisplay.class, base, 8, entity -> "forge_doors".equals(entity.getPersistentDataContainer().get(plugin.keys().placedObject, PersistentDataType.STRING)))) display.remove();
            }
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), plugin.items().create(object)); return;
        }
        if (event.getBlock().getType() == Material.PEARLESCENT_FROGLIGHT && isAncientEvertorch(event.getBlock())) {
            event.setDropItems(false);
            boolean silk = event.getPlayer().getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH);
            if (silk) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), plugin.items().create("ancient_evertorch"));
            else if (ThreadLocalRandom.current().nextDouble() < 0.35) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), plugin.items().create("evertorch_ember"));
            return;
        }
        if(event.getBlock().getType().name().endsWith("_ORE") || event.getBlock().getType()==Material.ANCIENT_DEBRIS) {
            var b=event.getBlock();var key=new NamespacedKey(plugin,"placed_ore_"+(b.getX()&15)+"_"+b.getY()+"_"+(b.getZ()&15));
            if(!b.getChunk().getPersistentDataContainer().has(key))plugin.openProgression().ore(event.getPlayer());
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
        if (shard != null && plugin.oreTracker().take(event.getBlock())) {
            event.setDropItems(false); int fortune = event.getPlayer().getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.FORTUNE);
            int amount = 1 + (fortune > 0 ? ThreadLocalRandom.current().nextInt(fortune + 1) : 0);
            ItemStack mined=plugin.items().create(shard,amount);var metadata=mined.getItemMeta();metadata.getPersistentDataContainer().set(new NamespacedKey(plugin,"shard_miner"),PersistentDataType.STRING,event.getPlayer().getUniqueId().toString());mined.setItemMeta(metadata);
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(),mined);
            plugin.progression().discover(event.getPlayer(), "chapter1:shard_" + shard, "arcanum", 1, 2, 0);

        }
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pistonExtend(BlockPistonExtendEvent event){movedOres(event.getBlocks(),event.getDirection());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pistonRetract(BlockPistonRetractEvent event){movedOres(event.getBlocks(),event.getDirection().getOppositeFace());}
    private void movedOres(List<Block> blocks,BlockFace direction){for(var block:blocks)if(block.getType().name().endsWith("_ORE")||block.getType()==Material.ANCIENT_DEBRIS){var moved=block.getRelative(direction);var key=new NamespacedKey(plugin,"placed_ore_"+(moved.getX()&15)+"_"+moved.getY()+"_"+(moved.getZ()&15));moved.getChunk().getPersistentDataContainer().set(key,PersistentDataType.BYTE,(byte)1);}}

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVanillaPlace(BlockPlaceEvent event) {
        plugin.oreTracker().forget(event.getBlockPlaced());
        plugin.evertorchTorches().take(event.getBlockPlaced());
        var b=event.getBlockPlaced();if(b.getType().name().endsWith("_ORE")||b.getType()==Material.ANCIENT_DEBRIS){var key=new NamespacedKey(plugin,"placed_ore_"+(b.getX()&15)+"_"+b.getY()+"_"+(b.getZ()&15));b.getChunk().getPersistentDataContainer().set(key,PersistentDataType.BYTE,(byte)1);}
        forgetLight(event.getBlockPlaced());
    }

    private String lightPosition(Block block) { return (block.getX()&15)+","+block.getY()+","+(block.getZ()&15); }
    private Set<String> lightEntries(Block block) {
        String value=block.getChunk().getPersistentDataContainer().get(generatedLights,PersistentDataType.STRING);
        return value==null || value.isEmpty() ? new HashSet<>() : new HashSet<>(Arrays.asList(value.split(";")));
    }
    private void forgetLight(Block block) {
        var entries=lightEntries(block); if (!entries.remove(lightPosition(block))) return;
        block.getChunk().getPersistentDataContainer().set(generatedLights,PersistentDataType.STRING,String.join(";",entries));
    }
    private boolean isAncientEvertorch(Block block) {
        boolean generated=lightEntries(block).contains(lightPosition(block)); if (generated) forgetLight(block); return generated;
    }
    @EventHandler public void populateLights(ChunkPopulateEvent event) {
        var chunk=event.getChunk(); var entries=new HashSet<String>();
        for (var structure : chunk.getStructures()) {
            if (!"forager:grand_arcanum_deepvault".equals(Registry.STRUCTURE.getKey(structure.getStructure()).toString())) continue;
            var bounds=structure.getBoundingBox();
            int minY=Math.max(chunk.getWorld().getMinHeight(),(int)bounds.getMinY()),maxY=Math.min(chunk.getWorld().getMaxHeight()-1,(int)bounds.getMaxY());
            for (int x=0;x<16;x++) for (int z=0;z<16;z++) for (int y=minY;y<=maxY;y++) {
                Block block=chunk.getBlock(x,y,z);
                if (block.getType()==Material.PEARLESCENT_FROGLIGHT && bounds.contains(block.getLocation().toVector())) entries.add(lightPosition(block));
            }
        }
        if (!entries.isEmpty()) chunk.getPersistentDataContainer().set(generatedLights,PersistentDataType.STRING,String.join(";",entries));
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (plugin.magic().isSpellDamage()) return;
        if (event.getDamager() instanceof Player player && event.getEntity() instanceof LivingEntity target) {
            ItemStack weapon = player.getInventory().getItemInMainHand();
            plugin.equipment().modifyOutgoing(event, player, target, weapon);

        }
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void onSuccessfulHit(EntityDamageByEntityEvent event) {
        if (!plugin.magic().isSpellDamage() && event.getFinalDamage()>0 && event.getDamager() instanceof Player player && event.getEntity() instanceof LivingEntity target)
            plugin.equipment().onHit(player,target,player.getInventory().getItemInMainHand());
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        Player player = event.getPlayer(); int level = plugin.equipment().enchantment(player.getInventory().getBoots(), "charging_leap"); if (level <= 0) return;
        if (event.getInput().isSprint() && !event.getInput().isJump()) leapCharge.putIfAbsent(player.getUniqueId(), System.currentTimeMillis());
        if (event.getInput().isJump() && leapCharge.containsKey(player.getUniqueId())) {
            long chargeTime = Math.max(700, 1800 - (level - 1) * 350L);
            long elapsed = Math.min(chargeTime, System.currentTimeMillis() - leapCharge.remove(player.getUniqueId())); double charge = elapsed / (double) chargeTime;
            player.setVelocity(player.getLocation().getDirection().multiply(0.35 + charge * 0.3).setY(0.45 + charge * (0.35 + level * 0.12)));
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 30, 0.5, 0.1, 0.5, 0.03);
        }
        if (!event.getInput().isSprint() && !event.getInput().isJump()) leapCharge.remove(player.getUniqueId());
    }

    @EventHandler
    public void onLoot(LootGenerateEvent event) {
        String key = event.getLootTable().getKey().toString();
        for (int i = 0; i < event.getLoot().size(); i++) event.getLoot().set(i, normalizeLoot(event.getLoot().get(i)));
        if (!(key.contains("desert_pyramid") || key.contains("jungle_temple") || key.contains("ancient_city") || key.contains("stronghold") || key.contains("end_city") || key.contains("deepvault"))) return;
        if (ThreadLocalRandom.current().nextDouble() < (key.contains("deepvault") ? 0.75 : 0.18)) {
            List<String> spells = new ArrayList<>(SpellCatalog.all().keySet()); String spell = spells.get(ThreadLocalRandom.current().nextInt(spells.size())); event.getLoot().add(plugin.items().create("scroll_" + spell));
        }
        if (ThreadLocalRandom.current().nextDouble() < (key.contains("deepvault") ? 0.10 : 0.025)) {
            String[] enchantments = {"combo", "charging_leap", "soul_bound", "potency", "conservation", "quickcasting", "expansion", "reservoir", "channeling", "warding", "lingering"};
            String enchantment = enchantments[ThreadLocalRandom.current().nextInt(enchantments.length)];
            int level = enchantment.equals("soul_bound") ? 1 : ThreadLocalRandom.current().nextInt(1, 4);
            event.getLoot().add(plugin.equipment().enchantmentBook(enchantment, level));
        }
        for (int i = 0; i < event.getLoot().size(); i++) event.getLoot().set(i, normalizeLoot(event.getLoot().get(i)));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack picked = event.getItem().getItemStack();
        String id = plugin.items().id(picked).orElse("");
        ItemStack normalized = normalizeLoot(picked); if (normalized != picked) event.getItem().setItemStack(normalized);
        if (id.equals("relic_shard") || id.equals("aurelian_tablet") || id.equals("legion_insignia") || id.equals("cracked_solar_medallion") || id.equals("centurion_seal")) {
            int knowledge = id.equals("relic_shard") ? 2 : 3;
            plugin.progression().discover(player, "chapter1:found_" + id, "aurelian", knowledge, id.equals("relic_shard") ? 5 : 3, 0);
        }
        var profile=plugin.profiles().get(player.getUniqueId());
        if (List.of("aurelian_tablet","legion_insignia","cracked_solar_medallion","centurion_seal").stream().allMatch(relic -> profile.discoveries().contains("chapter1:found_"+relic))) {
            profile.discoveries().add("forager:collection/aurelian_antiquities"); plugin.profiles().save(profile);
        }
        plugin.openProgression().recovered(player, id);
        if(picked.hasItemMeta() && player.getUniqueId().toString().equals(picked.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(plugin,"shard_miner"),PersistentDataType.STRING))){
            plugin.getServer().getScheduler().runTask(plugin,()->{for(ItemStack stored:player.getInventory().getStorageContents())if(stored!=null&&plugin.items().is(stored,id)&&stored.hasItemMeta()){
                var meta=stored.getItemMeta();var key=new NamespacedKey(plugin,"shard_miner");if(player.getUniqueId().toString().equals(meta.getPersistentDataContainer().get(key,PersistentDataType.STRING))){plugin.openProgression().mined(player,id);meta.getPersistentDataContainer().remove(key);stored.setItemMeta(meta);}
            }});
        }
        if (id.equals("sentinel_shard")) for (String recipe : List.of("sentinel_blade", "aurelian_sunrise", "staff_of_the_pact_keeper", "obsidian_messenger")) player.discoverRecipe(new NamespacedKey(plugin, recipe));
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (!event.getItem().getType().isEdible()) return;
        Player player = event.getPlayer();
        plugin.progression().discover(player, "chapter1:frontier_provisions", "verdant", 2, 10, 0);
        if (plugin.profiles().get(player.getUniqueId()).skills().contains("verdant:field_medicine")) {
            plugin.getServer().getScheduler().runTask(plugin, () -> player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 2)));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getBlock().equals(event.getTo().getBlock())) return;
        Player player = event.getPlayer();
        if (player.isInWater()) {
            String biome=player.getLocation().getBlock().getBiome().getKey().getKey();
            if (biome.contains("ocean") || biome.contains("river") || biome.contains("beach")) plugin.progression().discover(player,"chapter1:tideborn_"+biome,"tideborn",1,5,0);
        }
        if (player.isInWater()) plugin.progression().discover(player, "chapter1:first_swim", "tideborn", 2, 10, 0);
        for (var generated : event.getTo().getChunk().getStructures()) {
            var structureKey = Registry.STRUCTURE.getKey(generated.getStructure());
            if (structureKey == null || !structureKey.getNamespace().equals("forager")) continue;
            if (!generated.getBoundingBox().contains(event.getTo().toVector())) continue;
            String id = structureKey.getKey();
            if (!id.startsWith("aurelian_") && !id.equals("grand_arcanum_deepvault")) continue;
            var bounds = generated.getBoundingBox();
            String discovery = "chapter1:structure_" + player.getWorld().getUID() + "_" + id + "_" + (int)bounds.getMinX() + "_" + (int)bounds.getMinZ();
            if (id.equals("grand_arcanum_deepvault")) {
                plugin.campaign().advance("observatory_discovered");
                plugin.progression().discover(player, discovery, "arcanum", 4, 8, 1);
                plugin.progression().discover(player, discovery + "_secrets", "veiled", 2, 10, 1);
            } else plugin.progression().discover(player, discovery, "aurelian", 3, 6, 1);
            var profile=plugin.profiles().get(player.getUniqueId());
            boolean changed = false;
            if (id.startsWith("aurelian_")) changed |= profile.discoveries().add("forager:milestone/first_aurelian_ruin");
            if (id.equals("aurelian_burial_vault")) changed |= profile.discoveries().add("forager:ruin/legion_burial_vault");
            if (changed) plugin.profiles().save(profile);
            plugin.campaign().record("ruin", player.getUniqueId());
            plugin.openProgression().structure(player, id, discovery);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHostileTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getEntity() instanceof Monster) || !(event.getTarget() instanceof Player player) || !player.isSneaking()) return;
        if (!plugin.profiles().get(player.getUniqueId()).skills().contains("veiled:quiet_step")) return;
        if (event.getEntity().getLocation().distanceSquared(player.getLocation()) > 36) event.setCancelled(true);
    }

    @EventHandler
    public void onMenu(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return; if (!(event.getView().getTopInventory().getHolder() instanceof ForagerMenu holder)) return;
        String title = holder.kind();
        event.setCancelled(true);
        if (event.getRawSlot() < 0 || event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;
        if (!(event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_LEFT)) return;
        final int slot = event.getRawSlot(); final String action = holder.action(slot);
        final boolean right = event.getClick().isRightClick(), shift = event.getClick().isShiftClick();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory() != holder.getInventory()) return;
            dispatchMenu(player, title, slot, action, right, shift);
        });
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ForagerMenu
                && event.getRawSlots().stream().anyMatch(slot -> slot < event.getView().getTopInventory().getSize())) event.setCancelled(true);
    }

    private void dispatchMenu(Player player, String title, int slot, String action, boolean right, boolean shift) {
        if (title.equals(MenuService.CHAPTER)) {
            switch (slot) {
                case 4, 10, 49 -> plugin.menus().openJournal(player,"Opening Path",0);
                case 16 -> plugin.menus().openJournal(player,"Discoveries",0);
                case 32 -> plugin.menus().openJournal(player,"Deepvault Expedition",0);
                case 34 -> plugin.menus().openJournal(player,"Finale Readiness",0);
                case 36 -> plugin.weeklyEvents().open(player);
                case 12 -> plugin.menus().openSkills(player);
                case 14 -> plugin.menus().openArcane(player);
                case 28 -> plugin.menus().openForge(player);
                case 30 -> openLedger(player);
                default -> { }
            }
        }
        else if (title.equals(MenuService.SKILLS)) {
            if ("back".equals(action)) plugin.menus().openChapter(player);
            else if ("previous".equals(action)) plugin.menus().changeSkillPage(player,-1);
            else if ("next".equals(action)) plugin.menus().changeSkillPage(player,1);
            else if (action != null) { plugin.progression().unlock(player, action); plugin.menus().openSkills(player); }
        }
        else if (title.equals(MenuService.ARCANE)) {
            if (slot == 49) plugin.menus().openChapter(player);
            else if (slot == 22) plugin.menus().openSkills(player);
            else if (slot == 45) plugin.menus().changeArcanePage(player, -1);
            else if (slot == 53) plugin.menus().changeArcanePage(player, 1);
            else clickArcane(player, slot, action, right);
        }
        else if (title.equals(MenuService.FORGE)) {
            if (slot == 18) { plugin.menus().openChapter(player); return; }
            String stat = switch (slot) { case 10 -> "damage"; case 11 -> "defense"; case 12 -> "spell_power"; case 13 -> "mana_efficiency"; case 14 -> "radius"; case 15 -> "duration"; case 16 -> "capacity"; default -> null; };
            if (stat != null && plugin.equipment().upgradeHeld(player, stat)) {
                plugin.campaign().record("upgrade", player.getUniqueId());
                plugin.openProgression().earn(player,"craft/first_upgrade");
                player.sendMessage(Component.text("Forge upgrade applied: " + stat.replace('_', ' ') + ".", NamedTextColor.GREEN));
                plugin.menus().openForge(player);
            }
        }
        else if (title.equals("Orin the Antiquarian")) {
            if ("back".equals(action)) plugin.menus().openChapter(player);
            else plugin.npcs().trade(player, slot);
        }
        else if (title.equals(WeeklyEventService.MENU)) {
            if ("back".equals(action)) plugin.menus().openChapter(player);
            else if ("contribute".equals(action)) { plugin.weeklyEvents().contribute(player,shift ? Integer.MAX_VALUE : 64); plugin.weeklyEvents().open(player); }
        }
        else if (title.equals("Opening Path") || title.equals("Discoveries") || title.equals("Deepvault Expedition") || title.equals("Finale Readiness")) {
            if ("back".equals(action)) plugin.menus().openChapter(player);
            else if (action!=null && action.startsWith("page:")) plugin.menus().openJournal(player,title,Integer.parseInt(action.substring(5)));
        }
        else if (title.equals("Excavation Ledger")) {
            if ("back".equals(action)) { plugin.menus().openChapter(player); return; }
            String material = action;
            if (material != null && plugin.community().contribute(player, material, shift ? Integer.MAX_VALUE : 64)) openLedger(player);
        }
    }

    private void clickArcane(Player player, int slot, String spellId, boolean remove) {
        if(spellId!=null && spellId.startsWith("study:")) {
            String id=spellId.substring(6);var profile=plugin.profiles().get(player.getUniqueId());
            if(!plugin.campaign().has("magic_awakened")||SpellCatalog.get(id)==null)return;
            if(profile.spells().contains(id)){player.sendMessage("You already know this spell. Scroll retained.");return;}
            if(plugin.items().consume(player.getInventory(),"scroll_"+id,1)) {
                profile.spells().add(id);plugin.progression().discover(player,"chapter1:learned_"+id,"arcanum",1,3,0);plugin.profiles().save(profile);
                player.sendMessage("Learned "+SpellCatalog.get(id).name()+". Hold your focus and reopen the Workbench to equip it.");plugin.menus().openArcane(player);
            } return;
        }
        ItemStack stack = player.getInventory().getItemInMainHand(); if (!plugin.magic().isFocus(stack)) { player.closeInventory(); return; }
        if (!plugin.magic().canUse(player,stack)) {
            String skill = plugin.items().id(stack).orElse("").contains("staff") ? "Staff Initiate" : "Wand Initiate";
            player.sendMessage(Component.text("Unlock " + skill + " in Civilization Skills first.", NamedTextColor.RED)); return;
        }
        var focus = plugin.magic().focus(stack);
        int affinityIndex = -1; for (int i = 0; i < AFFINITY_SLOTS.length; i++) if (AFFINITY_SLOTS[i] == slot) affinityIndex = i;
        if (affinityIndex >= 0) {
            MagicAffinity affinity = MagicAffinity.values()[affinityIndex];
            if (focus.level(affinity) >= 8) { player.sendMessage(Component.text(affinity.name() + " is already at its maximum rank.", NamedTextColor.GRAY)); return; }
            int cost = focus.nextShardCost(affinity); String shard = affinity.id() + "_shard";
            if (plugin.items().count(player.getInventory(), shard) < cost) { player.sendMessage(Component.text("Requires " + cost + " " + shard + ".", NamedTextColor.RED)); return; }
            plugin.items().consume(player.getInventory(), shard, cost); focus.improve(affinity); plugin.magic().save(stack, focus); plugin.menus().openArcane(player); return;
        }
        if (!plugin.campaign().has("magic_awakened")) return;
        if(spellId==null)return;
        var spell=SpellCatalog.get(spellId);if(spell==null)return;
        if(!plugin.profiles().get(player.getUniqueId()).spells().contains(spellId)){player.sendMessage("Study a "+spell.name()+" scroll first. Hold the scroll and open the Workbench.");return;}
        if(!remove && !focus.qualifies(spell)){player.sendMessage("Missing focus affinity ranks: "+SpellPresentation.missing(focus,spell));return;}
        boolean staff = plugin.items().id(stack).orElse("").contains("staff"); if ((spell.focusType().name().equals("STAFF")) != staff) { player.sendMessage(Component.text("That spell belongs to the other focus tree.", NamedTextColor.RED)); return; }
        if (remove && focus.loadedSpells().remove(spellId)) {
            if (focus.selectedSpell().equals(spellId)) focus.selectedSpell("");
            plugin.magic().save(stack, focus); player.sendMessage(Component.text("Unloaded " + spell.name() + ".", NamedTextColor.GRAY)); plugin.menus().openArcane(player); return;
        }
        int capacity = plugin.magic().capacity(player, stack); if (!focus.loadedSpells().contains(spellId) && focus.loadedSpells().size() >= capacity) { player.sendMessage(Component.text("This focus has no open spell slot.", NamedTextColor.RED)); return; }
        focus.loadedSpells().add(spellId); focus.selectedSpell(spellId); plugin.magic().save(stack, focus); player.sendMessage(Component.text("Selected " + spell.name() + ".", NamedTextColor.LIGHT_PURPLE)); plugin.menus().openArcane(player);
    }

    private void openLedger(Player player) {
        if (!plugin.campaign().has("mine_opened")) { player.sendMessage("Discover the marked mine to open contributions."); return; }
        var inventory = ForagerMenu.create("Excavation Ledger",54); var stage = plugin.community().current();
        if (stage == null) inventory.setItem(13, plugin.menus().icon(Material.LIME_DYE, "Sealed Depths Open", List.of("All four community stages are complete.")));
        else {
            inventory.setItem(4, plugin.menus().icon(Material.WRITABLE_BOOK, stage.title(), List.of("Distinct contributors: " + plugin.community().contributors() + "/3", "Click: up to 64. Shift-click: up to the remaining goal.")));
            int slot = 10;
            for (var entry : stage.requirements().entrySet()) {
                ForagerMenu.bind(inventory, slot, entry.getKey());
                inventory.setItem(slot++, plugin.menus().icon(Material.CHEST, entry.getKey().substring(entry.getKey().indexOf(':') + 1).replace('_', ' '),
                        List.of(plugin.community().totals().getOrDefault(entry.getKey(), 0) + "/" + entry.getValue(), "Material: " + entry.getKey())));
            }
        }
        inventory.setItem(49, plugin.menus().icon(Material.ARROW, "Back to Chapter", List.of()));
        ForagerMenu.bind(inventory, 49, "back");
        player.openInventory(inventory);
    }

    @SuppressWarnings("deprecation")
    private void locateDeepvault(Player player) {
        if (player.getWorld().getEnvironment() != World.Environment.NORMAL) { player.sendMessage(Component.text("The survey only resonates in the Overworld.", NamedTextColor.GRAY)); return; }
        long now = System.currentTimeMillis();
        if (now < globalSurveyReady) { player.sendActionBar(Component.text("Another survey is resolving. Try again in a few seconds.")); return; }
        if (surveyCooldown.getOrDefault(player.getUniqueId(), 0L) > now) { player.sendActionBar(Component.text("The survey is still recalibrating.")); return; }
        surveyCooldown.put(player.getUniqueId(), now + 60_000L);
        globalSurveyReady = now + Math.max(0, plugin.getConfig().getInt("deepvault.survey-global-cooldown-seconds", 10)) * 1000L;
        var structure = Registry.STRUCTURE.get(new NamespacedKey("forager", "grand_arcanum_deepvault"));
        if (structure == null) { player.sendMessage(Component.text("The Deepvault registry is unavailable. Confirm that the FORAGER datapack is enabled.", NamedTextColor.RED)); return; }
        player.sendMessage(Component.text("The survey traces the nearest generated Deepvault...", NamedTextColor.LIGHT_PURPLE));
        int radius = Math.max(1, Math.min(100, plugin.getConfig().getInt("deepvault.survey-radius-chunks", 100)));
        boolean unexplored = plugin.getConfig().getBoolean("deepvault.survey-find-unexplored", false);
        StructureSearchResult result = player.getWorld().locateNearestStructure(player.getLocation(), structure, radius, unexplored);
        if (result == null) { player.sendMessage(Component.text("No Deepvault answered within the survey range. Travel farther and try again.", NamedTextColor.GRAY)); return; }
        Location found = result.getLocation();
        player.sendMessage(Component.text("Deepvault resonance detected near X " + found.getBlockX() + ", Z " + found.getBlockZ() + ".", NamedTextColor.GOLD));
        player.setCompassTarget(found);
        plugin.progression().discover(player, "chapter1:deepvault_survey", "veiled", 1, 3, 0);
    }

    private ItemStack normalizeLoot(ItemStack stack) { return plugin.items().normalizeLoot(stack); }
    private void discoverCoreRecipes(Player player) {
        for (String recipe : List.of("cowboy_hat", "arcane_hood", "arcane_robe", "arcane_leggings", "arcane_fabric", "excavation_ledger", "sigil_beacon", "breach_plinth", "freight_wagon", "horse_harness", "arcane_workbench", "equipment_forge", "evertorch", "solar_fragment", "antiquarians_bell", "runebound_trim", "stargazer_trim")) player.discoverRecipe(new NamespacedKey(plugin, recipe));
        for (String affinity : List.of("flame", "frost", "wind", "light", "defense", "blast", "strike", "darkness")) for (String focus : List.of("_orb", "_wand", "_staff")) player.discoverRecipe(new NamespacedKey(plugin, affinity + focus));
    }
    private boolean nearObject(Location location, String type, int radius) { for (var entry : plugin.objects().all().entrySet()) if (entry.getValue().equals(type)) { String[] p = entry.getKey().split(":"); if (p.length == 4 && p[0].equals(location.getWorld().getName())) { double dx = Double.parseDouble(p[1]) - location.getX(), dy = Double.parseDouble(p[2]) - location.getY(), dz = Double.parseDouble(p[3]) - location.getZ(); if (dx * dx + dy * dy + dz * dz <= radius * radius) return true; } } return false; }
    private void consume(Player player, ItemStack stack) { if (player.getGameMode() != GameMode.CREATIVE) stack.setAmount(stack.getAmount() - 1); }
    private void damageEvertorch(ItemStack stack, Player player) { var meta = stack.getItemMeta(); int charges = Math.min(StoredStats.MAX_EVERTORCH_CHARGES, meta.getPersistentDataContainer().getOrDefault(plugin.keys().itemRevision, PersistentDataType.INTEGER, 64)) - 1; if (charges <= 0) stack.setAmount(0); else { meta.getPersistentDataContainer().set(plugin.keys().itemRevision, PersistentDataType.INTEGER, charges); meta.lore(List.of(Component.text("Charges: " + charges + "/64", NamedTextColor.LIGHT_PURPLE))); stack.setItemMeta(meta); } player.sendActionBar(Component.text("Evertorch charges: " + Math.max(0, charges) + "/64")); }
}
