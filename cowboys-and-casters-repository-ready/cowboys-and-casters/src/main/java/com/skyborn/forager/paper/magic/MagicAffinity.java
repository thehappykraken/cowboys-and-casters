package com.skyborn.forager.paper.magic;

import java.util.Locale;

public enum MagicAffinity {
    FLAME(0xE05A32), FROST(0x72C9E8), WIND(0xA8E6CF), LIGHT(0xF6D66A),
    DEFENSE(0x6688A8), BLAST(0xD89942), STRIKE(0xB58CFF), DARKNESS(0x49375F);

    private final int color;

    MagicAffinity(int color) {
        this.color = color;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public int color() {
        return color;
    }

    public static MagicAffinity parse(String value) {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
