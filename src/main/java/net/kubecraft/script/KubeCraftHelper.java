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
    public boolean hasTagDefinition(String tag) {
        return this.plugin.registry().tags().containsKey(tag);
    }

    public boolean hasTag(ItemStack stack, String tag) {
        String id = this.itemId(stack);
        return id != null && this.plugin.registry().hasTag(id, tag);
    }

    public FoundItem findItem(Player player, String id) {
        ItemStack helmet = player.getInventory().getHelmet();
        if (id.equals(this.itemId(helmet))) {
            return new FoundItem(player, "head", helmet);
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        if (id.equals(this.itemId(main))) {
            return new FoundItem(player, "main", main);
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (id.equals(this.itemId(off))) {
            return new FoundItem(player, "off", off);
        }
        return null;
    }

    /** Same as {@link #findItem} but matches any item that belongs to the given KubeCraft tag. */
    public FoundItem findTaggedItem(Player player, String tag) {
        ItemStack helmet = player.getInventory().getHelmet();
        if (this.hasTag(helmet, tag)) {
            return new FoundItem(player, "head", helmet);
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        if (this.hasTag(main, tag)) {
            return new FoundItem(player, "main", main);
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (this.hasTag(off, tag)) {
            return new FoundItem(player, "off", off);
        }
        return null;
    }

    /** Consumes {@code amount} from the slot the item was found in. */
    public boolean consume(Player player, FoundItem found, int amount) {
        if (found == null || amount <= 0 || !org.bukkit.Bukkit.isOwnedByCurrentRegion(player)
                || !player.getUniqueId().equals(found.owner)) {
            return false;
        }
        var inventory = player.getInventory();
        ItemStack current = switch (found.slot) {
            case "head" -> inventory.getHelmet();
            case "off" -> inventory.getItemInOffHand();
            case "main" -> inventory.getHeldItemSlot() == found.held ? inventory.getItemInMainHand() : null;
            default -> null;
        };
        if (current == null || !current.equals(found.expected) || current.getAmount() < amount) {
            return false;
        }
        ItemStack remainder = current.getAmount() == amount ? null : current.clone();
        if (remainder != null) remainder.setAmount(current.getAmount() - amount);
        switch (found.slot) {
            case "head" -> inventory.setHelmet(remainder);
            case "off" -> inventory.setItemInOffHand(remainder);
            case "main" -> inventory.setItemInMainHand(remainder);
            default -> { return false; }
        }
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

        private final java.util.UUID owner;
        private final int held;
        private final ItemStack expected;

        FoundItem(Player player, String slot, ItemStack stack) {
            this.owner = player.getUniqueId();
            this.held = player.getInventory().getHeldItemSlot();
            this.expected = stack.clone();
            this.slot = slot;
            this.stack = stack.clone();
        }
    }
}