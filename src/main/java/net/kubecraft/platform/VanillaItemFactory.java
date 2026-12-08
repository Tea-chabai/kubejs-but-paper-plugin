package net.kubecraft.platform;

import net.kubecraft.api.CustomItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Plain Bukkit item factory: a vanilla base material carrying a persistent data tag.
 * Used when CraftEngine is not installed, so the plugin still works on a vanilla Paper server.
 */
public final class VanillaItemFactory implements ItemFactory {

    private final NamespacedKey idKey;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public VanillaItemFactory(Plugin plugin) {
        this.idKey = new NamespacedKey(plugin, "item_id");
    }

    @Override
    public String platformName() {
        return "vanilla";
    }

    @Override
    public ItemStack create(CustomItem item, int amount) throws ItemCreationException {
        Material material = Material.matchMaterial(item.material());
        if (material == null || !material.isItem()) {
            throw new ItemCreationException("unknown material: " + item.material());
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            throw new ItemCreationException("material " + material + " has no item meta");
        }
        if (item.displayName() != null && !item.displayName().isBlank()) {
            meta.displayName(this.miniMessage.deserialize(item.displayName()));
        }
        if (!item.lore().isEmpty()) {
            meta.lore(item.lore().stream().map(this.miniMessage::deserialize).map(Component.class::cast).toList());
        }
        if (item.customModelData() != null) {
            meta.setCustomModelData(item.customModelData());
        }
        if (item.itemModel() != null && !item.itemModel().isBlank()) {
            NamespacedKey model = NamespacedKey.fromString(item.itemModel());
            if (model != null) {
                meta.setItemModel(model);
            }
        }
        if (item.maxStackSize() != null) {
            meta.setMaxStackSize(item.maxStackSize());
        }
        if (item.unbreakable()) {
            meta.setUnbreakable(true);
        }
        if (item.glint()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
        }
        for (var entry : item.enchantments().entrySet()) {
            NamespacedKey key = NamespacedKey.fromString(entry.getKey());
            if (key == null) {
                continue;
            }
            Enchantment enchantment = Registry.ENCHANTMENT.get(key);
            if (enchantment != null) {
                meta.addEnchant(enchantment, entry.getValue(), true);
            }
        }
        meta.getPersistentDataContainer().set(this.idKey, PersistentDataType.STRING, item.id());
        stack.setItemMeta(meta);
        stack.setAmount(Math.max(1, amount));
        return stack;
    }

    @Override
    public boolean isRegistered(String id) {
        return true;
    }

    @Override
    public String idOf(ItemStack stack) {
        if (stack == null || stack.getItemMeta() == null) {
            return null;
        }
        return stack.getItemMeta().getPersistentDataContainer().get(this.idKey, PersistentDataType.STRING);
    }
}