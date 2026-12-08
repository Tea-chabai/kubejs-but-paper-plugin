package net.kubecraft.craftengine;

import net.kubecraft.api.CustomItem;
import net.kubecraft.platform.ItemCreationException;
import net.kubecraft.platform.ItemFactory;
import net.momirealms.craftengine.bukkit.api.CraftEngineItems;
import net.momirealms.craftengine.bukkit.item.BukkitItemDefinition;
import net.momirealms.craftengine.bukkit.item.BukkitItemManager;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.item.ItemBuildContext;
import net.momirealms.craftengine.core.item.recipe.Recipe;
import net.momirealms.craftengine.core.item.recipe.RecipeType;
import net.momirealms.craftengine.core.item.recipe.UniqueIdItem;
import net.momirealms.craftengine.core.item.recipe.input.CraftingInput;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Item factory backed by CraftEngine. Items are built by CraftEngine itself, which means the
 * stack carries the CraftEngine item id and CraftEngine's client-bound processors, so Java
 * clients get the custom model and Bedrock clients get the mapped item.
 */
public final class CraftEngineItemFactory implements ItemFactory {

    @Override
    public String platformName() {
        return "CraftEngine";
    }

    @Override
    public ItemStack create(CustomItem item, int amount) throws ItemCreationException {
        BukkitItemDefinition definition;
        try {
            definition = CraftEngineItems.byId(item.id());
        } catch (RuntimeException e) {
            throw new ItemCreationException("CraftEngine lookup failed for " + item.id(), e);
        }
        if (definition == null) {
            throw new ItemCreationException("CraftEngine has not loaded " + item.id() + " yet; run /kubecraft reload");
        }
        ItemStack stack = definition.buildBukkitItem();
        if (stack == null) {
            throw new ItemCreationException("CraftEngine returned an empty stack for " + item.id());
        }
        stack.setAmount(Math.max(1, amount));
        return stack;
    }

    @Override
    public boolean isRegistered(String id) {
        try {
            return CraftEngineItems.byId(id) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Exposes the CraftEngine id and the item model component so commands can prove the stack is a CraftEngine item. */
    @Override
    public String describe(ItemStack stack) {
        try {
            Key id = CraftEngineItems.getCustomItemId(stack);
            var meta = stack.getItemMeta();
            var model = meta == null ? null : meta.getItemModel();
            String extra = "";
            if (meta != null) {
                extra = ", rarity=" + (meta.hasRarity() ? meta.getRarity() : "default")
                        + ", attrs=" + (meta.getAttributeModifiers() == null ? 0 : meta.getAttributeModifiers().size())
                        + ", unbreakable=" + meta.isUnbreakable();
            }
            return "ceId=" + (id == null ? "none" : id.asString()) + ", itemModel=" + model + extra;
        } catch (RuntimeException e) {
            return "ceId=<error: " + e.getMessage() + ">";
        }
    }

    @Override
    public String idOf(ItemStack stack) {
        try {
            Key id = CraftEngineItems.getCustomItemId(stack);
            return id == null ? null : id.asString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public String recipeInfo(String id) {
        try {
            var recipe = CraftEngine.instance().recipeManager().recipeById(Key.of(id)).orElse(null);
            if (recipe == null) {
                return null;
            }
            return recipe.type() + " " + recipe.id().asString() + " (" + recipe.serializerType().asString() + ")";
        } catch (RuntimeException e) {
            return "error: " + e.getMessage();
        }
    }

    /**
     * Asks CraftEngine's recipe manager whether a 1x1 crafting input made of this stack
     * matches a recipe. This is the same lookup the server performs when a player takes
     * the result out of the crafting grid, so it is a real end-to-end recipe check.
     */
    @Override
    public String matchCrafting(ItemStack stack) {
        try {
            Item item = BukkitItemManager.instance().wrap(stack);
            CraftingInput input = CraftingInput.of(1, 1, List.of(UniqueIdItem.of(item)));
            Recipe recipe = CraftEngine.instance().recipeManager().recipeByInput(RecipeType.CRAFTING, input);
            if (recipe == null) {
                return null;
            }
            Item result = recipe.assemble(input, ItemBuildContext.empty());
            return recipe.id().asString() + " -> " + result.id().asString() + " x" + result.count();
        } catch (RuntimeException e) {
            return "error: " + e.getMessage();
        }
    }
}