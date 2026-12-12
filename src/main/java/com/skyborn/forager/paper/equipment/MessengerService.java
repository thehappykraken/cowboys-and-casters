package com.skyborn.forager.paper.equipment;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.data.DeliveryService;
import com.skyborn.forager.paper.item.ForagerItems;
import java.util.ArrayList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class MessengerService implements Listener {
    private final Plugin plugin;
    private final Keys keys;
    private final ForagerItems items;
    private final DeliveryService deliveries;
    private record Escrow(UUID ownerId, ItemStack hammer) { }
    private final Map<UUID, Escrow> escrow = new HashMap<>();

    public MessengerService(Plugin plugin, Keys keys, ForagerItems items,DeliveryService deliveries) { this.plugin = plugin; this.keys = keys; this.items = items; this.deliveries=deliveries; }

    @EventHandler
    public void onThrow(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().name().startsWith("RIGHT") || !items.is(event.getItem(), "obsidian_messenger")) return;
        if (event.useItemInHand() == Event.Result.DENY) return;
        event.setCancelled(true); Player player = event.getPlayer(); ItemStack hammer = event.getItem().clone(); hammer.setAmount(1);

        Snowball projectile = player.launchProjectile(Snowball.class); projectile.setItem(items.create("obsidian_messenger")); projectile.setVelocity(player.getEyeLocation().getDirection().multiply(1.8));
        projectile.getPersistentDataContainer().set(keys.itemId, PersistentDataType.STRING, "obsidian_messenger_projectile");
        projectile.getPersistentDataContainer().set(keys.wagonOwner, PersistentDataType.STRING, player.getUniqueId().toString());
        String deliveryId=projectile.getUniqueId().toString();
        deliveries.enqueue(deliveryId,player.getUniqueId(),hammer); deliveries.hold(deliveryId);
        event.getItem().setAmount(event.getItem().getAmount()-1); player.saveData();
        escrow.put(projectile.getUniqueId(), new Escrow(player.getUniqueId(), hammer));
        plugin.getServer().getScheduler().runTaskLater(plugin,() -> {
            if (escrow.containsKey(projectile.getUniqueId())) { deliver(projectile.getUniqueId(),null); projectile.remove(); }
        },120L);
    }

    @EventHandler
    public void onImpact(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball projectile)) return;
        String marker = projectile.getPersistentDataContainer().get(keys.itemId, PersistentDataType.STRING); if (!"obsidian_messenger_projectile".equals(marker)) return;
        event.setCancelled(true);
        String ownerId = projectile.getPersistentDataContainer().get(keys.wagonOwner, PersistentDataType.STRING); if (ownerId == null) return;
        Player owner = Bukkit.getPlayer(UUID.fromString(ownerId)); Escrow held = escrow.get(projectile.getUniqueId());
        if (event.getHitEntity() instanceof LivingEntity target && target instanceof Monster && !target.getPersistentDataContainer().has(keys.summonOwner,PersistentDataType.STRING) && owner != null) {
            target.damage(11, owner); if (ThreadLocalRandom.current().nextDouble() < 0.30) { target.getWorld().strikeLightningEffect(target.getLocation()); target.damage(5, owner); }
        }
        if (held == null) { projectile.remove(); return; }
        if (owner == null) { deliver(projectile.getUniqueId(), projectile.getLocation()); projectile.remove(); return; }
        returnTo(projectile, owner);
    }

    private void returnTo(Snowball projectile, Player owner) {
        projectile.setGravity(false); Set<UUID> hit = new HashSet<>();
        new BukkitRunnable() {
            int life;
            @Override public void run() {
                if (!projectile.isValid() || !owner.isOnline() || life++ > 100) { deliver(projectile.getUniqueId(), projectile.getLocation()); projectile.remove(); cancel(); return; }
                var direction = owner.getEyeLocation().toVector().subtract(projectile.getLocation().toVector());
                if (direction.lengthSquared() < 2.2) { deliver(projectile.getUniqueId(), owner.getLocation()); projectile.remove(); cancel(); return; }
                projectile.teleport(projectile.getLocation().add(direction.normalize().multiply(0.9)));
                projectile.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, projectile.getLocation(), 4, 0.1, 0.1, 0.1, 0.01);
                for (LivingEntity entity : projectile.getWorld().getNearbyEntitiesByType(LivingEntity.class, projectile.getLocation(), 1.1, entity -> entity instanceof Monster && !entity.getPersistentDataContainer().has(keys.summonOwner,PersistentDataType.STRING) && hit.add(entity.getUniqueId()))) entity.damage(8, owner);
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void deliver(UUID projectileId, Location fallback) {
        Escrow held = escrow.remove(projectileId); if (held == null) return;
        deliveries.release(projectileId.toString());
        Player owner = Bukkit.getPlayer(held.ownerId());
        if (owner != null && owner.isOnline()) { deliveries.claim(owner); owner.sendActionBar(Component.text("Obsidian Messenger returned.",NamedTextColor.GOLD)); }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID ownerId = event.getPlayer().getUniqueId();
        for (UUID projectileId : escrow.entrySet().stream().filter(entry -> entry.getValue().ownerId().equals(ownerId)).map(Map.Entry::getKey).toList()) {
            deliver(projectileId, event.getPlayer().getLocation());
            var projectile = Bukkit.getEntity(projectileId); if (projectile != null) projectile.remove();
        }
    }

    public void recoverAll() {
        for (UUID projectileId : new ArrayList<>(escrow.keySet())) {
            var entity = Bukkit.getEntity(projectileId);
            Location fallback = entity == null ? null : entity.getLocation();
            deliver(projectileId, fallback);
            if (entity != null) entity.remove();
        }
    }
}
