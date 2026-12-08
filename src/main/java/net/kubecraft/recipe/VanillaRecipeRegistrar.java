package net.kubecraft.recipe;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.api.CustomItem;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.content.ContentRegistry;
import net.kubecraft.platform.ItemCreationException;
import net.kubecraft.platform.ItemFactory;
import net.kubecraft.util.Ids;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmokingRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;

/**
 * Registers recipes through the plain Bukkit API. Only used when CraftEngine is absent:
 * with CraftEngine installed, CraftEngine owns the recipe registry (and its recipe packets),
 * so registering here as well would duplicate entries in the recipe book.
 */
public final class VanillaRecipeRegistrar {

    private final KubeCraftPlugin plugin;
    private final Set<NamespacedKey> registered = new LinkedHashSet<>();

    public VanillaRecipeRegistrar(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public int register(ContentRegistry registry, ItemFactory factory) {
        unregisterAll();
        int count = 0;
        for (CustomRecipe recipe : registry.recipes()) {
            try {
                if (registerOne(recipe, registry, factory)) {
                    count++;
                }
            } catch (RuntimeException | ItemCreationException e) {
                this.plugin.getLogger().log(Level.WARNING, "could not register recipe " + recipe.id(), e);
            }
        }
        return count;
    }

    public void unregisterAll() {
        for (NamespacedKey key : this.registered) {
            Bukkit.removeRecipe(key);
        }
        this.registered.clear();
    }

    private boolean registerOne(CustomRecipe recipe, ContentRegistry registry, ItemFactory factory)
            throws ItemCreationException {
        NamespacedKey key = new NamespacedKey(this.plugin, Ids.toFileName(recipe.id()));
        ItemStack result = item(recipe.resultId(), recipe.resultCount(), registry, factory);
        switch (recipe.type()) {
            case "shaped" -> {
                ShapedRecipe shaped = new ShapedRecipe(key, result);
                shaped.shape(recipe.pattern().toArray(String[]::new));
                for (var entry : recipe.ingredients().entrySet()) {
                    RecipeChoice choice = choice(entry.getValue(), registry, factory);
                    if (choice == null) {
                        return false;
                    }
                    shaped.setIngredient(entry.getKey(), choice);
                }
                Bukkit.addRecipe(shaped);
            }
            case "shapeless" -> {
                ShapelessRecipe shapeless = new ShapelessRecipe(key, result);
                for (String ingredient : recipe.shapelessIngredients()) {
                    RecipeChoice choice = choice(ingredient, registry, factory);
                    if (choice == null) {
                        return false;
                    }
                    shapeless.addIngredient(choice);
                }
                Bukkit.addRecipe(shapeless);
            }
            case "smelting", "blasting", "smoking", "campfire_cooking" -> {
                RecipeChoice choice = choice(recipe.ingredient(), registry, factory);
                if (choice == null) {
                    return false;
                }
                float experience = recipe.experience() == null ? 0.0f : recipe.experience().floatValue();
                int time = recipe.time() == null ? 200 : recipe.time();
                switch (recipe.type()) {
                    case "smelting" -> Bukkit.addRecipe(new FurnaceRecipe(key, result, choice, experience, time));
                    case "blasting" -> Bukkit.addRecipe(new BlastingRecipe(key, result, choice, experience, time));
                    case "smoking" -> Bukkit.addRecipe(new SmokingRecipe(key, result, choice, experience, time));
                    default -> Bukkit.addRecipe(new CampfireRecipe(key, result, choice, experience, time));
                }
            }
            case "stonecutting" -> {
                RecipeChoice choice = choice(recipe.ingredient(), registry, factory);
                if (choice == null) {
                    return false;
                }
                Bukkit.addRecipe(new StonecuttingRecipe(key, result, choice));
            }
            case "smithing_transform" -> {
                this.plugin.getLogger().warning("smithing_transform recipe " + recipe.id()
                        + " needs CraftEngine; skipped on the vanilla fallback path");
                return false;
            }
            default -> {
                return false;
            }
        }
        this.registered.add(key);
        return true;
    }

    private ItemStack item(String id, int amount, ContentRegistry registry, ItemFactory factory)
            throws ItemCreationException {
        if (id.startsWith("minecraft:")) {
            Material material = Material.matchMaterial(Ids.path(id));
            if (material == null) {
                throw new ItemCreationException("unknown vanilla item " + id);
            }
            ItemStack stack = new ItemStack(material);
            stack.setAmount(amount);
            return stack;
        }
        CustomItem custom = registry.item(id)
                .orElseThrow(() -> new ItemCreationException("unknown item " + id));
        return factory.create(custom, amount);
    }

    private RecipeChoice choice(String reference, ContentRegistry registry, ItemFactory factory)
            throws ItemCreationException {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        if (reference.startsWith("#")) {
            String tagName = reference.substring(1);
            NamespacedKey tagKey = NamespacedKey.fromString(tagName);
            Tag<Material> tag = tagKey == null ? null : Bukkit.getTag(Tag.REGISTRY_ITEMS, tagKey, Material.class);
            if (tag == null) {
                this.plugin.getLogger().warning("unknown item tag " + reference + "; skipping recipe");
                return null;
            }
            List<Material> materials = new ArrayList<>();
            for (Material material : tag.getValues()) {
                materials.add(material);
            }
            return new RecipeChoice.MaterialChoice(materials);
        }
        if (reference.startsWith("minecraft:")) {
            Material material = Material.matchMaterial(Ids.path(reference));
            if (material == null) {
                return null;
            }
            return new RecipeChoice.MaterialChoice(material);
        }
        CustomItem custom = registry.item(reference).orElse(null);
        if (custom == null) {
            return null;
        }
        return new RecipeChoice.ExactChoice(factory.create(custom, 1));
    }
}