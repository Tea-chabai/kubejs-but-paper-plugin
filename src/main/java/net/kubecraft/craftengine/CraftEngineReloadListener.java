package net.kubecraft.craftengine;

import net.kubecraft.KubeCraftPlugin;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Keeps KubeCraft's view of CraftEngine items in sync after every CraftEngine reload. */
public final class CraftEngineReloadListener implements Listener {

    private final KubeCraftPlugin plugin;

    public CraftEngineReloadListener(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onCraftEngineReload(CraftEngineReloadEvent event) {
        this.plugin.onPlatformReloaded(event.isFirstReload());
    }
}