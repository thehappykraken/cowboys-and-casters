package com.skyborn.forager.paper.data;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerProfileTest {
    @Test
    void resourcesCannotBeSpentBelowZero() {
        var profile = new PlayerProfile(UUID.randomUUID());
        profile.grantKnowledge(5);
        profile.grantArtisanPoints(3);
        assertTrue(profile.spendKnowledge(5));
        assertFalse(profile.spendKnowledge(1));
        assertTrue(profile.spendArtisan(2));
        assertFalse(profile.spendArtisan(2));
        assertEquals(0, profile.knowledge());
        assertEquals(1, profile.artisanPoints());
    }

    @Test
    void manaIsClampedWhenMaximumChanges() {
        var profile = new PlayerProfile(UUID.randomUUID());
        profile.maximumMana(150);
        profile.mana(140);
        assertEquals(140, profile.mana());
        profile.maximumMana(80);
        assertEquals(80, profile.mana());
        profile.mana(-10);
        assertEquals(0, profile.mana());
    }

    @Test
    void allSixMasteriesExistAndClampAtZero() {
        var profile = new PlayerProfile(UUID.randomUUID());
        assertEquals(6, profile.mastery().size());
        profile.grantMastery("aurelian", 10);
        profile.grantMastery("aurelian", -20);
        assertEquals(0, profile.mastery().get("aurelian"));
    }
}
