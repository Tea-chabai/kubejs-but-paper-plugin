package net.kubecraft.advancement;

import net.kubecraft.KubeCraftPlugin;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.logging.Level;

/**
 * Writes the KubeCraft advancement data pack into the main world so the migrated
 * achievements (advancements) are loaded by the server. Paper has no runtime API for
 * advancements, so a data pack is the supported route.
 */
public final class AdvancementPackInstaller {

    private static final String PACK_NAME = "kubecraft_advancements";

    /** Files bundled under {@code advancements/} and copied verbatim (paths relative to that folder). */
    private static final List<String> FILES = List.of(
            "pack.mcmeta",
            "data/kubecraft/advancement/kivo.json",
            "data/kubecraft/advancement/mystery_god.json",
            "data/kubecraft/advancement/halo_template.json",
            "data/kubecraft/advancement/unbreak_template.json",
            "data/kubecraft/advancement/alice.json",
            "data/kubecraft/advancement/kei.json",
            "data/kubecraft/advancement/golden_apple.json",
            "data/kubecraft/advancement/lighting.json",
            "data/kubecraft/advancement/lighting_tick.json",
            "data/kubecraft/function/lighting.mcfunction"
    );

    private final KubeCraftPlugin plugin;

    public AdvancementPackInstaller(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    /** Installs the data pack into the world's level folder (the one holding level.dat). */
    public void install() {
        if (Bukkit.getWorlds().isEmpty()) {
            this.plugin.getLogger().warning("No worlds loaded yet; advancement pack will be written on next start");
            return;
        }
        File levelFolder = findLevelFolder(Bukkit.getWorlds().getFirst());
        File packFolder = new File(levelFolder, "datapacks/" + PACK_NAME);
        int written = 0;
        for (String file : FILES) {
            try (InputStream in = this.plugin.getResource("advancements/" + file)) {
                if (in == null) {
                    this.plugin.getLogger().warning("Bundled advancement resource missing: " + file);
                    continue;
                }
                File target = new File(packFolder, file);
                File parent = target.getParentFile();
                if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                    throw new IOException("cannot create " + parent);
                }
                Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                written++;
            } catch (IOException e) {
                this.plugin.getLogger().log(Level.WARNING, "Could not write advancement " + file, e);
            }
        }
        this.plugin.getLogger().info("Installed advancement data pack (" + written + " files) at " + packFolder.getAbsolutePath());
    }

    /**
     * On 26.x {@code World#getWorldFolder()} can point at the per-dimension folder
     * ({@code world/dimensions/minecraft/overworld}); data packs must live in the level
     * folder that owns level.dat.
     */
    private static File findLevelFolder(org.bukkit.World world) {
        File folder = world.getWorldFolder();
        for (int i = 0; i < 4 && folder != null; i++) {
            if (new File(folder, "level.dat").isFile()) {
                return folder;
            }
            folder = folder.getParentFile();
        }
        return world.getWorldFolder();
    }
}