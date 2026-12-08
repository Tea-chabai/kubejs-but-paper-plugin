package net.kubecraft.advancement;

import net.kubecraft.KubeCraftPlugin;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.logging.Level;

/**
 * Installs {@code plugins/KubeJS/content/advancements} into the world folder as a
 * data pack. Paper has no runtime advancement API, so a data pack is the supported route.
 * Nothing is bundled with the plugin: if the folder does not exist, nothing is installed.
 */
public final class AdvancementPackInstaller {

    private static final String PACK_NAME = "kubecraft_advancements";

    private final KubeCraftPlugin plugin;

    public AdvancementPackInstaller(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void install() {
        File source = new File(this.plugin.getDataFolder(), "content/advancements");
        if (!source.isDirectory()) {
            return;
        }
        if (Bukkit.getWorlds().isEmpty()) {
            this.plugin.getLogger().warning("No worlds loaded yet; advancement pack will be written on next start");
            return;
        }
        File levelFolder = findLevelFolder(Bukkit.getWorlds().getFirst());
        File packFolder = new File(levelFolder, "datapacks/" + PACK_NAME);
        int[] written = {0};
        try (var paths = Files.walk(source.toPath())) {
            paths.filter(Files::isRegularFile).forEach(path -> {
                try {
                    java.nio.file.Path relative = source.toPath().relativize(path);
                    File target = new File(packFolder, relative.toString());
                    File parent = target.getParentFile();
                    if (parent != null) {
                        parent.mkdirs();
                    }
                    Files.copy(path, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    written[0]++;
                } catch (IOException e) {
                    this.plugin.getLogger().log(Level.WARNING, "Could not write advancement " + path, e);
                }
            });
        } catch (IOException e) {
            this.plugin.getLogger().log(Level.WARNING, "Could not read the advancement folder", e);
            return;
        }
        this.plugin.getLogger().info("Installed advancement data pack (" + written[0] + " files) at " + packFolder.getAbsolutePath());
    }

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