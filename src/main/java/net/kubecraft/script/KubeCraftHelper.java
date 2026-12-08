package net.kubecraft.script;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.platform.ItemCreationException;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Java helpers exposed to scripts as the global {@code KubeCraft} object. */
public final class KubeCraftHelper {

    private final KubeCraftPlugin plugin;

    public KubeCraftHelper(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isPlayer(Object object) {
        return object instanceof Player;
    }

    /** CraftEngine (or fallback) custom item id of a stack, or {@code null} for plain items. */
    public String itemId(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return null;
        }
        return this.plugin.itemFactory().idOf(stack);
    }

    /**
     * Finds a custom item on the player: helmet slot first, then main hand, then off hand.
     * Returns an object with {@code slot} ({@code head}/{@code main}/{@code off}) and {@code stack}.
     */
    public String entityType(Object entity) {
        return entity instanceof org.bukkit.entity.Entity e ? e.getType().getKey().toString() : String.valueOf(entity);
    }

    public double health(Object entity) {
        return entity instanceof org.bukkit.entity.Damageable damageable ? damageable.getHealth() : 0.0;
    }

    public void setHealth(Object entity, double value) {
        if (entity instanceof org.bukkit.entity.Damageable damageable) {
            damageable.setHealth(Math.max(0.0, Math.min(damageable.getMaxHealth(), value)));
        }
    }

    public String blockType(Object block) {
        return block instanceof org.bukkit.block.Block b ? b.getType().getKey().toString() : String.valueOf(block);
    }

    /** True when the item is a member of the named KubeCraft tag (e.g. {@code kubecraft:halos}). */
    public boolean hasTag(ItemStack stack, String tag) {
        String id = this.itemId(stack);
        return id != null && this.plugin.registry().hasTag(id, tag);
    }

    public FoundItem findItem(Player player, String id) {
        ItemStack helmet = player.getInventory().getHelmet();
        if (id.equals(this.itemId(helmet))) {
            return new FoundItem("head", helmet);
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        if (id.equals(this.itemId(main))) {
            return new FoundItem("main", main);
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (id.equals(this.itemId(off))) {
            return new FoundItem("off", off);
        }
        return null;
    }

    /** Same as {@link #findItem} but matches any item that belongs to the given KubeCraft tag. */
    public FoundItem findTaggedItem(Player player, String tag) {
        ItemStack helmet = player.getInventory().getHelmet();
        if (this.hasTag(helmet, tag)) {
            return new FoundItem("head", helmet);
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        if (this.hasTag(main, tag)) {
            return new FoundItem("main", main);
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (this.hasTag(off, tag)) {
            return new FoundItem("off", off);
        }
        return null;
    }

    /** Consumes {@code amount} from the slot the item was found in. */
    public boolean consume(Player player, FoundItem found, int amount) {
        if (found == null || found.stack == null || found.stack.getType().isAir()) {
            return false;
        }
        int left = found.stack.getAmount() - Math.max(1, amount);
        if (left <= 0) {
            switch (found.slot) {
                case "head" -> player.getInventory().setHelmet(null);
                case "off" -> player.getInventory().setItemInOffHand(null);
                default -> player.getInventory().setItemInMainHand(null);
            }
        } else {
            found.stack.setAmount(left);
        }
        player.updateInventory();
        return true;
    }

    public void effect(Player player, String effectId, int durationTicks, int amplifier) {
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.fromString(effectId));
        if (type == null) {
            this.plugin.getLogger().warning("Unknown potion effect: " + effectId);
            return;
        }
        player.addPotionEffect(new PotionEffect(type, Math.max(1, durationTicks), Math.max(0, amplifier), true, true));
    }

    public void sound(Player player, String soundId, float volume, float pitch) {
        player.playSound(player.getLocation(), soundId, volume, pitch);
    }

    public void message(Player player, String text) {
        player.sendMessage(LegacyComponentSerializer.legacySection().deserialize(text));
    }

    public String give(Player player, String id, int amount) {
        try {
            ItemStack stack = this.plugin.createItem(id, amount);
            player.getInventory().addItem(stack);
            return id;
        } catch (ItemCreationException e) {
            return "error: " + e.getMessage();
        }
    }

    /** Result of {@link #findItem(Player, String)}. */
    public static final class FoundItem {
        public final String slot;
        public final ItemStack stack;

        FoundItem(String slot, ItemStack stack) {
            this.slot = slot;
            this.stack = stack;
        }
    }
}