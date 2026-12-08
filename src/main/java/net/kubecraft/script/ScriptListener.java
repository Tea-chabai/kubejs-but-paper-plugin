package net.kubecraft.script;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Bridges Bukkit/CraftEngine events into the script event bus. */
public final class ScriptListener implements Listener {

    private final ScriptHost host;

    public ScriptListener(ScriptHost host) {
        this.host = host;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (event.isCancelled() || !this.host.hasHandlers("entity.hurt")) {
            return;
        }
        HurtScriptEvent payload = new HurtScriptEvent(event.getEntity(), event.getFinalDamage());
        this.host.dispatch("entity.hurt", null, payload);
        if (payload.isCancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethalPlayerDamage(EntityDamageEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Player player)
                || !this.host.hasHandlers("player.lethalDamage")) {
            return;
        }
        double damage = event.getFinalDamage();
        if (player.isDead() || !Double.isFinite(damage) || damage <= 0 || damage < player.getHealth()) {
            return;
        }
        HurtScriptEvent payload = new HurtScriptEvent(player, damage);
        this.host.dispatch("player.lethalDamage", null, payload);
        if (payload.isCancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!this.host.hasHandlers("item.rightClicked")) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) {
            return;
        }
        String id = this.host.helper().itemId(item);
        ItemScriptEvent payload = new ItemScriptEvent(event.getPlayer(), item, event.getClickedBlock(),
                event.getHand() == null ? EquipmentSlot.HAND : event.getHand());
        this.host.dispatch("item.rightClicked", id, payload);
        if (payload.isCancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!this.host.hasHandlers("block.broken")) {
            return;
        }
        ItemScriptEvent payload = new ItemScriptEvent(event.getPlayer(),
                event.getPlayer().getInventory().getItemInMainHand(), event.getBlock(), EquipmentSlot.HAND);
        this.host.dispatch("block.broken", null, payload);
        if (payload.isCancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (this.host.hasHandlers("player.joined")) {
            this.host.dispatch("player.joined", null, event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!this.host.hasHandlers("block.placed")) {
            return;
        }
        this.host.dispatch("block.placed", null, new ScriptEvent().withPlayer(event.getPlayer()).withBlock(event.getBlock()));
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBlockRightClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || !this.host.hasHandlers("block.rightClicked")) {
            return;
        }
        ScriptEvent payload = new ScriptEvent().withPlayer(event.getPlayer())
                .withBlock(event.getClickedBlock()).withItem(event.getItem());
        this.host.dispatch("block.rightClicked", null, payload);
        if (payload.isCancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onBlockLeftClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_BLOCK || !this.host.hasHandlers("block.leftClicked")) {
            return;
        }
        ScriptEvent payload = new ScriptEvent().withPlayer(event.getPlayer())
                .withBlock(event.getClickedBlock()).withItem(event.getItem());
        this.host.dispatch("block.leftClicked", null, payload);
        if (payload.isCancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCraft(CraftItemEvent event) {
        if (!this.host.hasHandlers("item.crafted") || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        this.host.dispatch("item.crafted", null,
                new ScriptEvent().withPlayer(player).withItem(event.getRecipe().getResult()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSmelt(FurnaceExtractEvent event) {
        if (!this.host.hasHandlers("item.smelted")) {
            return;
        }
        this.host.dispatch("item.smelted", null, new ScriptEvent().withPlayer(event.getPlayer())
                .withItem(new ItemStack(event.getItemType(), Math.max(1, event.getItemAmount())))
                .withAmount(event.getItemAmount()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!this.host.hasHandlers("item.pickedUp") || !(event.getEntity() instanceof Player player)) {
            return;
        }
        this.host.dispatch("item.pickedUp", null,
                new ScriptEvent().withPlayer(player).withItem(event.getItem().getItemStack()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!this.host.hasHandlers("item.dropped")) {
            return;
        }
        this.host.dispatch("item.dropped", null,
                new ScriptEvent().withPlayer(event.getPlayer()).withItem(event.getItemDrop().getItemStack()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!this.host.hasHandlers("player.death")) {
            return;
        }
        this.host.dispatch("player.death", null, new ScriptEvent().withPlayer(event.getEntity()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        if (!this.host.hasHandlers("player.respawn")) {
            return;
        }
        this.host.dispatch("player.respawn", null, new ScriptEvent().withPlayer(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!this.host.hasHandlers("player.chat")) {
            return;
        }
        this.host.dispatch("player.chat", null, new ScriptEvent().withPlayer(event.getPlayer())
                .withMessage(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                        .serialize(event.message())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        if (!this.host.hasHandlers("entity.death")) {
            return;
        }
        this.host.dispatch("entity.death", null, new ScriptEvent().withEntity(event.getEntity()));
    }
}
