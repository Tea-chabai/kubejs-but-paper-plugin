package net.kubecraft.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Declarative description of a custom item.
 *
 * <p>An item is identified by a namespaced id ({@code namespace:path}). The definition is
 * platform neutral: it is materialised either through CraftEngine (preferred, needed for
 * Bedrock clients) or, when CraftEngine is absent, through a plain Bukkit item stack.</p>
 */
public final class CustomItem {

    private final String id;
    private final String material;
    private final String displayName;
    private final List<String> lore;
    private final String itemModel;
    private final Integer customModelData;
    private final String texture;
    private final Integer maxStackSize;
    private final boolean unbreakable;
    private final boolean glint;
    private final Map<String, Integer> enchantments;
    private final List<String> tags;
    private final Integer fuelTime;
    private final Map<String, Object> components;
    private final Map<String, Object> craftEngineExtra;

    private CustomItem(Builder builder) {
        this.id = builder.id;
        this.material = builder.material;
        this.displayName = builder.displayName;
        this.lore = List.copyOf(builder.lore);
        this.itemModel = builder.itemModel;
        this.customModelData = builder.customModelData;
        this.texture = builder.texture;
        this.maxStackSize = builder.maxStackSize;
        this.unbreakable = builder.unbreakable;
        this.glint = builder.glint;
        this.enchantments = Collections.unmodifiableMap(new LinkedHashMap<>(builder.enchantments));
        this.tags = List.copyOf(builder.tags);
        this.fuelTime = builder.fuelTime;
        this.components = Collections.unmodifiableMap(new LinkedHashMap<>(builder.components));
        this.craftEngineExtra = Collections.unmodifiableMap(new LinkedHashMap<>(builder.craftEngineExtra));
    }

    public static Builder builder(String id) {
        return new Builder(id);
    }

    public String id() {
        return this.id;
    }

    /** Lower-case Bukkit material name, e.g. {@code paper}. */
    public String material() {
        return this.material;
    }

    public String displayName() {
        return this.displayName;
    }

    public List<String> lore() {
        return this.lore;
    }

    public String itemModel() {
        return this.itemModel;
    }

    public Integer customModelData() {
        return this.customModelData;
    }

    /** Full texture key such as {@code kubecraft:item/ruby}, or {@code null}. */
    public String texture() {
        return this.texture;
    }

    public Integer maxStackSize() {
        return this.maxStackSize;
    }

    public boolean unbreakable() {
        return this.unbreakable;
    }

    public boolean glint() {
        return this.glint;
    }

    public Map<String, Integer> enchantments() {
        return this.enchantments;
    }

    public List<String> tags() {
        return this.tags;
    }

    public Integer fuelTime() {
        return this.fuelTime;
    }

    /** Raw Minecraft data components, passed through to CraftEngine unchanged. */
    public Map<String, Object> components() {
        return this.components;
    }

    /** Extra raw CraftEngine item fields, merged last so they win over generated ones. */
    public Map<String, Object> craftEngineExtra() {
        return this.craftEngineExtra;
    }

    public static final class Builder {
        private final String id;
        private String material = "paper";
        private String displayName;
        private final List<String> lore = new ArrayList<>();
        private String itemModel;
        private Integer customModelData;
        private String texture;
        private Integer maxStackSize;
        private boolean unbreakable;
        private boolean glint;
        private final Map<String, Integer> enchantments = new LinkedHashMap<>();
        private final List<String> tags = new ArrayList<>();
        private Integer fuelTime;
        private final Map<String, Object> components = new LinkedHashMap<>();
        private final Map<String, Object> craftEngineExtra = new LinkedHashMap<>();

        private Builder(String id) {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("item id must not be blank");
            }
            this.id = id.toLowerCase(Locale.ROOT);
        }

        public Builder material(String material) {
            this.material = material == null ? "paper" : material.toLowerCase(Locale.ROOT);
            return this;
        }

        public Builder displayName(String displayName) {
            this.displayName = displayName;
            return this;
        }

        public Builder lore(List<String> lore) {
            this.lore.clear();
            if (lore != null) {
                this.lore.addAll(lore);
            }
            return this;
        }

        public Builder lore(String... lore) {
            return lore(List.of(lore));
        }

        public Builder itemModel(String itemModel) {
            this.itemModel = itemModel;
            return this;
        }

        public Builder customModelData(Integer customModelData) {
            this.customModelData = customModelData;
            return this;
        }

        public Builder texture(String texture) {
            this.texture = texture;
            return this;
        }

        public Builder maxStackSize(Integer maxStackSize) {
            this.maxStackSize = maxStackSize;
            return this;
        }

        public Builder unbreakable(boolean unbreakable) {
            this.unbreakable = unbreakable;
            return this;
        }

        public Builder glint(boolean glint) {
            this.glint = glint;
            return this;
        }

        public Builder enchantment(String enchantment, int level) {
            this.enchantments.put(enchantment, level);
            return this;
        }

        public Builder enchantments(Map<String, Integer> enchantments) {
            if (enchantments != null) {
                this.enchantments.putAll(enchantments);
            }
            return this;
        }

        public Builder tags(List<String> tags) {
            this.tags.clear();
            if (tags != null) {
                this.tags.addAll(tags);
            }
            return this;
        }

        public Builder fuelTime(Integer fuelTime) {
            this.fuelTime = fuelTime;
            return this;
        }

        public Builder component(String name, Object value) {
            this.components.put(name, value);
            return this;
        }

        public Builder components(Map<String, Object> components) {
            if (components != null) {
                this.components.putAll(components);
            }
            return this;
        }

        public Builder craftEngineField(String name, Object value) {
            this.craftEngineExtra.put(name, value);
            return this;
        }

        public Builder craftEngineFields(Map<String, Object> fields) {
            if (fields != null) {
                this.craftEngineExtra.putAll(fields);
            }
            return this;
        }

        public CustomItem build() {
            return new CustomItem(this);
        }
    }
}