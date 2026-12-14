package com.skyborn.forager.paper.magic;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SpellCatalog {
    private static final Map<String, SpellDefinition> SPELLS = new LinkedHashMap<>();

    static {
        // Wand tree
        wand("ember_spark", "Ember Spark", 1, 8, req(MagicAffinity.FLAME, 1));
        wand("frostbite", "Frostbite", 1, 8, req(MagicAffinity.FROST, 1));
        wand("gust", "Gust", 1, 7, req(MagicAffinity.WIND, 1));
        wand("gleam", "Gleam", 1, 6, req(MagicAffinity.LIGHT, 1));
        wand("lesser_ward", "Lesser Ward", 1, 9, req(MagicAffinity.DEFENSE, 1));
        wand("force_tap", "Force Tap", 1, 8, req(MagicAffinity.BLAST, 1));
        wand("arcane_jab", "Arcane Jab", 1, 8, req(MagicAffinity.STRIKE, 1));
        wand("shadow_veil", "Shadow Veil", 1, 9, req(MagicAffinity.DARKNESS, 1));
        wand("fire_bolt", "Fire Bolt", 2, 12, req(MagicAffinity.FLAME, 2, MagicAffinity.STRIKE, 2));
        wand("ice_shard", "Ice Shard", 2, 12, req(MagicAffinity.FROST, 2, MagicAffinity.STRIKE, 2));
        wand("gale_step", "Gale Step", 2, 11, req(MagicAffinity.WIND, 2, MagicAffinity.DEFENSE, 1));
        wand("radiant_mend", "Radiant Mend", 2, 14, req(MagicAffinity.LIGHT, 2, MagicAffinity.DEFENSE, 2));
        wand("fire_strike", "Fire Strike", 3, 17, req(MagicAffinity.FLAME, 2, MagicAffinity.STRIKE, 3));
        wand("frostbind", "Frostbind", 3, 17, req(MagicAffinity.FROST, 3, MagicAffinity.DEFENSE, 2));
        wand("repulse", "Repulse", 3, 16, req(MagicAffinity.BLAST, 3, MagicAffinity.DEFENSE, 2));
        wand("umbral_drain", "Umbral Drain", 3, 18, req(MagicAffinity.DARKNESS, 3, MagicAffinity.STRIKE, 3));

        // Staff tree
        staff("ember_field", "Ember Field", 1, 18, req(MagicAffinity.FLAME, 1));
        staff("rime_field", "Rime Field", 1, 18, req(MagicAffinity.FROST, 1));
        staff("updraft", "Updraft", 1, 17, req(MagicAffinity.WIND, 1));
        staff("lightwell", "Lightwell", 1, 18, req(MagicAffinity.LIGHT, 1));
        staff("bulwark", "Bulwark", 1, 18, req(MagicAffinity.DEFENSE, 1));
        staff("shockwave", "Shockwave", 1, 18, req(MagicAffinity.BLAST, 1));
        staff("force_spear", "Force Spear", 1, 18, req(MagicAffinity.STRIKE, 1));
        staff("gloom", "Gloom", 1, 18, req(MagicAffinity.DARKNESS, 1));
        staff("flame_wave", "Flame Wave", 2, 24, req(MagicAffinity.FLAME, 2, MagicAffinity.BLAST, 2));
        staff("ice_wall", "Ice Wall", 2, 23, req(MagicAffinity.FROST, 2, MagicAffinity.DEFENSE, 2));
        staff("wind_wall", "Wind Wall", 2, 22, req(MagicAffinity.WIND, 2, MagicAffinity.DEFENSE, 2));
        staff("force_lance", "Force Lance", 2, 24, req(MagicAffinity.STRIKE, 2, MagicAffinity.BLAST, 1));
        staff("umbral_snare", "Umbral Snare", 2, 24, req(MagicAffinity.DARKNESS, 2, MagicAffinity.DEFENSE, 1));
        staff("healing_circle", "Healing Circle", 2, 26, req(MagicAffinity.LIGHT, 2, MagicAffinity.DEFENSE, 2));
        staff("detonation", "Detonation", 3, 31, req(MagicAffinity.FLAME, 2, MagicAffinity.BLAST, 3));
        staff("frost_nova", "Frost Nova", 3, 30, req(MagicAffinity.FROST, 3, MagicAffinity.BLAST, 3));
        staff("call_lightning", "Call Lightning", 3, 32, req(MagicAffinity.WIND, 3, MagicAffinity.STRIKE, 3));
        staff("nightfall", "Nightfall", 3, 31, req(MagicAffinity.DARKNESS, 3, MagicAffinity.BLAST, 3));
        staff("summon_undead", "Summon Undead", 3, 35, req(MagicAffinity.DARKNESS, 3, MagicAffinity.DEFENSE, 2));

        capstone("meteor", "Meteor", 48, req(MagicAffinity.FLAME, 5, MagicAffinity.BLAST, 4));
        capstone("blizzard", "Blizzard", 48, req(MagicAffinity.FROST, 5, MagicAffinity.BLAST, 4));
        capstone("tempest", "Tempest", 50, req(MagicAffinity.WIND, 5, MagicAffinity.BLAST, 4, MagicAffinity.STRIKE, 3));
        capstone("sanctuary", "Sanctuary", 48, req(MagicAffinity.LIGHT, 5, MagicAffinity.DEFENSE, 4));
        capstone("citadel", "Citadel", 48, req(MagicAffinity.DEFENSE, 5, MagicAffinity.BLAST, 3));
        capstone("cataclysm", "Cataclysm", 50, req(MagicAffinity.BLAST, 5, MagicAffinity.FLAME, 4));
        capstone("judgment", "Judgment", 48, req(MagicAffinity.STRIKE, 5, MagicAffinity.LIGHT, 4));
        capstone("eclipse", "Eclipse", 50, req(MagicAffinity.DARKNESS, 5, MagicAffinity.BLAST, 4));
        add(new SpellDefinition("resurrection", "Resurrection", FocusType.STAFF, 4, 100,
                req(MagicAffinity.LIGHT, 5, MagicAffinity.DEFENSE, 4, MagicAffinity.DARKNESS, 3), true));
    }

    private SpellCatalog() {
    }

    public static SpellDefinition get(String id) {
        String normalized = id.startsWith("forager:") ? id.substring("forager:".length()) : id;
        return SPELLS.get(normalized);
    }

    public static Map<String, SpellDefinition> all() {
        return Map.copyOf(SPELLS);
    }

    public static String summary(String id) {
        String normalized = id.startsWith("forager:") ? id.substring("forager:".length()) : id;
        return switch (normalized) {
            case "ember_spark" -> "Ignite one targeted creature.";
            case "frostbite" -> "Damage and slow one targeted creature.";
            case "gust" -> "Blast one targeted creature backward.";
            case "gleam" -> "Damage and reveal one target with Glowing.";
            case "lesser_ward" -> "Gain temporary Resistance and Absorption.";
            case "force_tap" -> "Damage and knock back one target.";
            case "arcane_jab" -> "A quick, efficient strike of magic damage.";
            case "shadow_veil" -> "Become temporarily invisible.";
            case "fire_bolt" -> "A stronger targeted fire attack.";
            case "ice_shard" -> "A stronger targeted frost attack.";
            case "gale_step" -> "Launch yourself forward on a burst of wind.";
            case "radiant_mend" -> "Heal yourself and gain Regeneration.";
            case "fire_strike" -> "Deliver a high-damage targeted fire strike.";
            case "frostbind" -> "Deal heavy frost damage and slow one targeted creature.";
            case "repulse" -> "Damage and throw back nearby hostile creatures.";
            case "umbral_drain" -> "Damage one target and restore your health.";
            case "ember_field" -> "Burn hostile creatures surrounding you.";
            case "rime_field" -> "Damage and heavily slow nearby hostiles.";
            case "updraft" -> "Launch nearby hostile creatures upward.";
            case "lightwell" -> "Heal nearby allies over several seconds.";
            case "bulwark" -> "Gain a strong defensive ward.";
            case "shockwave" -> "Damage and knock back nearby hostiles.";
            case "force_spear" -> "Pierce hostile creatures in a long line.";
            case "gloom" -> "Gain invisibility and a burst of speed.";
            case "flame_wave" -> "Burn hostile creatures in a forward cone.";
            case "ice_wall" -> "Raise a frost barrier that stops projectiles and slows enemies.";
            case "wind_wall" -> "Raise a wind barrier that stops projectiles and pushes enemies away.";
            case "healing_circle" -> "Strongly heal nearby allies over several seconds.";
            case "detonation" -> "Create a large damaging blast around you.";
            case "force_lance" -> "Strike hostiles along a focused arcane beam.";
            case "umbral_snare" -> "Damage and slow nearby hostiles with shadow bindings.";
            case "frost_nova" -> "Damage, repel, and freeze nearby hostiles.";
            case "call_lightning" -> "Strike a targeted creature or block with lightning.";
            case "nightfall" -> "Hide yourself and weaken nearby hostiles in darkness.";
            case "summon_undead" -> "Summon up to three temporary Bound Dead.";
            case "resurrection" -> "Arm a 60-second ward that prevents one nearby ally's death.";
            case "meteor" -> "Call down a devastating fiery blast around you.";
            case "blizzard" -> "Damage and slow hostiles in a wide frozen storm.";
            case "tempest" -> "Summon a storm that damages and slows nearby hostiles.";
            case "sanctuary" -> "Powerfully heal allies in a wide area over several seconds.";
            case "citadel" -> "Create an overwhelming personal defensive ward.";
            case "cataclysm" -> "Rupture the surrounding area with fire, burning and weakening hostiles.";
            case "judgment" -> "Deliver radiant damage through a long piercing beam.";
            case "eclipse" -> "Vanish and weaken nearby hostiles in magical darkness.";
            default -> "Undocumented spell effect.";
        };
    }

    private static void wand(String id, String name, int tier, int mana, Map<MagicAffinity, Integer> req) {
        add(new SpellDefinition(id, name, FocusType.WAND, tier, mana, req, false));
    }

    private static void staff(String id, String name, int tier, int mana, Map<MagicAffinity, Integer> req) {
        add(new SpellDefinition(id, name, FocusType.STAFF, tier, mana, req, false));
    }

    private static void capstone(String id, String name, int mana, Map<MagicAffinity, Integer> req) {
        add(new SpellDefinition(id, name, FocusType.STAFF, 4, mana, req, true));
    }

    private static void add(SpellDefinition definition) {
        SPELLS.put(definition.id(), definition);
    }

    private static Map<MagicAffinity, Integer> req(Object... pairs) {
        Map<MagicAffinity, Integer> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            result.put((MagicAffinity) pairs[i], (Integer) pairs[i + 1]);
        }
        return result;
    }
}
