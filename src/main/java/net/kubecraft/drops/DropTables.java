package net.kubecraft.drops;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.platform.ItemCreationException;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Extra loot drops from {@code content/drops.yml}, additive on top of vanilla drops.
 * Works for both Java and Bedrock players because it runs entirely server-side.
 */
public final class DropTables implements Listener {

    public record Drop(String itemId, int count, double chance) {
    }

    private final KubeCraftPlugin plugin;
    private final Map<String, List<Drop>> blocks = new HashMap<>();
    private final Map<String, List<Drop>> entities = new HashMap<>();
    private final Map<String, List<Drop>> replaceBlocks = new HashMap<>();
    private final Map<String, List<Drop>> replaceEntities = new HashMap<>();

    public DropTables(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload(File contentDir) {
        this.blocks.clear();
        this.entities.clear();
        this.replaceBlocks.clear();
        this.replaceEntities.clear();
        File file = new File(contentDir, "drops.yml");
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        parse(yaml.getConfigurationSection("blocks"), this.blocks);
        parse(yaml.getConfigurationSection("entities"), this.entities);
        ConfigurationSection replace = yaml.getConfigurationSection("replace");
        if (replace != null) {
            parse(replace.getConfigurationSection("blocks"), this.replaceBlocks);
            parse(replace.getConfigurationSection("entities"), this.replaceEntities);
        }
        this.plugin.getLogger().info("Loaded drops: " + this.blocks.size() + " blocks, " + this.entities.size()
                + " entities; replacing " + this.replaceBlocks.size() + " block tables, "
                + this.replaceEntities.size() + " entity tables");
    }

    private void parse(ConfigurationSection root, Map<String, List<Drop>> target) {
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            List<Drop> drops = new ArrayList<>();
            for (Map<?, ?> raw : root.getMapList(key)) {
                Object item = raw.get("item");
                if (item == null) {
                    continue;
                }
                int count = raw.get("count") instanceof Number n ? Math.max(1, n.intValue()) : 1;
                double chance = raw.get("chance") instanceof Number n ? Math.max(0.0, Math.min(1.0, n.doubleValue())) : 1.0;
                drops.add(new Drop(String.valueOf(item), count, chance));
            }
            if (!drops.isEmpty()) {
                target.put(key.toLowerCase(), drops);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        String id = event.getBlock().getType().getKey().toString();
        List<Drop> replacement = this.replaceBlocks.get(id);
        if (replacement != null) {
            event.setDropItems(false);
            this.drop(event.getBlock().getLocation().add(0.5, 0.5, 0.5), replacement);
            return;
        }
        List<Drop> drops = this.blocks.get(id);
        if (drops != null) {
            this.drop(event.getBlock().getLocation().add(0.5, 0.5, 0.5), drops);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        Entity entity = event.getEntity();
        String id = entity.getType().getKey().toString();
        List<Drop> replacement = this.replaceEntities.get(id);
        if (replacement != null) {
            event.getDrops().clear();
            this.drop(entity.getLocation(), replacement);
            return;
        }
        List<Drop> drops = this.entities.get(id);
        if (drops != null) {
            this.drop(entity.getLocation(), drops);
        }
    }

    private void drop(Location location, List<Drop> drops) {
        for (Drop drop : drops) {
            if (drop.chance() < 1.0 && ThreadLocalRandom.current().nextDouble() > drop.chance()) {
                continue;
            }
            try {
                ItemStack stack = this.plugin.createItem(drop.itemId(), drop.count());
                location.getWorld().dropItemNaturally(location, stack);
            } catch (ItemCreationException e) {
                this.plugin.getLogger().warning("Drop failed for " + drop.itemId() + ": " + e.getMessage());
            }
        }
    }

    public Map<String, List<Drop>> blocks() {
        return Map.copyOf(this.blocks);
    }

    public Map<String, List<Drop>> entities() {
        return Map.copyOf(this.entities);
    }

    public Map<String, List<Drop>> replaceBlocks() {
        return Map.copyOf(this.replaceBlocks);
    }

    public Map<String, List<Drop>> replaceEntities() {
        return Map.copyOf(this.replaceEntities);
    }

    /** Used by the selftest: every configured drop item must resolve. */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        for (List<Drop> list : this.blocks.values()) {
            errors.addAll(validate(list));
        }
        for (List<Drop> list : this.entities.values()) {
            errors.addAll(validate(list));
        }
        for (List<Drop> list : this.replaceBlocks.values()) {
            errors.addAll(validate(list));
        }
        for (List<Drop> list : this.replaceEntities.values()) {
            errors.addAll(validate(list));
        }
        return errors;
    }

    private List<String> validate(List<Drop> drops) {
        List<String> errors = new ArrayList<>();
        for (Drop drop : drops) {
            try {
                this.plugin.createItem(drop.itemId(), 1);
            } catch (ItemCreationException e) {
                errors.add(drop.itemId() + ": " + e.getMessage());
            }
        }
        return errors;
    }
}