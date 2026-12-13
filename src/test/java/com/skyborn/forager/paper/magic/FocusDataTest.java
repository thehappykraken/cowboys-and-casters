package com.skyborn.forager.paper.magic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FocusDataTest {
    @Test
    void shardCostsGrowAndRanksStopAtEight() {
        var focus = new FocusData();
        int[] expectedCosts = {1, 2, 4, 8, 16, 32, 64, 128};
        for (int rank = 0; rank < expectedCosts.length; rank++) {
            assertEquals(rank, focus.level(MagicAffinity.FLAME));
            assertEquals(expectedCosts[rank], focus.nextShardCost(MagicAffinity.FLAME));
            assertTrue(focus.improve(MagicAffinity.FLAME));
        }
        assertEquals(8, focus.level(MagicAffinity.FLAME));
        assertFalse(focus.improve(MagicAffinity.FLAME));
    }

    @Test
    void encodedFocusRoundTripsWithoutLosingSelection() {
        var focus = new FocusData();
        focus.improve(MagicAffinity.FROST);
        focus.improve(MagicAffinity.FROST);
        focus.loadedSpells().add("frostbite");
        focus.loadedSpells().add("ice_shard");
        focus.selectedSpell("ice_shard");

        var decoded = FocusData.decode(focus.encode());
        assertEquals(2, decoded.level(MagicAffinity.FROST));
        assertEquals(focus.loadedSpells(), decoded.loadedSpells());
        assertEquals("ice_shard", decoded.selectedSpell());
    }

    @Test
    void spellRequirementsUseAllRequiredAffinities() {
        var focus = new FocusData();
        var fireStrike = SpellCatalog.get("fire_strike");
        assertNotNull(fireStrike);
        assertFalse(focus.qualifies(fireStrike));
        focus.improve(MagicAffinity.FLAME);
        focus.improve(MagicAffinity.FLAME);
        focus.improve(MagicAffinity.STRIKE);
        focus.improve(MagicAffinity.STRIKE);
        assertFalse(focus.qualifies(fireStrike));
        focus.improve(MagicAffinity.STRIKE);
        assertTrue(focus.qualifies(fireStrike));
    }

    @Test
    void decodeClampsForgedAffinitiesAndDropsUnknownSpells() {
        var decoded = FocusData.decode("flame=99,frost=-3;ember_spark,not_a_spell;ember_spark");
        assertEquals(8, decoded.level(MagicAffinity.FLAME));
        assertEquals(0, decoded.level(MagicAffinity.FROST));
        assertEquals(java.util.Set.of("ember_spark"), decoded.loadedSpells());
    }
}
