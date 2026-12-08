package net.kubecraft.craftengine;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.content.ContentRegistry;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.IOException;
import java.util.logging.Level;

/**
 * Knows how to hand KubeCraft content to CraftEngine: write a content pack and ask
 * CraftEngine to reload, which regenerates the Java resource pack and — when the
 * {@code generate_bedrock_pack} step is configured — the Geyser extension data.
 */
public final class CraftEngineBridge {

    private final KubeCraftPlugin plugin;
    private final File resourcesDir;
    private final CraftEnginePackWriter writer;
    private final String packId;

    public CraftEngineBridge(KubeCraftPlugin plugin, String packId, String defaultNamespace) {
        this.plugin = plugin;
        if (!packId.matches("[a-z0-9_-][a-z0-9_.-]*") || packId.endsWith(".")) {
            throw new IllegalArgumentException("craftengine.pack-name must be a plain directory name");
        }
        this.packId = packId;
        this.resourcesDir = new File(new File(plugin.getServer().getPluginsFolder(), "CraftEngine"), "resources");
        this.writer = new CraftEnginePackWriter(
                plugin.getLogger(),
                plugin.getContentDirectory(),
                new File(this.resourcesDir, packId),
                defaultNamespace,
                "KubeCraft"
        );
    }

    /** CraftEngine is installed and visible to the plugin manager. */
    public static boolean installed() {
        return Bukkit.getPluginManager().getPlugin("CraftEngine") != null;
    }

    public static boolean loaded() {
        try {
            return CraftEngineItemsHolder.isAvailable();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public String packId() {
        return this.packId;
    }

    public File packDirectory() {
        return new File(this.resourcesDir, this.packId);
    }

    public CraftEnginePackWriter.WriteResult generate(ContentRegistry registry) throws IOException {
        return this.writer.write(registry);
    }

    /** Runs {@code /ce reload all} on the main thread; the reload itself is asynchronous. */
    public void requestReload(String reason) {
        Runnable dispatch = () -> {
            if (!this.plugin.isEnabled()) {
                return;
            }
            this.plugin.getLogger().info("Asking CraftEngine to reload (" + reason + ")");
            try {
                boolean handled = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "ce reload all");
                if (!handled) {
                    this.plugin.getLogger().warning("CraftEngine command /ce is not available; items stay unloaded until CraftEngine reloads.");
                }
            } catch (RuntimeException e) {
                this.plugin.getLogger().log(Level.WARNING, "CraftEngine reload failed", e);
            }
        };
        if (Bukkit.isPrimaryThread()) {
            dispatch.run();
        } else {
            Bukkit.getScheduler().runTask(this.plugin, dispatch);
        }
    }

    /** Delayed reload used right after startup so CraftEngine finishes its own enable first. */
    public void requestReloadLater(String reason, long delayTicks) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.requestReload(reason), Math.max(1L, delayTicks));
    }

    /** Lazily isolates CraftEngine class references so the plugin also runs without it. */
    private static final class CraftEngineItemsHolder {
        private static boolean isAvailable() {
            return net.momirealms.craftengine.bukkit.api.CraftEngineItems.loadedItems() != null;
        }
    }
}