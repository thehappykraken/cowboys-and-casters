package com.skyborn.forager.paper.magic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpellCatalogTest {
    @Test
    void catalogContainsTheCompleteWandAndStaffTrees() {
        var spells = SpellCatalog.all();
        assertEquals(44, spells.size());
        assertEquals(16, spells.values().stream().filter(spell -> spell.focusType() == FocusType.WAND).count());
        assertEquals(28, spells.values().stream().filter(spell -> spell.focusType() == FocusType.STAFF).count());
    }

    @Test
    void everySpellHasValidMetadataAndAPlayerFacingSummary() {
        SpellCatalog.all().forEach((id, spell) -> {
            assertEquals(id, spell.id());
            assertFalse(spell.name().isBlank());
            assertTrue(spell.manaCost() > 0);
            assertTrue(spell.tier() >= 1 && spell.tier() <= 4);
            assertFalse(spell.requirements().isEmpty());
            assertFalse(SpellCatalog.summary(id).startsWith("Undocumented"), id);
        });
    }

    @Test
    void everyAffinityHasAStaffRewardAtTierTwo() {
        for(var affinity:MagicAffinity.values()) assertTrue(SpellCatalog.all().values().stream().anyMatch(spell->spell.focusType()==FocusType.STAFF && spell.tier()==2 && spell.requirements().containsKey(affinity)),affinity.name());
    }

    @Test
    void signatureSpellsKeepTheirDesignedRequirements() {
        var fireStrike = SpellCatalog.get("forager:fire_strike");
        assertEquals(2, fireStrike.requirements().get(MagicAffinity.FLAME));
        assertEquals(3, fireStrike.requirements().get(MagicAffinity.STRIKE));

        var resurrection = SpellCatalog.get("resurrection");
        assertTrue(resurrection.capstone());
        assertEquals(FocusType.STAFF, resurrection.focusType());
        assertEquals(100, resurrection.manaCost());
    }
}
