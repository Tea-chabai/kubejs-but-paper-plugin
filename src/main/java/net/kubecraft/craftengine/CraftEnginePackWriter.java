package net.kubecraft.craftengine;

import net.kubecraft.api.CustomItem;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.content.ContentRegistry;
import net.kubecraft.util.Ids;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Materialises the KubeCraft registry as a CraftEngine content pack:
 * {@code plugins/CraftEngine/resources/<pack>/configuration/...}.
 *
 * <p>CraftEngine is the component that turns these definitions into real server-side items
 * and into the Bedrock resource pack + Geyser mapping, so this file layout is the bridge
 * that makes KubeCraft items visible to Bedrock players.</p>
 */
public final class CraftEnginePackWriter {

    private final Logger logger;
    private final File contentDir;
    private final File packDir;
    private final String defaultNamespace;
    private final String packName;

    public CraftEnginePackWriter(Logger logger, File contentDir, File packDir, String defaultNamespace, String packName) {
        this.logger = logger;
        this.contentDir = contentDir;
        this.packDir = packDir;
        this.defaultNamespace = defaultNamespace;
        this.packName = packName;
    }

    public WriteResult write(ContentRegistry registry) throws IOException {
        WriteResult[] generated = new WriteResult[1];
        boolean changed = GeneratedPack.publish(this.packDir.toPath(), this.logger, stage ->
                generated[0] = new CraftEnginePackWriter(this.logger, this.contentDir, stage.toFile(),
                        this.defaultNamespace, this.packName).generate(registry));
        WriteResult result = generated[0];
        return new WriteResult(result.items(), result.recipes(), result.generatedTextures(), result.rawAssets(), changed);
    }

    private WriteResult generate(ContentRegistry registry) throws IOException {
        File itemsDir = new File(this.packDir, "configuration/items");
        File recipesDir = new File(this.packDir, "configuration/recipes");
        ensureDir(itemsDir);
        ensureDir(recipesDir);
        writePackMeta();
        int rawAssets = syncResourcePack();
        writeForgeBlock();

        Map<String, Object> items = new LinkedHashMap<>();
        List<String> generatedTextures = new ArrayList<>();
        for (CustomItem item : registry.items()) {
            items.put(item.id(), this.toCraftEngineItem(item, generatedTextures));
        }
        if (!items.isEmpty()) {
            writeYaml(new File(itemsDir, "kubecraft.yml"), Map.of("items", items));
        }

        Map<String, Object> recipes = new LinkedHashMap<>();
        for (CustomRecipe recipe : registry.recipes()) {
            if (recipe.uiOnly()) {
                continue;
            }
            recipes.put(recipe.id(), this.toCraftEngineRecipe(recipe));
        }
        if (!recipes.isEmpty()) {
            writeYaml(new File(recipesDir, "kubecraft.yml"), Map.of("recipes", recipes));
        }

        return new WriteResult(items.size(), recipes.size(), generatedTextures, rawAssets, false);
    }

    /**
     * Mirrors {@code content/resourcepack/} into the generated CraftEngine pack. This is how
     * Blockbench made item model definitions ({@code assets/<ns>/items/*.json}), custom 3D
     * models and their textures reach CraftEngine without being re-created by hand.
     */
    private int syncResourcePack() throws IOException {
        File source = new File(this.contentDir, "resourcepack");
        File target = new File(this.packDir, "resourcepack");
        if (!source.isDirectory()) {
            return 0;
        }
        final int[] copied = {0};
        Files.walkFileTree(source.toPath(), new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(java.nio.file.Path file, java.nio.file.attribute.BasicFileAttributes attrs) throws IOException {
                if (!attrs.isRegularFile()) {
                    throw new IOException("Resource pack assets must be regular files: " + file);
                }
                java.nio.file.Path relative = source.toPath().relativize(file);
                File destination = new File(target, relative.toString());
                ensureDir(destination.getParentFile());
                Files.copy(file, destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
                copied[0]++;
                return FileVisitResult.CONTINUE;
            }
        });
        this.logger.info("Synced " + copied[0] + " raw resource pack files from content/resourcepack");
        return copied[0];
    }

    private Map<String, Object> toCraftEngineItem(CustomItem item, List<String> generatedTextures) throws IOException {
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("material", item.material());

        String textureKey = this.materialiseTexture(item, generatedTextures);
        if (textureKey != null) {
            section.put("texture", textureKey);
        }
        if (item.itemModel() != null && !item.itemModel().isBlank()) {
            section.put("item_model", item.itemModel());
        }
        if (item.customModelData() != null) {
            section.put("custom_model_data", item.customModelData());
        }

        Map<String, Object> data = new LinkedHashMap<>();
        if (item.displayName() != null && !item.displayName().isBlank()) {
            data.put("item_name", item.displayName());
        }
        if (!item.lore().isEmpty()) {
            data.put("lore", new ArrayList<>(item.lore()));
        }
        if (item.maxStackSize() != null) {
            data.put("max_stack_size", item.maxStackSize());
        }
        if (item.unbreakable()) {
            data.put("unbreakable", true);
        }
        if (item.glint()) {
            data.put("enchantment_glint_override", true);
        }
        if (!item.enchantments().isEmpty()) {
            data.put("enchantments", new LinkedHashMap<>(item.enchantments()));
        }
        data.putAll(item.components());
        if (!data.isEmpty()) {
            section.put("data", data);
        }

        Map<String, Object> settings = new LinkedHashMap<>();
        if (!item.tags().isEmpty()) {
            settings.put("tags", new ArrayList<>(item.tags()));
        }
        if (item.fuelTime() != null) {
            settings.put("fuel_time", item.fuelTime());
        }
        if (!settings.isEmpty()) {
            section.put("settings", settings);
        }

        section.putAll(item.craftEngineExtra());
        return section;
    }

    private Map<String, Object> toCraftEngineRecipe(CustomRecipe recipe) {
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("type", recipe.type());
        if (recipe.category() != null) {
            section.put("category", recipe.category());
        }
        if (recipe.group() != null) {
            section.put("group", recipe.group());
        }
        if (!recipe.pattern().isEmpty()) {
            section.put("pattern", new ArrayList<>(recipe.pattern()));
        }
        if (!recipe.ingredients().isEmpty()) {
            Map<String, Object> ingredients = new LinkedHashMap<>();
            for (Map.Entry<Character, String> entry : recipe.ingredients().entrySet()) {
                ingredients.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            section.put("ingredients", ingredients);
        }
        if (!recipe.shapelessIngredients().isEmpty()) {
            section.put("ingredients", new ArrayList<>(recipe.shapelessIngredients()));
        }
        if (recipe.ingredient() != null) {
            section.put("ingredient", recipe.ingredient());
        }
        if (recipe.base() != null) {
            section.put("base", recipe.base());
        }
        if (recipe.addition() != null) {
            section.put("addition", recipe.addition());
        }
        if (recipe.template() != null) {
            section.put("template_type", recipe.template());
        }
        if (recipe.experience() != null) {
            section.put("experience", recipe.experience());
        }
        if (recipe.time() != null) {
            section.put("time", recipe.time());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", recipe.resultId());
        result.put("count", recipe.resultCount());
        section.put("result", result);
        return section;
    }

    /**
     * Ensures the texture exists inside the pack and returns the texture key CraftEngine
     * should reference, e.g. {@code kubecraft:item/ruby}. A bare name is treated as
     * {@code <namespace>:item/<name>}; a namespaced value is used as a full texture path
     * ({@code archive_halo:item/alice} -> {@code assets/archive_halo/textures/item/alice.png}).
     * A placeholder is generated when the content folder has no matching PNG.
     */
    private String materialiseTexture(CustomItem item, List<String> generatedTextures) throws IOException {
        String namespace = Ids.namespace(item.id());
        String path;
        boolean explicitNamespace = false;
        String raw = item.texture();
        if (raw == null || raw.isBlank()) {
            path = Ids.path(item.id());
        } else {
            String cleaned = raw.trim();
            if (cleaned.toLowerCase().endsWith(".png")) {
                cleaned = cleaned.substring(0, cleaned.length() - 4);
            }
            if (cleaned.contains(":")) {
                namespace = Ids.namespace(cleaned);
                path = Ids.path(cleaned);
                explicitNamespace = true;
            } else {
                path = cleaned.startsWith("item/") ? cleaned.substring("item/".length()) : cleaned;
            }
        }
        // Bare names live under textures/item/, full keys are used verbatim under textures/.
        if (!namespace.matches("[a-z0-9_-][a-z0-9_.-]*")
                || !path.matches("[a-z0-9_./-]+")
                || java.util.Arrays.stream(path.split("/", -1)).anyMatch(p -> p.isEmpty() || p.equals(".") || p.equals(".."))) {
            throw new IOException("Invalid texture key for " + item.id());
        }
        String relative = explicitNamespace ? path : "item/" + path;
        String keyPath = explicitNamespace ? path : "item/" + path;
        File target = new File(this.packDir, "resourcepack/assets/" + namespace + "/textures/" + relative + ".png");
        File source = new File(this.contentDir, "textures/" + relative + ".png");
        if (!source.isFile()) {
            File fallback = new File(this.contentDir, "textures/" + path + ".png");
            if (fallback.isFile()) {
                source = fallback;
            }
        }
        if (source.isFile()) {
            ensureDir(target.getParentFile());
            try (InputStream in = Files.newInputStream(source.toPath())) {
                Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } else {
            if (target.isFile()) {
                // Keep an already generated placeholder stable between reloads.
                return namespace + ":" + keyPath;
            }
            TextureGenerator.writePlaceholder(target, item.id());
            generatedTextures.add(namespace + ":" + keyPath);
        }
        return namespace + ":" + keyPath;
    }

    /** The halo forge: a real CraftEngine block wearing the vanilla smithing table model for now. */
    private void writeForgeBlock() throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("item_name", "<!i><gold>光环锻造台");
        data.put("lore", List.of("<gray><i>模板 + 装备 + 不稳定络合物"));

        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("overrides", Map.of("hardness", 2.5, "resistance", 6.0));

        Map<String, Object> state = new LinkedHashMap<>();
        state.put("auto_state", "solid");
        state.put("model", Map.of("path", "minecraft:block/smithing_table"));

        Map<String, Object> block = new LinkedHashMap<>();
        block.put("loot", Map.of("template", "default:loot_table/self"));
        block.put("settings", settings);
        block.put("state", state);

        Map<String, Object> behavior = new LinkedHashMap<>();
        behavior.put("type", "block_item");
        behavior.put("block", block);

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("data", data);
        item.put("model", "minecraft:block/smithing_table");
        item.put("behavior", behavior);

        Map<String, Object> recipe = new LinkedHashMap<>();
        recipe.put("type", "shaped");
        recipe.put("pattern", List.of("MM", "PP", "PP"));
        recipe.put("ingredients", Map.of("M", "kubecraft:mystery_fragment", "P", "#minecraft:planks"));
        recipe.put("result", Map.of("id", HaloForge.BLOCK_ID, "count", 1));

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("items", Map.of(HaloForge.BLOCK_ID, item));
        root.put("recipes", Map.of(HaloForge.BLOCK_ID, recipe));
        File file = new File(this.packDir, "configuration/blocks/halo_forge.yml");
        writeYaml(file, root);
    }

    private void writePackMeta() throws IOException {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("name", this.packName);
        meta.put("version", "1.0");
        meta.put("description", "Generated by KubeCraft");
        meta.put("namespace", this.defaultNamespace);
        meta.put("author", "KubeCraft");
        writeYaml(new File(this.packDir, "pack.yml"), meta);
    }

    private void writeYaml(File file, Map<String, Object> root) throws IOException {
        ensureDir(file.getParentFile());
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().indent(2);
        yaml.options().width(4096);
        for (Map.Entry<String, Object> entry : root.entrySet()) {
            yaml.set(entry.getKey(), entry.getValue());
        }
        yaml.save(file);
        this.logger.fine("wrote " + file.getAbsolutePath());
    }

    private static void ensureDir(File dir) throws IOException {
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create directory " + dir);
        }
    }

    /** What one pack generation produced. */
    public static final class WriteResult {
        private final int items;
        private final int recipes;
        private final List<String> generatedTextures;
        private final int rawAssets;
        private final boolean changed;

        WriteResult(int items, int recipes, List<String> generatedTextures, int rawAssets, boolean changed) {
            this.items = items;
            this.recipes = recipes;
            this.generatedTextures = List.copyOf(generatedTextures);
            this.rawAssets = rawAssets;
            this.changed = changed;
        }

        public boolean changed() {
            return this.changed;
        }

        public int items() {
            return this.items;
        }

        public int recipes() {
            return this.recipes;
        }

        public List<String> generatedTextures() {
            return this.generatedTextures;
        }

        public int rawAssets() {
            return this.rawAssets;
        }
    }
}