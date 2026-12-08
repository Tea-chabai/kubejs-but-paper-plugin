package net.kubecraft.script;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Generic event object handed to script handlers. Scripts read the fields that are
 * relevant for the event they subscribed to (e.g. {@code event.block} for block events).
 */
public final class ScriptEvent {

    public Entity entity;
    public Player player;
    public Block block;
    public ItemStack item;
    public String message;
    public double amount;
    /** Pre-computed display strings: Bukkit's Craft* classes are package-private, so Rhino cannot
     *  always reach interface methods such as getType() on them. */
    public String entityType;
    public String blockType;
    public String itemType;
    private boolean cancelled;

    public ScriptEvent() {
    }

    public ScriptEvent withEntity(Entity entity) {
        this.entity = entity;
        if (entity != null) {
            this.entityType = entity.getType().getKey().toString();
        }
        if (entity instanceof Player p) {
            this.player = p;
        }
        return this;
    }

    public ScriptEvent withPlayer(Player player) {
        this.player = player;
        this.entity = player;
        this.entityType = "minecraft:player";
        return this;
    }

    public ScriptEvent withBlock(Block block) {
        this.block = block;
        if (block != null) {
            this.blockType = block.getType().getKey().toString();
        }
        return this;
    }

    public ScriptEvent withItem(ItemStack item) {
        this.item = item;
        if (item != null) {
            this.itemType = item.getType().getKey().toString();
        }
        return this;
    }

    public ScriptEvent withMessage(String message) {
        this.message = message;
        return this;
    }

    public ScriptEvent withAmount(double amount) {
        this.amount = amount;
        return this;
    }

    public void cancel() {
        this.cancelled = true;
    }

    public boolean isCancelled() {
        return this.cancelled;
    }
}