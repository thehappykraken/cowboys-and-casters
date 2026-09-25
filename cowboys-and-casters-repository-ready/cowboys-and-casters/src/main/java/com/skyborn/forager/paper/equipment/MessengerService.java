package com.skyborn.forager.paper.equipment;

import com.skyborn.forager.paper.Keys;
import com.skyborn.forager.paper.item.ForagerItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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
    private final Map<UUID, ItemStack> escrow = new HashMap<>();

    public MessengerService(Plugin plugin, Keys keys, ForagerItems items) { this.plugin = plugin; this.keys = keys; this.items = items; }

    @EventHandler
    public void onThrow(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().name().startsWith("RIGHT") || !items.is(event.getItem(), "obsidian_messenger")) return;
        event.setCancelled(true); Player player = event.getPlayer(); ItemStack hammer = event.getItem().clone(); hammer.setAmount(1);
        event.getItem().setAmount(event.getItem().getAmount() - 1);
        Snowball projectile = player.launchProjectile(Snowball.class); projectile.setItem(items.create("obsidian_messenger")); projectile.setVelocity(player.getEyeLocation().getDirection().multiply(1.8));
        projectile.getPersistentDataContainer().set(keys.itemId, PersistentDataType.STRING, "obsidian_messenger_projectile");
        projectile.getPersistentDataContainer().set(keys.wagonOwner, PersistentDataType.STRING, player.getUniqueId().toString());
        escrow.put(projectile.getUniqueId(), hammer);
    }

    @EventHandler
    public void onImpact(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball projectile)) return;
        String marker = projectile.getPersistentDataContainer().get(keys.itemId, PersistentDataType.STRING); if (!"obsidian_messenger_projectile".equals(marker)) return;
        event.setCancelled(true);
        String ownerId = projectile.getPersistentDataContainer().get(keys.wagonOwner, PersistentDataType.STRING); if (ownerId == null) return;
        Player owner = Bukkit.getPlayer(UUID.fromString(ownerId)); ItemStack hammer = escrow.remove(projectile.getUniqueId());
        if (event.getHitEntity() instanceof LivingEntity target && owner != null) {
            target.damage(11, owner); if (ThreadLocalRandom.current().nextDouble() < 0.30) target.getWorld().strikeLightning(target.getLocation());
        }
        if (owner == null || hammer == null) { projectile.remove(); return; }
        returnTo(projectile, owner, hammer);
    }

    private void returnTo(Snowball projectile, Player owner, ItemStack hammer) {
        projectile.setGravity(false); Set<UUID> hit = new HashSet<>();
        new BukkitRunnable() {
            int life;
            @Override public void run() {
                if (!projectile.isValid() || !owner.isOnline() || life++ > 100) { deliver(owner, hammer); projectile.remove(); cancel(); return; }
                var direction = owner.getEyeLocation().toVector().subtract(projectile.getLocation().toVector());
                if (direction.lengthSquared() < 2.2) { deliver(owner, hammer); projectile.remove(); cancel(); return; }
                projectile.teleport(projectile.getLocation().add(direction.normalize().multiply(0.9)));
                projectile.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, projectile.getLocation(), 4, 0.1, 0.1, 0.1, 0.01);
                for (LivingEntity entity : projectile.getWorld().getNearbyEntitiesByType(LivingEntity.class, projectile.getLocation(), 1.1, entity -> entity != owner && hit.add(entity.getUniqueId()))) entity.damage(8, owner);
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void deliver(Player owner, ItemStack hammer) {
        if (owner == null || !owner.isOnline()) return;
        owner.getInventory().addItem(hammer).values().forEach(left -> owner.getWorld().dropItemNaturally(owner.getLocation(), left));
        owner.sendActionBar(Component.text("Obsidian Messenger returned.", NamedTextColor.GOLD));
    }

    public void recoverAll() {
        for (var entry : escrow.entrySet()) {
            var entity = Bukkit.getEntity(entry.getKey());
            if (entity == null) continue;
            String ownerId = entity.getPersistentDataContainer().get(keys.wagonOwner, PersistentDataType.STRING);
            if (ownerId != null) deliver(Bukkit.getPlayer(UUID.fromString(ownerId)), entry.getValue());
            entity.remove();
        }
        escrow.clear();
    }
}

