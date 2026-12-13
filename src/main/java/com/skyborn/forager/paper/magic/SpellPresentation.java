package com.skyborn.forager.paper.magic;
import java.util.*;
import java.util.stream.Collectors;
/** Shared scroll and workbench descriptions, from the actual casting requirements. */
public final class SpellPresentation {
    private SpellPresentation() {}
    public static List<String> requirements(SpellDefinition spell) {
        List<String> lines=new ArrayList<>();
        lines.add("Focus: "+spell.focusType().name().toLowerCase(Locale.ROOT)+" | Tier "+spell.tier()+" | Mana "+spell.manaCost());
        spell.requirements().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->lines.add(e.getKey().id()+" affinity rank "+e.getValue()));
        lines.add("Discover a FORAGER structure to awaken world magic.");
        lines.add("Study scroll at the Arcane Workbench (consumes one).");
        lines.add("Then hold your focus, upgrade affinities, and equip the spell.");
        return lines;
    }
    public static String missing(FocusData data,SpellDefinition spell) {
        return spell.requirements().entrySet().stream().filter(e->data.level(e.getKey())<e.getValue()).sorted(Map.Entry.comparingByKey()).map(e->e.getKey().id()+" "+data.level(e.getKey())+"/"+e.getValue()).collect(Collectors.joining(", "));
    }
}
