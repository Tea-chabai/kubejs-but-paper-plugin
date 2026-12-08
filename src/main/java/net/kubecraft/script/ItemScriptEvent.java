package net.kubecraft.script;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Event object passed to {@code ItemEvents.rightClicked} / {@code BlockEvents.*} handlers. */
public final class ItemScriptEvent {

    public final Player player;
    public final ItemStack item;
    public final Block block;
    public final EquipmentSlot hand;
    private boolean cancelled;

    public ItemScriptEvent(Player player, ItemStack item, Block block, EquipmentSlot hand) {
        this.player = player;
        this.item = item;
        this.block = block;
        this.hand = hand;
    }

    public void cancel() {
        this.cancelled = true;
    }

    public boolean isCancelled() {
        return this.cancelled;
    }
}