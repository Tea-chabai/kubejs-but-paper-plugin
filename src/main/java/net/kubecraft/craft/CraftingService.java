package net.kubecraft.craft;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.platform.ItemCreationException;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Server-side crafting for platforms that cannot use the Java recipe book (Bedrock/Geyser).
 * Checks the player's inventory for the exact ingredients of a KubeCraft recipe, consumes
 * them and hands out the result. Works identically for Java and Bedrock players.
 */
public final class CraftingService {

    private final KubeCraftPlugin plugin;

    public CraftingService(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    /** Result of an attempt, with a human readable message. */
    public record Result(boolean success, String message) {
    }

    public Result craft(Player player, CustomRecipe recipe) {
        Map<String, Integer> required = ingredientsOf(recipe);
        if (required.isEmpty()) {
            return new Result(false, "配方没有可解析的材料: " + recipe.id());
        }
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            int have = count(player, entry.getKey());
            if (have < entry.getValue()) {
                return new Result(false, "材料不足: " + entry.getKey() + " 需要 " + entry.getValue() + "，当前 " + have);
            }
        }
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            consume(player, entry.getKey(), entry.getValue());
        }
        try {
            ItemStack result = this.plugin.createItem(recipe.resultId(), recipe.resultCount());
            var leftovers = player.getInventory().addItem(result);
            for (ItemStack leftover : leftovers.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
            player.updateInventory();
            return new Result(true, "合成成功: " + recipe.resultId() + " x" + recipe.resultCount());
        } catch (ItemCreationException e) {
            return new Result(false, "产出生成失败: " + e.getMessage());
        }
    }

    /** Flattens a recipe into item id -> required amount. */
    public Map<String, Integer> ingredientsOf(CustomRecipe recipe) {
        Map<String, Integer> required = new LinkedHashMap<>();
        switch (recipe.type()) {
            case "shaped" -> {
                for (String row : recipe.pattern()) {
                    for (char c : row.toCharArray()) {
                        String id = recipe.ingredients().get(c);
                        if (id != null) {
                            required.merge(id, 1, Integer::sum);
                        }
                    }
                }
            }
            case "shapeless" -> {
                for (String id : recipe.shapelessIngredients()) {
                    required.merge(id, 1, Integer::sum);
                }
            }
            case "smithing_transform" -> {
                if (recipe.template() != null) {
                    required.merge(recipe.template(), 1, Integer::sum);
                }
                if (recipe.base() != null) {
                    required.merge(recipe.base(), 1, Integer::sum);
                }
                if (recipe.addition() != null) {
                    required.merge(recipe.addition(), 1, Integer::sum);
                }
            }
            case "smelting", "blasting", "smoking", "campfire_cooking", "stonecutting" -> {
                if (recipe.ingredient() != null) {
                    required.merge(recipe.ingredient(), 1, Integer::sum);
                }
            }
            default -> {
            }
        }
        return required;
    }

    private int count(Player player, String id) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (matches(stack, id)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private void consume(Player player, String id, int amount) {
        int left = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack stack = contents[slot];
            if (!matches(stack, id)) {
                continue;
            }
            int take = Math.min(left, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            if (stack.getAmount() <= 0) {
                player.getInventory().setItem(slot, null);
            }
            left -= take;
        }
    }

    private boolean matches(ItemStack stack, String id) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        String customId = this.plugin.itemFactory().idOf(stack);
        if (id.startsWith("minecraft:")) {
            // A custom item built on this material must not count as the vanilla item.
            return customId == null && stack.getType() == Material.matchMaterial(id.substring("minecraft:".length()));
        }
        return id.equals(customId);
    }

    public String normalize(String raw) {
        return net.kubecraft.util.Ids.normalize(raw, this.plugin.defaultNamespace()).toLowerCase(Locale.ROOT);
    }
}