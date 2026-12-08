package net.kubecraft.script;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Event object passed to {@code EntityEvents.hurt} handlers. */
public final class HurtScriptEvent {

    public final Entity entity;
    public final double damage;
    public final double health;
    private boolean cancelled;

    public HurtScriptEvent(Entity entity, double damage) {
        this.entity = entity;
        this.damage = damage;
        this.health = entity instanceof org.bukkit.entity.Damageable damageable ? damageable.getHealth() : 0.0;
    }

    public boolean isPlayer() {
        return this.entity instanceof Player;
    }

    public void cancel() {
        this.cancelled = true;
    }

    public boolean isCancelled() {
        return this.cancelled;
    }
}