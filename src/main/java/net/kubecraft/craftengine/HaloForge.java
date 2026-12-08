package net.kubecraft.craftengine;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.platform.ItemCreationException;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockInteractEvent;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 光环锻造台：自定义方块，右键打开 3x9 界面（模板 / 基础 / 附加 + 结果）。
 * 左键不受拦截，所以生存模式可以正常挖掘。
 */
public final class HaloForge implements Listener {

    public static final String BLOCK_ID = "kubecraft:halo_forge";
    private static final int SLOT_TEMPLATE = 10;
    private static final int SLOT_BASE = 11;
    private static final int SLOT_ADDITION = 12;
    private static final int SLOT_ARROW = 14;
    private static final int SLOT_RESULT = 15;
    private static final int SIZE = 27;
    private static final NamespacedKey PLACEHOLDER_KEY = new NamespacedKey("kubecraft", "forge_placeholder");

    private final KubeCraftPlugin plugin;
    private final Map<UUID, ForgeHolder> open = new HashMap<>();

    public HaloForge(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onBlockInteract(CustomBlockInteractEvent event) {
        // 只有右键才打开界面，左键放行给客户端挖掘。
        if (event.action() != CustomBlockInteractEvent.Action.RIGHT_CLICK) {
            return;
        }
        if (event.customBlock() == null || !event.customBlock().id().equals(Key.of(BLOCK_ID))) {
            return;
        }
        event.setCancelled(true);
        open(event.getPlayer());
    }

    private void open(Player player) {
        ForgeHolder holder = new ForgeHolder();
        Inventory inventory = Bukkit.createInventory(holder, SIZE, Component.text("光环锻造台"));
        holder.inventory = inventory;
        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler);
        }
        inventory.setItem(SLOT_TEMPLATE, placeholder(SLOT_TEMPLATE));
        inventory.setItem(SLOT_BASE, placeholder(SLOT_BASE));
        inventory.setItem(SLOT_ADDITION, placeholder(SLOT_ADDITION));
        inventory.setItem(SLOT_ARROW, arrow());
        inventory.setItem(SLOT_RESULT, placeholder(SLOT_RESULT));
        this.open.put(player.getUniqueId(), holder);
        player.openInventory(inventory);
    }

    private ItemStack pane(Material material, String name) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack arrow() {
        ItemStack stack = new ItemStack(Material.ARROW);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("→"));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack placeholder(int slot) {
        String label;
        String hint;
        switch (slot) {
            case SLOT_TEMPLATE -> {
                label = "§7模板槽";
                hint = "§8放入光环升级模板";
            }
            case SLOT_BASE -> {
                label = "§7基础槽";
                hint = "§8放入下界合金头盔";
            }
            case SLOT_ADDITION -> {
                label = "§7附加槽";
                hint = "§8放入不稳定络合物";
            }
            default -> {
                label = "§7结果";
                hint = "§8放入正确材料后显示";
            }
        }
        ItemStack stack = pane(Material.LIGHT_GRAY_STAINED_GLASS_PANE, label);
        ItemMeta meta = stack.getItemMeta();
        meta.lore(List.of(Component.text(hint)));
        meta.getPersistentDataContainer().set(PLACEHOLDER_KEY, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    private boolean isPlaceholder(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer().has(PLACEHOLDER_KEY, PersistentDataType.BYTE);
    }

    private boolean isEmptySlot(ItemStack stack) {
        return stack == null || stack.getType().isAir() || isPlaceholder(stack);
    }

    private boolean isInput(int slot) {
        return slot == SLOT_TEMPLATE || slot == SLOT_BASE || slot == SLOT_ADDITION;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ForgeHolder holder)) {
            return;
        }
        if (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            // Shift-click: never let the client dump items into decorative slots.
            event.setCancelled(true);
            Inventory clicked = event.getClickedInventory();
            if (clicked != null && !(clicked.getHolder() instanceof ForgeHolder)
                    && event.getWhoClicked() instanceof Player player) {
                // Cancel happened first, so mutate the real inventory instead of the event:
                // setting the event's current item on a cancelled event may be ignored and duplicate items.
                int slot = event.getSlot();
                ItemStack moving = clicked.getItem(slot);
                if (moving != null && !moving.getType().isAir()) {
                    int target = targetSlot(moving);
                    if (target < 0) {
                        player.sendActionBar(Component.text("这个物品不能放进光环锻造台"));
                    } else if (!isEmptySlot(holder.inventory.getItem(target))) {
                        player.sendActionBar(Component.text("对应槽位已经被占用"));
                    } else {
                        holder.inventory.setItem(target, moving.asQuantity(1));
                        int left = moving.getAmount() - 1;
                        clicked.setItem(slot, left <= 0 ? null : moving.asQuantity(left));
                    }
                }
            }
            refresh(holder);
            return;
        }
        int slot = event.getRawSlot();
        if (slot == SLOT_RESULT) {
            event.setCancelled(true);
            if (holder.recipe != null && event.getWhoClicked() instanceof Player player) {
                craft(player, holder);
            }
            return;
        }
        if (slot >= 0 && slot < SIZE && !isInput(slot)) {
            event.setCancelled(true);
            return;
        }
        if (isInput(slot) && isPlaceholder(event.getInventory().getItem(slot))) {
            event.getInventory().setItem(slot, null);
        }
        Bukkit.getScheduler().runTask(this.plugin, () -> refresh(holder));
    }

    private int targetSlot(ItemStack stack) {
        for (CustomRecipe recipe : this.plugin.registry().recipes()) {
            if (!"smithing_transform".equals(recipe.type())) {
                continue;
            }
            if (matches(stack, recipe.template())) {
                return SLOT_TEMPLATE;
            }
            if (matches(stack, recipe.base())) {
                return SLOT_BASE;
            }
            if (matches(stack, recipe.addition())) {
                return SLOT_ADDITION;
            }
        }
        return -1;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof ForgeHolder holder)) {
            return;
        }
        for (int slot : event.getRawSlots()) {
            if (slot < SIZE && !isInput(slot)) {
                event.setCancelled(true);
                return;
            }
        }
        for (int slot : event.getRawSlots()) {
            if (isInput(slot) && isPlaceholder(event.getInventory().getItem(slot))) {
                event.getInventory().setItem(slot, null);
            }
        }
        Bukkit.getScheduler().runTask(this.plugin, () -> refresh(holder));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ForgeHolder holder)) {
            return;
        }
        this.open.remove(event.getPlayer().getUniqueId());
        for (int slot : new int[]{SLOT_TEMPLATE, SLOT_BASE, SLOT_ADDITION}) {
            ItemStack stack = holder.inventory.getItem(slot);
            if (stack != null && !stack.getType().isAir() && !isPlaceholder(stack)) {
                var leftovers = event.getPlayer().getInventory().addItem(stack);
                for (ItemStack leftover : leftovers.values()) {
                    event.getPlayer().getWorld().dropItemNaturally(event.getPlayer().getLocation(), leftover);
                }
                holder.inventory.setItem(slot, null);
            }
        }
    }

    private void refresh(ForgeHolder holder) {
        ItemStack template = holder.inventory.getItem(SLOT_TEMPLATE);
        ItemStack base = holder.inventory.getItem(SLOT_BASE);
        ItemStack addition = holder.inventory.getItem(SLOT_ADDITION);
        holder.recipe = null;

        if (isPlaceholder(template)) {
            template = null;
        }
        if (isPlaceholder(base)) {
            base = null;
        }
        if (isPlaceholder(addition)) {
            addition = null;
        }
        if (isEmptySlot(holder.inventory.getItem(SLOT_TEMPLATE))) {
            holder.inventory.setItem(SLOT_TEMPLATE, placeholder(SLOT_TEMPLATE));
        }
        if (isEmptySlot(holder.inventory.getItem(SLOT_BASE))) {
            holder.inventory.setItem(SLOT_BASE, placeholder(SLOT_BASE));
        }
        if (isEmptySlot(holder.inventory.getItem(SLOT_ADDITION))) {
            holder.inventory.setItem(SLOT_ADDITION, placeholder(SLOT_ADDITION));
        }

        holder.inventory.setItem(SLOT_RESULT, placeholder(SLOT_RESULT));
        if (template == null || base == null || addition == null) {
            return;
        }
        for (CustomRecipe recipe : this.plugin.registry().recipes()) {
            if (!"smithing_transform".equals(recipe.type())) {
                continue;
            }
            if (matches(template, recipe.template()) && matches(base, recipe.base()) && matches(addition, recipe.addition())) {
                holder.recipe = recipe;
                try {
                    holder.inventory.setItem(SLOT_RESULT, this.plugin.createItem(recipe.resultId(), recipe.resultCount(), recipe.resultComponents()));
                } catch (ItemCreationException ignored) {
                    holder.recipe = null;
                }
                return;
            }
        }
    }

    private boolean matches(ItemStack stack, String id) {
        if (id == null || stack == null) {
            return false;
        }
        String customId = this.plugin.itemFactory().idOf(stack);
        if (id.startsWith("#")) {
            return customId != null && this.plugin.registry().hasTag(customId, id.substring(1));
        }
        if (id.startsWith("minecraft:")) {
            return customId == null && stack.getType() == Material.matchMaterial(id.substring("minecraft:".length()));
        }
        return id.equals(customId);
    }

    private void craft(Player player, ForgeHolder holder) {
        CustomRecipe recipe = holder.recipe;
        if (recipe == null) {
            return;
        }
        try {
            ItemStack result = this.plugin.createItem(recipe.resultId(), recipe.resultCount(), recipe.resultComponents());
            shrink(holder.inventory, SLOT_TEMPLATE);
            shrink(holder.inventory, SLOT_BASE);
            shrink(holder.inventory, SLOT_ADDITION);
            var leftovers = player.getInventory().addItem(result);
            for (ItemStack leftover : leftovers.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
            player.sendMessage(Component.text("锻造成功: " + recipe.resultId()));
        } catch (ItemCreationException e) {
            player.sendMessage(Component.text("锻造失败: " + e.getMessage()));
        }
        refresh(holder);
    }

    private void shrink(Inventory inventory, int slot) {
        ItemStack stack = inventory.getItem(slot);
        if (stack == null || stack.getType().isAir() || isPlaceholder(stack)) {
            return;
        }
        int left = stack.getAmount() - 1;
        inventory.setItem(slot, left <= 0 ? null : stack.asQuantity(left));
    }

    /** Marks the GUI so listeners can recognise it. */
    public static final class ForgeHolder implements InventoryHolder {
        private Inventory inventory;
        private CustomRecipe recipe;

        @Override
        public Inventory getInventory() {
            return this.inventory;
        }
    }
}