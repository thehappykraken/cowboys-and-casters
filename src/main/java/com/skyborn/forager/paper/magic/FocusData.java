package com.skyborn.forager.paper.magic;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FocusData {
    private final Map<MagicAffinity, Integer> affinities = new EnumMap<>(MagicAffinity.class);
    private final Set<String> loadedSpells = new LinkedHashSet<>();
    private String selectedSpell = "";

    public FocusData() { for (var affinity : MagicAffinity.values()) affinities.put(affinity, 0); }
    public Map<MagicAffinity, Integer> affinities() { return affinities; }
    public Set<String> loadedSpells() { return loadedSpells; }
    public String selectedSpell() { return selectedSpell; }
    public void selectedSpell(String value) { selectedSpell = value == null ? "" : value; }
    public int level(MagicAffinity affinity) { return affinities.getOrDefault(affinity, 0); }
    public boolean qualifies(SpellDefinition spell) { return spell.requirements().entrySet().stream().allMatch(entry -> level(entry.getKey()) >= entry.getValue()); }

    public int nextShardCost(MagicAffinity affinity) {
        int level = level(affinity);
        return level <= 0 ? 1 : 1 << Math.min(level, 10);
    }

    public boolean improve(MagicAffinity affinity) {
        int current = level(affinity);
        if (current >= 8) return false;
        affinities.put(affinity, current + 1);
        return true;
    }

    public String encode() {
        var scores = new ArrayList<String>();
        affinities.forEach((key, value) -> scores.add(key.id() + "=" + value));
        return String.join(",", scores) + ";" + String.join(",", loadedSpells) + ";" + selectedSpell;
    }

    public static FocusData decode(String encoded) {
        var result = new FocusData();
        if (encoded == null || encoded.isBlank()) return result;
        String[] sections = encoded.split(";", -1);
        if (sections.length > 0) for (String score : sections[0].split(",")) {
            String[] pair = score.split("=", 2);
            if (pair.length != 2) continue;
            try { result.affinities.put(MagicAffinity.parse(pair[0]), Math.max(0, Math.min(8, Integer.parseInt(pair[1])))); }
            catch (RuntimeException ignored) { }
        }
        if (sections.length > 1 && !sections[1].isBlank()) for (String id : sections[1].split(",")) if (SpellCatalog.get(id) != null) result.loadedSpells.add(id);
        if (sections.length > 2) result.selectedSpell(sections[2]);
        return result;
    }
}

