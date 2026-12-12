package com.skyborn.forager.paper.item;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StoredStatsTest {
    @Test
    void forgedEquipmentRanksAreClampedPerStat() {
        String forged = "damage=1000,defense=-4,spell_power=x";
        assertEquals(3, StoredStats.equipmentRank(forged, "damage"));
        assertEquals(0, StoredStats.equipmentRank(forged, "defense"));
        assertEquals(0, StoredStats.equipmentRank(forged, "spell_power"));
        assertEquals(5, StoredStats.equipmentRank("radius=1000", "radius"));
    }

    @Test
    void forgedEnchantmentLevelsStopAtThree() {
        assertEquals(3, StoredStats.enchantmentLevel("potency=100000", "potency"));
        assertEquals(2, StoredStats.enchantmentLevel("potency=2", "potency"));
        assertEquals(0, StoredStats.enchantmentLevel(null, "potency"));
    }

    @Test
    void emptyDataDecodesToNothing() {
        assertTrue(StoredStats.decode("").isEmpty());
        assertTrue(StoredStats.decode(null).isEmpty());
    }
}
