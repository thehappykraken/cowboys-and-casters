package com.skyborn.forager.paper.magic;

public enum FocusType {
    WAND(12, 4), STAFF(18, 6);

    private final int abilityCapacity;
    private final int spellSlots;

    FocusType(int abilityCapacity, int spellSlots) {
        this.abilityCapacity = abilityCapacity;
        this.spellSlots = spellSlots;
    }

    public int abilityCapacity() {
        return abilityCapacity;
    }

    public int spellSlots() {
        return spellSlots;
    }
}
