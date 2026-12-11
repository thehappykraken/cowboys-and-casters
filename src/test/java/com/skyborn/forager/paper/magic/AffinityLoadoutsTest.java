package com.skyborn.forager.paper.magic;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AffinityLoadoutsTest {
    @Test void everyRewardStaffCanQualifyForItsIncludedScrollWithoutAnUpgrade() {
        for(var affinity:MagicAffinity.values()) {
            var focus=new FocusData();focus.improve(affinity);
            var spell=SpellCatalog.get(AffinityLoadouts.starterStaffSpell(affinity));
            assertEquals(FocusType.STAFF,spell.focusType());
            assertTrue(focus.qualifies(spell),affinity.id());
        }
    }
    @Test void eachAffinityUpgradeOfferIsAWandSpellUsingThatAffinity() throws Exception {
        try(var in=getClass().getResourceAsStream("/traders.json")) {
            int count=0;
            for(var value:JsonParser.parseReader(new InputStreamReader(in)).getAsJsonArray()) {
                var row=value.getAsJsonObject();String id=row.get("id").getAsString();
                if(!id.endsWith("_tier2"))continue;
                var affinity=MagicAffinity.parse(id.substring(0,id.length()-6));
                var spell=SpellCatalog.get(row.get("result").getAsString().substring(7));
                assertEquals(FocusType.WAND,spell.focusType(),id);
                assertTrue(spell.requirements().containsKey(affinity),id);count++;
            }
            assertEquals(8,count);
        }
    }
}
