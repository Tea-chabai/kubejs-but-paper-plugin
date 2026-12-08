package net.kubecraft.api;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.content.ContentRegistry;
import net.kubecraft.platform.ItemCreationException;
import org.bukkit.inventory.ItemStack;

/**
 * Public entry point for other plugins.
 *
 * <p>Typical use: build a {@link CustomItem}, call {@link #registerItem(CustomItem)} during
 * your own enable (or before a reload), then {@link #reload()} so KubeCraft pushes the new
 * definition into CraftEngine.</p>
 */
public final class KubeCraftAPI {

    private static volatile KubeCraftPlugin plugin;

    private KubeCraftAPI() {
    }

    public static void init(KubeCraftPlugin instance) {
        plugin = instance;
    }

    private static KubeCraftPlugin require() {
        KubeCraftPlugin current = plugin;
        if (current == null) {
            throw new IllegalStateException("KubeCraft is not enabled");
        }
        return current;
    }

    public static ContentRegistry registry() {
        return require().registry();
    }

    /** Builds one item stack of a registered custom item. */
    public static ItemStack item(String id) throws ItemCreationException {
        return require().createItem(id, 1);
    }

    public static ItemStack item(String id, int amount) throws ItemCreationException {
        return require().createItem(id, amount);
    }

    public static boolean isCustomItemId(String id) {
        return require().registry().hasItem(id);
    }

    public static void registerItem(CustomItem item) {
        require().registerItemAtRuntime(item);
    }

    public static void registerRecipe(CustomRecipe recipe) {
        require().registerRecipeAtRuntime(recipe);
    }

    /** Re-reads the content folder and regenerates platform data. Must be called on the main thread. */
    public static boolean reload() {
        KubeCraftPlugin current = require();
        if (!org.bukkit.Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("KubeCraftAPI.reload() must be called from the main thread");
        }
        return current.reloadContent("api", true);
    }
}