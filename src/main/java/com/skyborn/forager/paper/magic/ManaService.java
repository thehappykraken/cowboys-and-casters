package com.skyborn.forager.paper.magic;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.data.ProfileRepository;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ManaService {
    private final Plugin plugin;
    private final ProfileRepository profiles;
    private final Map<UUID, BossBar> bars = new HashMap<>();

    public ManaService(Plugin plugin, ProfileRepository profiles) { this.plugin = plugin; this.profiles = profiles; }

    public void tick() {
        double regeneration = plugin.getConfig().getDouble("magic.regeneration-per-second", 2) / 20.0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            var profile = profiles.get(player.getUniqueId());
            if (!((ForagerPaperPlugin)plugin).campaign().has("magic_awakened")) continue;
            profile.mana(profile.mana() + regeneration);
            var bar = bars.computeIfAbsent(player.getUniqueId(), ignored -> {
                BossBar created = Bukkit.createBossBar("Mana", BarColor.PURPLE, BarStyle.SOLID);
                created.addPlayer(player);
                return created;
            });
            bar.setTitle("Mana " + (int) profile.mana() + "/" + (int) profile.maximumMana());
            bar.setProgress(Math.max(0, Math.min(1, profile.mana() / profile.maximumMana())));
        }
    }

    public boolean spend(Player player, double amount) {
        var profile = profiles.get(player.getUniqueId());
        if (profile.mana() + 0.001 < amount) {
            player.sendActionBar(Component.text("Not enough mana."));
            return false;
        }
        profile.mana(profile.mana() - amount);
        return true;
    }

    public void hide(Player player) { var bar = bars.remove(player.getUniqueId()); if (bar != null) bar.removeAll(); }
    public void close() { bars.values().forEach(BossBar::removeAll); bars.clear(); }
}

