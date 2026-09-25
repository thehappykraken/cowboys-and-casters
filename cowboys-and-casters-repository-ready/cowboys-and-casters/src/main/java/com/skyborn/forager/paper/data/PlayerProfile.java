package com.skyborn.forager.paper.data;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class PlayerProfile {
    public static final int SCHEMA = 1;
    private final UUID playerId;
    private int knowledge;
    private int artisanPoints;
    private double mana = 100;
    private double maximumMana = 100;
    private boolean magicAwakened;
    private final Map<String, Integer> mastery = new LinkedHashMap<>();
    private final Set<String> skills = new LinkedHashSet<>();
    private final Set<String> spells = new LinkedHashSet<>();
    private final Set<String> discoveries = new LinkedHashSet<>();
    private final Set<String> rewards = new LinkedHashSet<>();
    private final Set<String> sigilsPlaced = new LinkedHashSet<>();

    public PlayerProfile(UUID playerId) {
        this.playerId = playerId;
        for (String id : new String[]{"aurelian", "forge", "arcanum", "verdant", "tideborn", "veiled"}) mastery.put(id, 0);
    }

    public UUID playerId() { return playerId; }
    public int knowledge() { return knowledge; }
    public int artisanPoints() { return artisanPoints; }
    public double mana() { return mana; }
    public double maximumMana() { return maximumMana; }
    public boolean magicAwakened() { return magicAwakened; }
    public Map<String, Integer> mastery() { return mastery; }
    public Set<String> skills() { return skills; }
    public Set<String> spells() { return spells; }
    public Set<String> discoveries() { return discoveries; }
    public Set<String> rewards() { return rewards; }
    public Set<String> sigilsPlaced() { return sigilsPlaced; }

    public void knowledge(int value) { knowledge = Math.max(0, value); }
    public void artisanPoints(int value) { artisanPoints = Math.max(0, value); }
    public void mana(double value) { mana = Math.max(0, Math.min(maximumMana, value)); }
    public void maximumMana(double value) { maximumMana = Math.max(1, value); mana(mana); }
    public void magicAwakened(boolean value) { magicAwakened = value; }
    public void grantKnowledge(int amount) { knowledge(Math.addExact(knowledge, amount)); }
    public void grantArtisanPoints(int amount) { artisanPoints(Math.addExact(artisanPoints, amount)); }
    public void grantMastery(String culture, int amount) { mastery.put(culture, Math.max(0, mastery.getOrDefault(culture, 0) + amount)); }
    public boolean spendKnowledge(int amount) { if (amount < 0 || knowledge < amount) return false; knowledge -= amount; return true; }
    public boolean spendArtisan(int amount) { if (amount < 0 || artisanPoints < amount) return false; artisanPoints -= amount; return true; }
}

