package com.skyborn.forager.paper.item;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingTrimRecipe;
import org.bukkit.Registry;
import org.bukkit.plugin.Plugin;

public final class RecipeService {
    private final Plugin plugin;
    private final ForagerItems items;
    public RecipeService(Plugin plugin, ForagerItems items) { this.plugin = plugin; this.items = items; }

    public void register() {
        shaped("cowboy_hat", new String[]{" L ", "LLL"}, 'L', Material.LEATHER);
        shaped("arcane_hood", new String[]{"FFF", "F F"}, 'F', "arcane_fabric");
        shaped("arcane_leggings", new String[]{"FFF", "F F", "F F"}, 'F', "arcane_fabric");
        var fabric=new ShapelessRecipe(new NamespacedKey(plugin,"arcane_fabric"),items.create("arcane_fabric",2)); fabric.addIngredient(4,Material.STRING);fabric.addIngredient(Material.AMETHYST_SHARD);Bukkit.addRecipe(fabric);
        shaped("excavation_ledger",new String[]{" B ","CTC"},'B',Material.BOOK,'C',Material.COPPER_INGOT,'T',Material.CRAFTING_TABLE);
        shaped("sigil_beacon",new String[]{" A ","CGC","OOO"},'A',Material.AMETHYST_SHARD,'C',Material.COPPER_INGOT,'G',Material.GLASS,'O',Material.OBSIDIAN);
        shaped("breach_plinth",new String[]{"ACA","OOO","SSS"},'A',Material.AMETHYST_SHARD,'C',Material.COPPER_INGOT,'O',Material.OBSIDIAN,'S',Material.SMOOTH_STONE);
        shaped("arcane_robe", new String[]{"F F", "FFF", "FFF"}, 'F', "arcane_fabric");
        shaped("freight_wagon", new String[]{"I I", "PCP", "WWW"}, 'I', Material.IRON_INGOT, 'P', Material.SPRUCE_PLANKS, 'C', Material.CHEST, 'W', Material.OAK_LOG);
        shaped("horse_harness", new String[]{"LIL", "LSL", " L "}, 'L', Material.LEATHER, 'I', Material.IRON_INGOT, 'S', Material.STRING);
        shaped("arcane_workbench", new String[]{" A ", "CEC", "OOO"}, 'A', Material.AMETHYST_SHARD, 'C', Material.COPPER_INGOT, 'E', Material.ENCHANTING_TABLE, 'O', Material.OBSIDIAN);
        shaped("equipment_forge", new String[]{"III", "CAC", "SSS"}, 'I', Material.IRON_INGOT, 'C', Material.COPPER_INGOT, 'A', Material.ANVIL, 'S', Material.SMOOTH_STONE);
        shaped("evertorch", new String[]{" E ", " B ", " S "}, 'E', "evertorch_ember", 'B', Material.BLAZE_ROD, 'S', Material.STICK);
        for (String affinity : new String[]{"flame", "frost", "wind", "light", "defense", "blast", "strike", "darkness"}) {
            shaped(affinity + "_orb", new String[]{"SS", "SS"}, 'S', affinity + "_shard");
            shaped(affinity + "_wand", new String[]{" S", "T "}, 'S', affinity + "_shard", 'T', Material.STICK);
            shaped(affinity + "_staff", new String[]{"  O", " T ", "T  "}, 'O', affinity + "_orb", 'T', Material.STICK);
        }
        shaped("solar_fragment",new String[]{" R ","GFG"," G "},'R',"centurion_seal",'F',"flame_shard",'G',Material.GOLD_INGOT);
        shaped("antiquarians_bell",new String[]{"RBR"},'R',"relic_shard",'B',Material.BELL);
        registerTrim("runebound");
        registerTrim("stargazer");
    }

    private void registerTrim(String patternId) {
        var pattern = Registry.TRIM_PATTERN.get(new NamespacedKey("forager", patternId));
        if (pattern == null) { plugin.getLogger().warning("Trim pattern is unavailable: forager:" + patternId); return; }
        var template = new RecipeChoice.ExactChoice(java.util.List.of(items.create(patternId + "_trim_template")));
        var base = new RecipeChoice.MaterialChoice(Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE, Material.LEATHER_LEGGINGS, Material.LEATHER_BOOTS,
                Material.CHAINMAIL_HELMET, Material.CHAINMAIL_CHESTPLATE, Material.CHAINMAIL_LEGGINGS, Material.CHAINMAIL_BOOTS,
                Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS,
                Material.GOLDEN_HELMET, Material.GOLDEN_CHESTPLATE, Material.GOLDEN_LEGGINGS, Material.GOLDEN_BOOTS,
                Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS,
                Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS, Material.TURTLE_HELMET);
        var addition = new RecipeChoice.MaterialChoice(Material.REDSTONE, Material.PRISMARINE_CRYSTALS, Material.EMERALD, Material.GLOWSTONE_DUST,
                Material.LAPIS_LAZULI, Material.BLAZE_POWDER, Material.AMETHYST_SHARD, Material.ECHO_SHARD);
        Bukkit.addRecipe(new SmithingTrimRecipe(new NamespacedKey(plugin, patternId + "_trim"), template, base, addition, pattern));
    }

    private void shaped(String id, String[] shape, Object... ingredients) {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, id), items.create(id)); recipe.shape(shape);
        for (int i = 0; i < ingredients.length; i += 2) {
            char key = (Character) ingredients[i]; Object value = ingredients[i + 1];
            if (value instanceof Material material) recipe.setIngredient(key, material);
            else recipe.setIngredient(key, new RecipeChoice.ExactChoice(java.util.List.of(items.create((String) value))));
        }
        Bukkit.addRecipe(recipe);
    }
}
