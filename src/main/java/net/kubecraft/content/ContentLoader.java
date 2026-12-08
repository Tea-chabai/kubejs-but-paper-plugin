package net.kubecraft.content;

import net.kubecraft.api.CustomItem;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.util.Ids;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Reads {@code content/items/*.yml} and {@code content/recipes/*.yml} into a
 * {@link ContentRegistry}. Every faulty entry is reported and skipped instead of
 * aborting the whole load.
 */
public final class ContentLoader {

    private final Logger logger;
    private final File contentDir;
    private final String defaultNamespace;

    public ContentLoader(Logger logger, File contentDir, String defaultNamespace) {
        this.logger = logger;
        this.contentDir = contentDir;
        this.defaultNamespace = defaultNamespace;
    }

    public LoadReport load() {
        LoadReport report = new LoadReport();
        ContentRegistry registry = new ContentRegistry();
        loadItems(registry, report);
        loadTags(registry, report);
        loadRecipes(registry, report);
        report.setRegistry(registry);
        return report;
    }

    private void loadTags(ContentRegistry registry, LoadReport report) {
        File file = new File(this.contentDir, "tags.yml");
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = read(file, report);
        if (yaml == null) {
            return;
        }
        ConfigurationSection root = yaml.getConfigurationSection("tags");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            try {
                String tag = Ids.normalize(key, this.defaultNamespace);
                java.util.List<String> members = new ArrayList<>();
                for (String raw : root.getStringList(key)) {
                    members.add(Ids.normalize(raw, this.defaultNamespace));
                }
                registry.addTag(tag, members);
            } catch (RuntimeException e) {
                report.error(file, key, e.getMessage());
            }
        }
    }

    private void loadItems(ContentRegistry registry, LoadReport report) {
        for (File file : listYaml(new File(this.contentDir, "items"))) {
            YamlConfiguration yaml = read(file, report);
            if (yaml == null) {
                continue;
            }
            ConfigurationSection root = yaml.getConfigurationSection("items");
            if (root == null) {
                root = yaml;
            }
            for (String key : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(key);
                String id;
                try {
                    id = Ids.normalize(key, this.defaultNamespace);
                } catch (IllegalArgumentException e) {
                    report.error(file, key, e.getMessage());
                    continue;
                }
                if (section == null) {
                    report.error(file, key, "item definition must be a section");
                    continue;
                }
                try {
                    CustomItem item = parseItem(id, section);
                    registry.addItem(item);
                    report.loadedItem(item.id());
                } catch (RuntimeException e) {
                    report.error(file, key, e.getMessage());
                }
            }
        }
    }

    private void loadRecipes(ContentRegistry registry, LoadReport report) {
        for (File file : listYaml(new File(this.contentDir, "recipes"))) {
            YamlConfiguration yaml = read(file, report);
            if (yaml == null) {
                continue;
            }
            ConfigurationSection root = yaml.getConfigurationSection("recipes");
            if (root == null) {
                root = yaml;
            }
            for (String key : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(key);
                String id;
                try {
                    id = Ids.normalize(key, this.defaultNamespace);
                } catch (IllegalArgumentException e) {
                    report.error(file, key, e.getMessage());
                    continue;
                }
                if (section == null) {
                    report.error(file, key, "recipe definition must be a section");
                    continue;
                }
                try {
                    CustomRecipe recipe = parseRecipe(id, section, registry);
                    registry.addRecipe(recipe);
                    report.loadedRecipe(recipe.id());
                } catch (RuntimeException e) {
                    report.error(file, key, e.getMessage());
                }
            }
        }
    }

    private CustomItem parseItem(String id, ConfigurationSection section) {
        String material = section.getString("material", "paper");
        if (section.isSet("max_stack_size")) {
            int max = section.getInt("max_stack_size");
            if (max < 1 || max > 99) {
                throw new IllegalArgumentException("max_stack_size must be between 1 and 99");
            }
        }
        CustomItem.Builder builder = CustomItem.builder(id)
                .material(material)
                .displayName(section.getString("name"))
                .lore(section.getStringList("lore"))
                .itemModel(section.getString("item_model"))
                .texture(section.getString("texture"))
                .unbreakable(section.getBoolean("unbreakable", false))
                .glint(section.getBoolean("glint", false))
                .tags(section.getStringList("tags"));
        if (section.isSet("custom_model_data")) {
            builder.customModelData(section.getInt("custom_model_data"));
        }
        if (section.isSet("max_stack_size")) {
            builder.maxStackSize(section.getInt("max_stack_size"));
        }
        if (section.isSet("fuel_time")) {
            builder.fuelTime(section.getInt("fuel_time"));
        }
        ConfigurationSection enchantments = section.getConfigurationSection("enchantments");
        if (enchantments != null) {
            for (String enchantment : enchantments.getKeys(false)) {
                builder.enchantment(enchantment.toLowerCase(Locale.ROOT), enchantments.getInt(enchantment));
            }
        }
        ConfigurationSection components = section.getConfigurationSection("components");
        if (components != null) {
            builder.components(deepMap(components));
        }
        ConfigurationSection craftEngine = section.getConfigurationSection("craftengine");
        if (craftEngine != null) {
            builder.craftEngineFields(deepMap(craftEngine));
        }
        CustomItem item = builder.build();
        Material parsed = Material.matchMaterial(item.material());
        if (parsed == null || !parsed.isItem()) {
            throw new IllegalArgumentException("unknown item material: " + item.material());
        }
        return item;
    }

    private CustomRecipe parseRecipe(String id, ConfigurationSection section, ContentRegistry registry) {
        String type = section.getString("type");
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("recipe type is required");
        }
        CustomRecipe.Builder builder = CustomRecipe.builder(id, type);
        String normalizedType = type.toLowerCase(Locale.ROOT);
        switch (normalizedType) {
            case "shaped" -> {
                builder.pattern(section.getStringList("pattern"));
                ConfigurationSection ingredients = section.getConfigurationSection("ingredients");
                if (ingredients == null) {
                    throw new IllegalArgumentException("shaped recipe requires an ingredients section");
                }
                for (String key : ingredients.getKeys(false)) {
                    if (key.length() != 1) {
                        throw new IllegalArgumentException("ingredient key must be a single character: " + key);
                    }
                    builder.ingredient(key.charAt(0), resolveRef(ingredients.getString(key), registry));
                }
            }
            case "shapeless" -> {
                ConfigurationSection ingredients = section.getConfigurationSection("ingredients");
                if (ingredients != null) {
                    for (String key : ingredients.getKeys(false)) {
                        builder.shapelessIngredient(resolveRef(ingredients.getString(key), registry));
                    }
                } else {
                    List<String> list = section.getStringList("ingredients");
                    if (list.isEmpty()) {
                        throw new IllegalArgumentException("shapeless recipe requires at least one ingredient");
                    }
                    for (String value : list) {
                        builder.shapelessIngredient(resolveRef(value, registry));
                    }
                }
            }
            case "smelting", "blasting", "smoking", "campfire_cooking" -> {
                builder.ingredient(resolveRef(section.getString("ingredient"), registry));
                builder.experience(section.isSet("experience") ? section.getDouble("experience") : null);
                builder.time(section.isSet("time") ? section.getInt("time") : null);
            }
            case "stonecutting" -> builder.ingredient(resolveRef(section.getString("ingredient"), registry));
            case "smithing_transform" -> {
                builder.template(resolveOptionalRef(section.getString("template"), registry));
                builder.base(resolveRef(section.getString("base"), registry));
                builder.addition(resolveOptionalRef(section.getString("addition"), registry));
            }
            default -> throw new IllegalArgumentException("unsupported recipe type: " + type);
        }
        builder.uiOnly(section.getBoolean("ui_only", false));
        builder.category(section.getString("category"));
        builder.group(section.getString("group"));
        applyResult(builder, section, registry);
        return builder.build();
    }

    private void applyResult(CustomRecipe.Builder builder, ConfigurationSection section, ContentRegistry registry) {
        if (section.isString("result")) {
            builder.result(resolveRef(section.getString("result"), registry), 1);
            return;
        }
        ConfigurationSection result = section.getConfigurationSection("result");
        if (result == null) {
            throw new IllegalArgumentException("recipe result is required");
        }
        ConfigurationSection resultComponents = result.getConfigurationSection("components");
        if (resultComponents != null) {
            builder.resultComponents(new java.util.LinkedHashMap<>(resultComponents.getValues(true)));
        }
        String resultId = result.getString("id", result.getString("item"));
        if (resultId == null) {
            throw new IllegalArgumentException("recipe result id is required");
        }
        int count = result.getInt("count", 1);
        if (count < 1) {
            throw new IllegalArgumentException("result count must be >= 1");
        }
        builder.result(resolveRef(resultId, registry), count);
    }

    /**
     * Resolves a recipe reference. Bare names prefer a custom item in the default namespace,
     * then fall back to a vanilla item ({@code minecraft:paper}). Tags use {@code #namespace:name}.
     */
    private String resolveRef(String raw, ContentRegistry registry) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("missing item reference");
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("#")) {
            String tag = value.substring(1);
            if (tag.isBlank()) {
                throw new IllegalArgumentException("empty tag reference");
            }
            if (tag.contains(":")) {
                return "#" + tag;
            }
            return "#" + this.defaultNamespace + ":" + tag;
        }
        if (value.contains(":")) {
            return value;
        }
        String custom = this.defaultNamespace + ":" + value;
        if (registry.hasItem(custom)) {
            return custom;
        }
        Material vanilla = Material.matchMaterial(value);
        if (vanilla != null) {
            return "minecraft:" + value;
        }
        throw new IllegalArgumentException("unknown item reference: " + raw);
    }

    private String resolveOptionalRef(String raw, ContentRegistry registry) {
        return raw == null || raw.isBlank() ? null : resolveRef(raw, registry);
    }

    private List<File> listYaml(File dir) {
        List<File> files = new ArrayList<>();
        File[] children = dir.listFiles();
        if (children == null) {
            return files;
        }
        for (File child : children) {
            if (child.isFile() && child.getName().toLowerCase(Locale.ROOT).endsWith(".yml")) {
                files.add(child);
            }
        }
        files.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return files;
    }

    private YamlConfiguration read(File file, LoadReport report) {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(file);
            return yaml;
        } catch (IOException | InvalidConfigurationException e) {
            report.error(file, "-", "cannot read yaml: " + e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepMap(ConfigurationSection section) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            Object value = section.get(key);
            if (value instanceof ConfigurationSection child) {
                map.put(key, deepMap(child));
            } else if (value instanceof List<?> list) {
                map.put(key, deepList(list));
            } else {
                map.put(key, value);
            }
        }
        return map;
    }

    private static List<Object> deepList(List<?> list) {
        List<Object> out = new ArrayList<>(list.size());
        for (Object element : list) {
            if (element instanceof ConfigurationSection child) {
                out.add(deepMap(child));
            } else if (element instanceof List<?> nested) {
                out.add(deepList(nested));
            } else {
                out.add(element);
            }
        }
        return out;
    }

    /** Result of one load: the registry plus everything that went wrong. */
    public static final class LoadReport {
        private final List<String> errors = new ArrayList<>();
        private final List<String> loadedItems = new ArrayList<>();
        private final List<String> loadedRecipes = new ArrayList<>();
        private ContentRegistry registry = new ContentRegistry();

        public ContentRegistry registry() {
            return this.registry;
        }

        public void setRegistry(ContentRegistry registry) {
            this.registry = registry;
        }

        public List<String> errors() {
            return this.errors;
        }

        public List<String> loadedItems() {
            return this.loadedItems;
        }

        public List<String> loadedRecipes() {
            return this.loadedRecipes;
        }

        public boolean hasErrors() {
            return !this.errors.isEmpty();
        }

        void error(File file, String key, String message) {
            this.errors.add(file.getName() + " -> " + key + ": " + message);
        }

        void loadedItem(String id) {
            this.loadedItems.add(id);
        }

        void loadedRecipe(String id) {
            this.loadedRecipes.add(id);
        }
    }
}