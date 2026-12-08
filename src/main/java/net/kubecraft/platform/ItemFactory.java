package net.kubecraft.platform;

import net.kubecraft.api.CustomItem;
import org.bukkit.inventory.ItemStack;

/** Turns a {@link CustomItem} definition into a real item stack. */
public interface ItemFactory {

    /** Human readable platform name for logs and commands. */
    String platformName();

    /** Builds {@code amount} of the given item. */
    ItemStack create(CustomItem item, int amount) throws ItemCreationException;

    /** Whether the backing platform has this item registered right now. */
    boolean isRegistered(String id);

    /** Short platform specific description of a built stack, used by /kubecraft info. */
    default String describe(ItemStack stack) {
        return "";
    }

    /**
     * Server-side crafting probe: returns the recipe id and result when a single stack
     * used as the only crafting ingredient matches, or {@code null} when nothing matches.
     */
    default String matchCrafting(ItemStack stack) {
        return null;
    }

    /** Returns a short description of a registered recipe id, or {@code null} when unknown. */
    default String recipeInfo(String id) {
        return null;
    }

    /** Custom item id carried by this stack, or {@code null} for a plain vanilla item. */
    default String idOf(ItemStack stack) {
        return null;
    }
}