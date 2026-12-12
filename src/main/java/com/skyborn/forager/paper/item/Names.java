package com.skyborn.forager.paper.item;

public final class Names {
    private Names() {
    }

    /** Turns an item or enchantment id such as {@code flame_shard} into {@code Flame Shard}. */
    public static String title(String id) {
        var result = new StringBuilder();
        for (String part : id.split("_")) {
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.toString();
    }
}
