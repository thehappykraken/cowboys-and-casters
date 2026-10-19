package com.skyborn.forager.paper.progression;

import com.skyborn.forager.paper.data.PlayerProfile;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ProgressionCatalogTest {
    @Test void loadsAllSkillsAndResolvesEveryPrerequisiteWithoutCycles() {
        var catalog=new ProgressionService(null).skills();
        assertEquals(36,catalog.size());
        assertEquals(21,catalog.values().stream().filter(skill->skill.culture().equals("arcanum")).count());
        for (var skill:catalog.values()) {
            assertTrue(skill.knowledge()>0);
            assertTrue(skill.mastery()>0);
            visit(skill.id(),catalog,new HashSet<>(),new HashSet<>());
        }
    }
    private void visit(String id,java.util.Map<String,ProgressionService.Skill> catalog,Set<String> path,Set<String> done) {
        if (done.contains(id)) return;
        assertTrue(path.add(id),"Cycle at "+id);
        assertNotNull(catalog.get(id),"Missing prerequisite "+id);
        for (String prerequisite:catalog.get(id).prerequisites()) visit(prerequisite,catalog,path,done);
        path.remove(id);done.add(id);
    }
    @Test void legacyLegionSkillRetainsItsEffectWithoutGrantingUnrelatedSkills() {
        var profile=new PlayerProfile(UUID.randomUUID());profile.skills().add("aurelian:legion_training");
        assertTrue(ProgressionService.has(profile,"aurelian","legion_training"));
        assertFalse(ProgressionService.has(profile,"arcanum","wand_initiate"));
        profile.skills().add("forge:careful_hands");
        assertFalse(ProgressionService.has(profile,"forge","metallurgy"));
    }
    @Test void forgeLordsCatalogUsesExistingForgeMasteryAccount() {
        var catalog=new ProgressionService(null).skills();
        assertEquals(3,catalog.values().stream().filter(skill->skill.culture().equals("forge")).count());
        var profile=new PlayerProfile(UUID.randomUUID());profile.skills().add("forager:forge_lords/metallurgy");
        assertTrue(ProgressionService.has(profile,"forge","metallurgy"));
    }
}
