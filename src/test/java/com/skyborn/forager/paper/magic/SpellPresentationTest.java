package com.skyborn.forager.paper.magic;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SpellPresentationTest {
    @Test void everyScrollStatesEveryCastingRequirement() {
        for(var s:SpellCatalog.all().values()) {
            String lore=String.join("\n",SpellPresentation.requirements(s));
            assertTrue(lore.contains(s.focusType().name().toLowerCase()));
            assertTrue(lore.contains("Mana "+s.manaCost()));
            for(var e:s.requirements().entrySet())assertTrue(lore.contains(e.getKey().id()+" affinity rank "+e.getValue()));
        }
    }
    @Test void missingRanksDisappearOnlyWhenRequiredRanksAreMet() {
        var spell=SpellCatalog.get("fire_bolt");var focus=new FocusData();
        assertFalse(SpellPresentation.missing(focus,spell).isBlank());
        for(var e:spell.requirements().entrySet())while(focus.level(e.getKey())<e.getValue())focus.improve(e.getKey());
        assertEquals("",SpellPresentation.missing(focus,spell));assertTrue(focus.qualifies(spell));
    }
}
