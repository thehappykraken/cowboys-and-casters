package com.skyborn.forager.paper.progression;

import com.google.gson.JsonParser;
import com.skyborn.forager.paper.data.PlayerProfile;
import com.skyborn.forager.paper.data.ProfileRepository;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ProgressionService {
    public record Skill(String id, String name, String culture, int knowledge, int mastery, String description, List<String> prerequisites) { }
    private final ProfileRepository profiles;
    private final Map<String, Skill> skills = new LinkedHashMap<>();
    public ProgressionService(ProfileRepository profiles) {
        this.profiles = profiles;
        try (var stream = getClass().getResourceAsStream("/skill-tree.json")) {
            if (stream == null) throw new IllegalStateException("Missing skill-tree.json");
            for (var element : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray()) {
                var json = element.getAsJsonObject();
                var requirement = json.getAsJsonObject("mastery_requirements").entrySet().iterator().next();
                String culture = requirement.getKey().replace("forager:","").replace("forge_lords","forge");
                var prerequisites = new ArrayList<String>();
                json.getAsJsonArray("prerequisites").forEach(value -> prerequisites.add(value.getAsString()));
                var skill = new Skill(json.get("id").getAsString(), json.get("name").getAsString(), culture,
                        json.get("knowledge_cost").getAsInt(), requirement.getValue().getAsInt(), json.get("description").getAsString(), List.copyOf(prerequisites));
                if (skill.knowledge() < 0 || skill.mastery() < 0 || skills.putIfAbsent(skill.id(),skill) != null) throw new IllegalStateException("Invalid skill " + skill.id());
            }
            for (var skill : skills.values()) for (String prerequisite : skill.prerequisites())
                if (!skills.containsKey(prerequisite)) throw new IllegalStateException("Missing prerequisite " + prerequisite);
        } catch (IOException exception) { throw new IllegalStateException(exception); }
    }
    public Map<String, Skill> skills() { return Collections.unmodifiableMap(skills); }
    public static boolean has(PlayerProfile profile, String culture, String node) {
        return has(profile, "forager:" + (culture.equals("forge") ? "forge_lords" : culture) + "/" + node);
    }
    public static boolean has(PlayerProfile profile, String id) {
        return profile.skills().contains(id) || id.equals("forager:aurelian/legion_training") && profile.skills().contains("aurelian:legion_training");
    }
    public boolean unlock(Player player, String id) {
        var skill = skills.get(id);
        if (skill == null) return false;
        var profile = profiles.get(player.getUniqueId());
        if (has(profile,id)) { player.sendMessage(Component.text("Already unlocked.", NamedTextColor.GRAY)); return false; }
        if (skill.prerequisites().stream().anyMatch(required -> !has(profile,required))) {
            player.sendMessage(Component.text("Unlock the prerequisite skills first.",NamedTextColor.RED)); return false;
        }
        if (profile.mastery().getOrDefault(skill.culture(),0) < skill.mastery()) {
            player.sendMessage(Component.text("Requires " + skill.mastery() + " " + skill.culture() + " mastery.",NamedTextColor.RED)); return false;
        }
        if (!profile.spendKnowledge(skill.knowledge())) {
            player.sendMessage(Component.text("Requires " + skill.knowledge() + " Ancient Knowledge.",NamedTextColor.RED)); return false;
        }
        profile.skills().add(id); profiles.save(profile);
        player.sendMessage(Component.text("Unlocked " + skill.name() + ".",NamedTextColor.GOLD)); return true;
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
