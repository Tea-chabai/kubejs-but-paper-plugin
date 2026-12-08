package net.kubecraft.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional PlaceholderAPI integration. Uses reflection so KubeCraft keeps working
 * (and compiles) when PlaceholderAPI is not installed.
 */
public final class Placeholders {

    private static final Method SET_PLACEHOLDERS;

    static {
        Method method = null;
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                Class<?> api = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
                method = api.getMethod("setPlaceholders", Player.class, String.class);
            } catch (ReflectiveOperationException ignored) {
                method = null;
            }
        }
        SET_PLACEHOLDERS = method;
    }

    private Placeholders() {
    }

    public static boolean available() {
        return SET_PLACEHOLDERS != null;
    }

    /** Expands {@code %placeholder%} in the item's display name and lore for this player. */
    public static ItemStack apply(ItemStack stack, Player player) {
        if (SET_PLACEHOLDERS == null || stack == null || !stack.hasItemMeta()) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        boolean changed = false;
        if (meta.hasDisplayName()) {
            meta.displayName(parse(expand(player, plain(meta.displayName()))));
            changed = true;
        }
        if (meta.hasLore()) {
            List<Component> lore = new ArrayList<>();
            for (Component line : meta.lore()) {
                lore.add(parse(expand(player, plain(line))));
            }
            meta.lore(lore);
            changed = true;
        }
        if (changed) {
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static Component parse(String text) {
        return LegacyComponentSerializer.legacySection().deserialize(text);
    }

    private static String expand(Player player, String text) {
        try {
            return (String) SET_PLACEHOLDERS.invoke(null, player, text);
        } catch (ReflectiveOperationException e) {
            return text;
        }
    }
}