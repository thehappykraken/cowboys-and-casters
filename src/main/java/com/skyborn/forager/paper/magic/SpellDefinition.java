package com.skyborn.forager.paper.magic;

import java.util.Map;

public record SpellDefinition(
        String id,
        String name,
        FocusType focusType,
        int tier,
        int manaCost,
        Map<MagicAffinity, Integer> requirements,
        boolean capstone
) {
    public SpellDefinition {
        requirements = Map.copyOf(requirements);
    }
}
