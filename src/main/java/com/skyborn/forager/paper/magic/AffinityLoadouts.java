package com.skyborn.forager.paper.magic;

/** Starter rewards require only the rank already present on their matching new staff. */
public final class AffinityLoadouts {
    private AffinityLoadouts() { }
    public static String starterStaffSpell(MagicAffinity affinity) {
        return switch(affinity) {
            case FLAME -> "ember_field";
            case FROST -> "rime_field";
            case WIND -> "updraft";
            case LIGHT -> "lightwell";
            case DEFENSE -> "bulwark";
            case BLAST -> "shockwave";
            case STRIKE -> "force_spear";
            case DARKNESS -> "gloom";
        };
    }
}
