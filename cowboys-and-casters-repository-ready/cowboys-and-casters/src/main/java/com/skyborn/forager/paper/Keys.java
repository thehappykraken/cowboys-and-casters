package com.skyborn.forager.paper;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

public final class Keys {
    public final NamespacedKey itemId;
    public final NamespacedKey itemRevision;
    public final NamespacedKey equipmentStats;
    public final NamespacedKey focusData;
    public final NamespacedKey spellId;
    public final NamespacedKey enchantments;
    public final NamespacedKey soulbound;
    public final NamespacedKey npcType;
    public final NamespacedKey wagon;
    public final NamespacedKey wagonOwner;
    public final NamespacedKey wagonHorse;
    public final NamespacedKey wagonSeat;
    public final NamespacedKey finaleActor;
    public final NamespacedKey placedObject;
    public final NamespacedKey summonOwner;

    public Keys(Plugin plugin) {
        itemId = new NamespacedKey(plugin, "item_id");
        itemRevision = new NamespacedKey(plugin, "item_revision");
        equipmentStats = new NamespacedKey(plugin, "equipment_stats");
        focusData = new NamespacedKey(plugin, "focus_data");
        spellId = new NamespacedKey(plugin, "spell_id");
        enchantments = new NamespacedKey(plugin, "enchantments");
        soulbound = new NamespacedKey(plugin, "soulbound");
        npcType = new NamespacedKey(plugin, "npc_type");
        wagon = new NamespacedKey(plugin, "wagon");
        wagonOwner = new NamespacedKey(plugin, "wagon_owner");
        wagonHorse = new NamespacedKey(plugin, "wagon_horse");
        wagonSeat = new NamespacedKey(plugin, "wagon_seat");
        finaleActor = new NamespacedKey(plugin, "finale_actor");
        placedObject = new NamespacedKey(plugin, "placed_object");
        summonOwner = new NamespacedKey(plugin, "summon_owner");
    }
}
