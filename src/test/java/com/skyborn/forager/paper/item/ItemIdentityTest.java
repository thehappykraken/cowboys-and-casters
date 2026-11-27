package com.skyborn.forager.paper.item;

import com.skyborn.forager.paper.Keys;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the actual item reader and consumer with minimal API stand-ins, without a server. */
class ItemIdentityTest {
    private final Plugin plugin=proxy(Plugin.class,(object,method,args)->switch(method.getName()) {
        case "namespace" -> "foragerlostages";
        case "getName" -> "ForagerLostAges";
        case "getResource" -> getClass().getResourceAsStream("/"+args[0]);
        default -> null;
    });
    private final Keys keys=new Keys(plugin);
    private final ForagerItems items=new ForagerItems(plugin,keys);
    @SuppressWarnings("unchecked") private static <T>T proxy(Class<T> type,java.lang.reflect.InvocationHandler handler) {
        return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},handler);
    }
    private static class Stack extends ItemStack {
        private final ItemMeta meta;
        private int amount;
        Stack(NamespacedKey key,String id,int amount) {
            super();this.amount=amount;
            var values=Map.of(key,id);
            var data=proxy(PersistentDataContainer.class,(object,method,args)->switch(method.getName()) {
                case "get" -> values.get(args[0]);
                case "has" -> values.containsKey(args[0]);
                default -> null;
            });
            meta=proxy(ItemMeta.class,(object,method,args)->method.getName().equals("getPersistentDataContainer") ? data : null);
        }
        @Override public Material getType() { return Material.PAPER; }
        @Override public boolean isEmpty() { return amount<=0; }
        @Override public boolean hasItemMeta() { return true; }
        @Override public ItemMeta getItemMeta() { return meta; }
        @Override public int getAmount() { return amount; }
        @Override public void setAmount(int amount) { this.amount=amount; }
    }
    @Test void acceptsDatapackLootNamespaceAndCanonicalRuntimeNamespace() {
        assertEquals("deepvault_sigil",items.id(new Stack(new NamespacedKey("forager","item_id"),"forager:deepvault_sigil",1)).orElseThrow());
        assertEquals("relic_shard",items.id(new Stack(keys.itemId,"relic_shard",4)).orElseThrow());
    }
    @Test void rejectsUnknownIdsEvenWhenTheirTagUsesAnAcceptedNamespace() {
        assertTrue(items.id(new Stack(new NamespacedKey("forager","item_id"),"unregistered_reward",1)).isEmpty());
    }
    @Test void failedPurchaseDoesNotPartiallyConsumeCurrency() {
        var stack=new Stack(keys.itemId,"relic_shard",3);
        var inventory=proxy(PlayerInventory.class,(object,method,args)->method.getName().equals("getStorageContents") ? new ItemStack[]{stack,null} : null);
        assertFalse(items.consume(inventory,"relic_shard",5));assertEquals(3,stack.getAmount());
        assertFalse(items.consume(inventory,"relic_shard",-1));assertEquals(3,stack.getAmount());
        assertTrue(items.consume(inventory,"relic_shard",2));assertEquals(1,stack.getAmount());
    }
}
