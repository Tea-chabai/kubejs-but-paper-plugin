package net.kubecraft;

import net.kubecraft.api.CustomItem;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.api.KubeCraftAPI;
import net.kubecraft.api.KubeCraftReloadEvent;
import net.kubecraft.command.KubeCraftCommand;
import net.kubecraft.content.ContentLoader;
import net.kubecraft.content.ContentRegistry;
import net.kubecraft.craftengine.CraftEngineBridge;
import net.kubecraft.craftengine.CraftEngineItemFactory;
import net.kubecraft.craftengine.CraftEnginePackWriter;
import net.kubecraft.craftengine.CraftEngineReloadListener;
import net.kubecraft.platform.ItemCreationException;
import net.kubecraft.platform.ItemFactory;
import net.kubecraft.platform.VanillaItemFactory;
import net.kubecraft.recipe.VanillaRecipeRegistrar;
import net.kubecraft.script.ScriptHost;
import net.kubecraft.script.ScriptListener;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/**
 * KubeCraft: KubeJS-style custom item and recipe registration for Paper servers,
 * bridged into CraftEngine so Bedrock clients receive the same content through Geyser.
 */
public final class KubeCraftPlugin extends JavaPlugin {

    private static KubeCraftPlugin instance;

    private String defaultNamespace = "kubecraft";
    private String packId = "kubecraft";
    private boolean packChanged;
    private ContentRegistry registry = new ContentRegistry();
    private ItemFactory itemFactory;
    private CraftEngineBridge craftEngine;
    private VanillaRecipeRegistrar vanillaRecipes;
    private ScriptHost scriptHost;
    private final net.kubecraft.craft.CraftingService craftingService = new net.kubecraft.craft.CraftingService(this);
    private final net.kubecraft.drops.DropTables dropTables = new net.kubecraft.drops.DropTables(this);
    private final AtomicBoolean reloading = new AtomicBoolean(false);
    private volatile boolean platformItemsReady;
    private final List<String> lastErrors = new ArrayList<>();

    public static KubeCraftPlugin get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        migrateLegacyDataFolder();
        this.defaultNamespace = getConfig().getString("namespace", "kubecraft");
        this.packId = getConfig().getString("craftengine.pack-name", "kubecraft");

        File contentDirectory = getContentDirectory();
        if (!contentDirectory.isDirectory() && !contentDirectory.mkdirs()) {
            getLogger().severe("Cannot create content directory " + contentDirectory.getAbsolutePath());
        }
        copyExamples();

        setupPlatform();
        KubeCraftAPI.init(this);
        registerCommand();

        boolean loaded = reloadContent("startup", false);

        if (getConfig().getBoolean("advancements.install", true)) {
            new net.kubecraft.advancement.AdvancementPackInstaller(this).install();
        }

        this.scriptHost = new ScriptHost(this);
        copyScriptExamples();
        this.scriptHost.reload();
        Bukkit.getPluginManager().registerEvents(new ScriptListener(this.scriptHost), this);
        Bukkit.getPluginManager().registerEvents(this.dropTables, this);
        if (this.craftEngine != null) {
            try {
                Bukkit.getPluginManager().registerEvents(new net.kubecraft.craftengine.HaloForge(this), this);
            } catch (Throwable t) {
                getLogger().log(Level.WARNING, "Could not register the halo forge", t);
            }
        }
        this.scriptHost.dispatch("server.loaded", null, null);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!this.scriptHost.hasHandlers("player.tick")) {
                return;
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                this.scriptHost.dispatch("player.tick", null, online);
            }
        }, 1L, 1L);

        if (loaded && this.craftEngine != null && getConfig().getBoolean("craftengine.auto-reload", true)) {
            long delay = getConfig().getLong("craftengine.reload-delay-ticks", 40L);
            scheduleStartupReload(delay);
        }
        getLogger().info("KubeJS enabled: " + this.registry.itemCount() + " items, "
                + this.registry.recipeCount() + " recipes, platform=" + this.itemFactory.platformName());
    }

    /**
     * Older builds stored everything under plugins/KubeCraft. Copy it to plugins/KubeJS
     * once so existing content, scripts and configs survive the rename.
     */
    private void migrateLegacyDataFolder() {
        File current = getDataFolder();
        File legacy = new File(current.getParentFile(), "KubeCraft");
        if (!legacy.isDirectory()) {
            return;
        }
        try {
            java.nio.file.Path source = legacy.toPath();
            java.nio.file.Path target = current.toPath();
            try (var paths = java.nio.file.Files.walk(source)) {
                paths.forEach(path -> {
                    try {
                        java.nio.file.Path destination = target.resolve(source.relativize(path).toString());
                        if (java.nio.file.Files.isDirectory(path)) {
                            java.nio.file.Files.createDirectories(destination);
                        } else if (!java.nio.file.Files.exists(destination)) {
                            java.nio.file.Files.createDirectories(destination.getParent());
                            java.nio.file.Files.copy(path, destination);
                        }
                    } catch (java.io.IOException e) {
                        getLogger().warning("Could not migrate " + path + ": " + e.getMessage());
                    }
                });
            }
            deleteRecursively(legacy);
            getLogger().info("Migrated legacy data folder KubeCraft -> KubeJS");
        } catch (java.io.IOException e) {
            getLogger().warning("Legacy data folder migration failed: " + e.getMessage());
        }
    }

    private void deleteRecursively(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        if (!file.delete()) {
            getLogger().warning("Could not delete " + file.getAbsolutePath());
        }
    }

    @Override
    public void onDisable() {
        if (this.vanillaRecipes != null) {
            this.vanillaRecipes.unregisterAll();
        }
        getLogger().info("KubeCraft disabled");
    }

    private void setupPlatform() {
        boolean craftEngineEnabled = getConfig().getBoolean("craftengine.enabled", true);
        if (craftEngineEnabled && CraftEngineBridge.installed()) {
            try {
                this.itemFactory = new CraftEngineItemFactory();
                this.craftEngine = new CraftEngineBridge(this, this.packId, this.defaultNamespace);
                Bukkit.getPluginManager().registerEvents(new CraftEngineReloadListener(this), this);
                getLogger().info("CraftEngine detected: items and Bedrock resource pack are generated through it.");
                return;
            } catch (Throwable t) {
                getLogger().log(Level.WARNING, "CraftEngine API not usable, falling back to vanilla items", t);
            }
        }
        this.itemFactory = new VanillaItemFactory(this);
        this.vanillaRecipes = new VanillaRecipeRegistrar(this);
        if (craftEngineEnabled) {
            getLogger().warning("CraftEngine not installed: items fall back to plain Bukkit stacks and Bedrock clients will not get them.");
        }
    }

    private void registerCommand() {
        KubeCraftCommand executor = new KubeCraftCommand(this);
        var command = getCommand("kubecraft");
        if (command != null) {
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
    }

    /**
     * CraftEngine usually reloads once on its own during startup. If that reload already
     * picked up our pack we skip the extra reload, otherwise we ask for one.
     */
    private void scheduleStartupReload(long delayTicks) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!isEnabled()) {
                return;
            }
            if (!this.packChanged && allItemsRegistered()) {
                this.platformItemsReady = true;
                getLogger().info("CraftEngine already serves all KubeCraft items; skipping the startup reload");
                return;
            }
            this.craftEngine.requestReload("startup");
        }, Math.max(1L, delayTicks));
    }

    private boolean allItemsRegistered() {
        for (String id : this.registry.itemIds()) {
            if (!this.itemFactory.isRegistered(id)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Reloads the content folder, regenerates the CraftEngine pack and (optionally) asks
     * CraftEngine to reload. Returns {@code true} when every definition loaded without errors.
     */
    public boolean reloadContent(String reason, boolean requestPlatformReload) {
        if (!this.reloading.compareAndSet(false, true)) {
            getLogger().warning("Reload already in progress, ignoring request (" + reason + ")");
            return false;
        }
        try {
            ContentLoader loader = new ContentLoader(getLogger(), getContentDirectory(), this.defaultNamespace);
            ContentLoader.LoadReport report = loader.load();
            int previousItemCount = this.registry.itemCount();
            this.lastErrors.clear();
            this.lastErrors.addAll(report.errors());
            for (String error : report.errors()) {
                getLogger().warning("[content] " + error);
            }
            if (!this.lastErrors.isEmpty()) {
                return false;
            }
            CraftEnginePackWriter.WriteResult published = null;
            if (this.craftEngine != null) {
                try {
                    published = this.craftEngine.generate(report.registry());
                } catch (IOException e) {
                    getLogger().log(Level.SEVERE, "Could not publish CraftEngine pack; keeping active content", e);
                    this.lastErrors.add("pack: " + e.getMessage());
                    return false;
                }
            }
            this.registry = report.registry();
            this.platformItemsReady = false;
            this.dropTables.reload(getContentDirectory());
            applyRecipeRemovals();

            if (this.craftEngine != null) {
                this.packChanged = published.changed();
                getLogger().info((this.packChanged ? "Published" : "Unchanged") + " CraftEngine pack '" + this.packId
                        + "': " + published.items() + " items, " + published.recipes() + " recipes");
                if (requestPlatformReload) {
                    this.craftEngine.requestReload(reason);
                    if (this.registry.itemCount() > previousItemCount
                            && Bukkit.getPluginManager().getPlugin("Geyser-Spigot") != null) {
                        getLogger().warning("New items were added: Bedrock clients only receive them after a server restart, "
                                + "because the Geyser extension reads craftengine.cedata at startup.");
                    }
                }
            } else if (this.vanillaRecipes != null) {
                int registered = this.vanillaRecipes.register(this.registry, this.itemFactory);
                getLogger().info("Registered " + registered + " Bukkit recipes (vanilla fallback)");
                this.platformItemsReady = true;
            }

            Bukkit.getPluginManager().callEvent(new KubeCraftReloadEvent(reason, this.registry.itemCount(),
                    this.registry.recipeCount(), report.errors().isEmpty()));
            return report.errors().isEmpty();
        } finally {
            this.reloading.set(false);
        }
    }

    /** Called by the CraftEngine reload listener once CraftEngine finished loading packs. */
    public void onPlatformReloaded(boolean firstReload) {
        int missing = 0;
        for (String id : this.registry.itemIds()) {
            if (!this.itemFactory.isRegistered(id)) {
                missing++;
                getLogger().warning("CraftEngine did not load item " + id);
            }
        }
        this.platformItemsReady = missing == 0;
        getLogger().info("CraftEngine reload finished (" + (firstReload ? "first" : "later") + "): "
                + (this.registry.itemCount() - missing) + "/" + this.registry.itemCount() + " KubeCraft items available");
    }

    public ItemStack createItem(String id, int amount, Map<String, Object> components) throws ItemCreationException {
        ItemStack stack = createItem(id, amount);
        if (components == null || components.isEmpty()) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        boolean changed = false;
        if (components.containsKey("unbreakable")) {
            meta.setUnbreakable(true);
            changed = true;
        }
        if (changed) {
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createItem(String id, int amount) throws ItemCreationException {
        CustomItem definition = this.registry.item(id)
                .orElseThrow(() -> new ItemCreationException("未知物品: " + id));
        return this.itemFactory.create(definition, amount);
    }

    public boolean giveItem(Player player, String id, int amount) throws ItemCreationException {
        ItemStack stack = net.kubecraft.util.Placeholders.apply(createItem(id, amount), player);
        var leftovers = player.getInventory().addItem(stack);
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
        return true;
    }

    public ContentRegistry registry() {
        return this.registry;
    }

    /** Applies content/remove_recipes.yml (KubeJS {@code e.remove(...)} equivalent). */
    private void applyRecipeRemovals() {
        File file = new File(getDataFolder(), "content/remove_recipes.yml");
        if (!file.isFile()) {
            return;
        }
        var yaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        int removed = net.kubecraft.recipe.RecipeRemover.removeByIds(yaml.getStringList("ids"))
                + net.kubecraft.recipe.RecipeRemover.removeByOutputs(yaml.getStringList("outputs"));
        String namespace = yaml.getString("namespace", "");
        if (!namespace.isBlank()) {
            removed += net.kubecraft.recipe.RecipeRemover.removeByNamespace(namespace);
        }
        if (removed > 0) {
            getLogger().info("Removed " + removed + " existing recipe(s)");
        }
    }

    public ItemFactory itemFactory() {
        return this.itemFactory;
    }

    public CraftEngineBridge craftEngine() {
        return this.craftEngine;
    }

    public String defaultNamespace() {
        return this.defaultNamespace;
    }

    public boolean platformItemsReady() {
        return this.platformItemsReady;
    }

    public List<String> lastErrors() {
        return List.copyOf(this.lastErrors);
    }

    public File getContentDirectory() {
        return new File(getDataFolder(), "content");
    }

    public void registerItemAtRuntime(CustomItem item) {
        this.registry.addItem(item);
        getLogger().info("Item " + item.id() + " registered at runtime; run /kubecraft reload to push it to the platform");
    }

    public void registerRecipeAtRuntime(CustomRecipe recipe) {
        this.registry.addRecipe(recipe);
        getLogger().info("Recipe " + recipe.id() + " registered at runtime; run /kubecraft reload to push it to the platform");
    }

    public ScriptHost scriptHost() {
        return this.scriptHost;
    }

    public net.kubecraft.drops.DropTables dropTables() {
        return this.dropTables;
    }

    public net.kubecraft.craft.CraftingService craftingService() {
        return this.craftingService;
    }

    /** Reloads every script file and fires the {@code server.loaded} script event. */
    public void reloadScripts() {
        if (this.scriptHost == null) {
            return;
        }
        this.scriptHost.reload();
        this.scriptHost.dispatch("server.loaded", null, null);
    }

    private void copyScriptExamples() {
        if (!getConfig().getBoolean("content.generate-examples", true)) {
            return;
        }
        File scripts = new File(getDataFolder(), "scripts");
        // Halo behaviour lives in scripts/halos/, keep one canonical copy.
        File target = new File(scripts, "halos/lifesave.js");
        if (target.isFile()) {
            return;
        }
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            return;
        }
        copyResource("scripts/halo_lifesave.js", target);
    }

    private void copyExamples() {
        if (!getConfig().getBoolean("content.generate-examples", true)) {
            return;
        }
        File items = new File(getContentDirectory(), "items");
        File recipes = new File(getContentDirectory(), "recipes");
        if (items.isDirectory() && items.listFiles() != null && items.listFiles().length > 0) {
            return;
        }
        copyResource("examples/items/example.yml", new File(items, "example.yml"));
        copyResource("examples/recipes/example.yml", new File(recipes, "example.yml"));
    }

    private void copyResource(String resource, File target) {
        try (InputStream in = getResource(resource)) {
            if (in == null) {
                getLogger().warning("Bundled example missing: " + resource);
                return;
            }
            File parent = target.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                return;
            }
            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            getLogger().log(Level.WARNING, "Could not write example " + target, e);
        }
    }
}