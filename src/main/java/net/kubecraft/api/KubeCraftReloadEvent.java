package net.kubecraft.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Fired after KubeCraft re-read its content folder and regenerated platform data. */
public final class KubeCraftReloadEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String reason;
    private final int itemCount;
    private final int recipeCount;
    private final boolean success;

    public KubeCraftReloadEvent(String reason, int itemCount, int recipeCount, boolean success) {
        this.reason = reason;
        this.itemCount = itemCount;
        this.recipeCount = recipeCount;
        this.success = success;
    }

    public String reason() {
        return this.reason;
    }

    public int itemCount() {
        return this.itemCount;
    }

    public int recipeCount() {
        return this.recipeCount;
    }

    public boolean success() {
        return this.success;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}