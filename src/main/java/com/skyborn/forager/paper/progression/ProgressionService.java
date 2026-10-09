package com.skyborn.forager.paper.progression;

import com.skyborn.forager.paper.data.PlayerProfile;
import com.skyborn.forager.paper.data.ProfileRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ProgressionService {
    public record Skill(String id, String name, String culture, int knowledge, int mastery, String description) { }
    private final ProfileRepository profiles;
    private final Map<String, Skill> skills = new LinkedHashMap<>();

    public ProgressionService(ProfileRepository profiles) {
        this.profiles = profiles;
        add(new Skill("aurelian:legion_training", "Legion Training", "aurelian", 2, 10, "+5% melee damage in heavy armor."));
        add(new Skill("forge:careful_hands", "Careful Hands", "forge", 2, 10, "Equipment Forge upgrades cost 1 fewer Artisan Point."));
        add(new Skill("arcanum:resonant_mind", "Resonant Mind", "arcanum", 2, 10, "+10 maximum mana."));
        add(new Skill("verdant:field_medicine", "Field Medicine", "verdant", 2, 10, "Food restores a small amount of health."));
        add(new Skill("tideborn:sure_footing", "Sure Footing", "tideborn", 2, 10, "Move more quickly and breathe longer in water."));
        add(new Skill("veiled:quiet_step", "Quiet Step", "veiled", 2, 10, "Distant hostiles lose track of you while sneaking."));
    }

    private void add(Skill skill) { skills.put(skill.id(), skill); }
    public Map<String, Skill> skills() { return Map.copyOf(skills); }

    public boolean unlock(Player player, String id) {
        var skill = skills.get(id);
        if (skill == null) { player.sendMessage(Component.text("Unknown skill: " + id, NamedTextColor.RED)); return false; }
        var profile = profiles.get(player.getUniqueId());
        if (profile.skills().contains(id)) { player.sendMessage(Component.text("Already unlocked.", NamedTextColor.GRAY)); return false; }
        if (profile.mastery().getOrDefault(skill.culture(), 0) < skill.mastery()) { player.sendMessage(Component.text("Requires " + skill.mastery() + " " + skill.culture() + " mastery.", NamedTextColor.RED)); return false; }
        if (!profile.spendKnowledge(skill.knowledge())) { player.sendMessage(Component.text("Requires " + skill.knowledge() + " Ancient Knowledge.", NamedTextColor.RED)); return false; }
        profile.skills().add(id);
        if (id.equals("arcanum:resonant_mind")) profile.maximumMana(profile.maximumMana() + 10);
        profiles.save(profile);
        player.sendMessage(Component.text("Unlocked " + skill.name() + ".", NamedTextColor.GOLD));
        return true;
    }

    public boolean discover(Player player, String discovery, String culture, int knowledge, int mastery, int artisan) {
        PlayerProfile profile = profiles.get(player.getUniqueId());
        if (!profile.discoveries().add(discovery)) return false;
        profile.grantKnowledge(knowledge);
        profile.grantMastery(culture, mastery);
        profile.grantArtisanPoints(artisan);
        profiles.save(profile);
        player.sendMessage(Component.text("Discovery: +" + knowledge + " Knowledge, +" + mastery + " " + culture + " Mastery" + (artisan > 0 ? ", +" + artisan + " Artisan Points" : "") + ".", NamedTextColor.GOLD));
        return true;
    }
}
