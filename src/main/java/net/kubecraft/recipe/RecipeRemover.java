package net.kubecraft.recipe;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Runtime recipe removal, the KubeJS {@code e.remove(...)} equivalent. */
public final class RecipeRemover {

    private RecipeRemover() {
    }

    /** Removes recipes by exact {@link NamespacedKey}; returns how many were found and removed. */
    public static int removeByIds(Collection<String> ids) {
        int removed = 0;
        for (String raw : ids) {
            NamespacedKey key = NamespacedKey.fromString(raw.toLowerCase(Locale.ROOT));
            if (key == null) {
                continue;
            }
            if (Bukkit.getRecipe(key) != null && Bukkit.removeRecipe(key)) {
                removed++;
            }
        }
        Bukkit.updateRecipes();
        return removed;
    }

    /** Removes every recipe whose output is one of the given vanilla materials. */
    public static int removeByOutputs(Collection<String> materialIds) {
        List<NamespacedKey> targets = new ArrayList<>();
        for (String raw : materialIds) {
            Material material = Material.matchMaterial(raw.startsWith("minecraft:") ? raw.substring("minecraft:".length()) : raw);
            if (material == null) {
                continue;
            }
            var iterator = Bukkit.recipeIterator();
            while (iterator.hasNext()) {
                Recipe recipe = iterator.next();
                ItemStack result = recipe.getResult();
                if (result != null && result.getType() == material && recipe instanceof org.bukkit.Keyed keyed) {
                    targets.add(keyed.getKey());
                }
            }
        }
        int removed = 0;
        for (NamespacedKey key : targets) {
            if (Bukkit.removeRecipe(key)) {
                removed++;
            }
        }
        Bukkit.updateRecipes();
        return removed;
    }

    /** Removes every recipe in the given namespace, e.g. {@code kubecraft}. */
    public static int removeByNamespace(String namespace) {
        List<NamespacedKey> targets = new ArrayList<>();
        var iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            if (!(recipe instanceof org.bukkit.Keyed keyed)) {
                continue;
            }
            NamespacedKey key = keyed.getKey();
            if (key.getNamespace().equalsIgnoreCase(namespace)) {
                targets.add(key);
            }
        }
        int removed = 0;
        for (NamespacedKey key : targets) {
            if (Bukkit.removeRecipe(key)) {
                removed++;
            }
        }
        Bukkit.updateRecipes();
        return removed;
    }
}