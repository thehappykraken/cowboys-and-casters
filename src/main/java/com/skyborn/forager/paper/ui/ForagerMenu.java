package com.skyborn.forager.paper.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import java.util.HashMap;
import java.util.Map;

/** Identity and actions are server-owned, never inferred from a title or item lore. */
public final class ForagerMenu implements InventoryHolder {
    private static boolean themed = true;
    public static void configure(boolean enabled) { themed=enabled; }
    private final Inventory inventory;
    private final String kind;
    private final Map<Integer, String> actions = new HashMap<>();
    public ForagerMenu(String kind, int size) {
        this.kind = kind;
        Component title=Component.text(kind);
        String background = switch (kind) {
            case "Orin the Antiquarian" -> "\ue004";
            case "Equipment Forge" -> "\ue005";
            case "Excavation Ledger" -> "\ue006";
            default -> size == 54 ? "\ue001" : "\ue002";
        };
        if (themed) title=Component.text("\ue000" + background + "\ue003")
                .font(new NamespacedKey("forager","menus"))
                .append(Component.text(kind,NamedTextColor.GOLD).font(new NamespacedKey("minecraft","default")));
        inventory = Bukkit.createInventory(this, size, title);
    }
    @Override public Inventory getInventory() { return inventory; }
    public String kind() { return kind; }
    public void action(int slot, String value) { actions.put(slot, value); }
    public String action(int slot) { return actions.get(slot); }
    public static Inventory create(String kind, int size) { return new ForagerMenu(kind, size).getInventory(); }
    public static void bind(Inventory inventory, int slot, String value) {
        ((ForagerMenu) inventory.getHolder()).action(slot, value);
    }
}
