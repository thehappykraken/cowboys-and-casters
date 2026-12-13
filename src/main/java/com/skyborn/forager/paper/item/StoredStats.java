package com.skyborn.forager.paper.item;

import java.util.LinkedHashMap;
import java.util.Map;

/** Parses and clamps stats stored in item persistent data, which a forged item can set to anything. */
public final class StoredStats {
    public static final int MAX_ENCHANTMENT_LEVEL = 3;
    public static final int MAX_EVERTORCH_CHARGES = 64;

    private StoredStats() { }

    public static int equipmentCap(String stat) { return stat.equals("damage") ? 3 : 5; }

    /** Parses "key=value,key=value"; malformed entries are skipped. */
    public static Map<String, Integer> decode(String data) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (data == null || data.isBlank()) return result;
        for (String entry : data.split(",")) {
            String[] pair = entry.split("=", 2);
            if (pair.length == 2) try { result.put(pair[0], Integer.parseInt(pair[1])); } catch (NumberFormatException ignored) { }
        }
        return result;
    }

    public static int enchantmentLevel(String encoded, String id) {
        return Math.max(0, Math.min(MAX_ENCHANTMENT_LEVEL, decode(encoded).getOrDefault(id, 0)));
    }

    public static int equipmentRank(String encoded, String stat) {
        return Math.max(0, Math.min(equipmentCap(stat), decode(encoded).getOrDefault(stat, 0)));
    }
}
