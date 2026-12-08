package net.kubecraft.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Declarative description of a crafting / cooking / stonecutting recipe.
 *
 * <p>Types: {@code shaped}, {@code shapeless}, {@code smelting}, {@code blasting},
 * {@code smoking}, {@code campfire_cooking}, {@code stonecutting}, {@code smithing_transform}.</p>
 */
public final class CustomRecipe {

    private final String id;
    private final String type;
    private final List<String> pattern;
    private final Map<Character, String> ingredients;
    private final List<String> shapelessIngredients;
    private final String ingredient;
    private final String base;
    private final String addition;
    private final String template;
    private final String resultId;
    private final int resultCount;
    private final Map<String, Object> resultComponents;
    private final boolean uiOnly;
    private final String category;
    private final String group;
    private final Double experience;
    private final Integer time;

    private CustomRecipe(Builder builder) {
        this.id = builder.id;
        this.type = builder.type;
        this.pattern = List.copyOf(builder.pattern);
        this.ingredients = Map.copyOf(builder.ingredients);
        this.shapelessIngredients = List.copyOf(builder.shapelessIngredients);
        this.ingredient = builder.ingredient;
        this.base = builder.base;
        this.addition = builder.addition;
        this.template = builder.template;
        this.resultId = builder.resultId;
        this.resultCount = builder.resultCount;
        this.resultComponents = Map.copyOf(builder.resultComponents);
        this.uiOnly = builder.uiOnly;
        this.category = builder.category;
        this.group = builder.group;
        this.experience = builder.experience;
        this.time = builder.time;
    }

    public static Builder builder(String id, String type) {
        return new Builder(id, type);
    }

    public String id() {
        return this.id;
    }

    public String type() {
        return this.type;
    }

    public List<String> pattern() {
        return this.pattern;
    }

    public Map<Character, String> ingredients() {
        return this.ingredients;
    }

    public List<String> shapelessIngredients() {
        return this.shapelessIngredients;
    }

    public String ingredient() {
        return this.ingredient;
    }

    public String base() {
        return this.base;
    }

    public String addition() {
        return this.addition;
    }

    public String template() {
        return this.template;
    }

    public Map<String, Object> resultComponents() {
        return this.resultComponents;
    }

    /** Recipes flagged ui_only are handled by a custom station and skipped by CraftEngine. */
    public boolean uiOnly() {
        return this.uiOnly;
    }

    public String resultId() {
        return this.resultId;
    }

    public int resultCount() {
        return this.resultCount;
    }

    public String category() {
        return this.category;
    }

    public String group() {
        return this.group;
    }

    public Double experience() {
        return this.experience;
    }

    public Integer time() {
        return this.time;
    }

    public static final class Builder {
        private final String id;
        private final String type;
        private final List<String> pattern = new ArrayList<>();
        private final Map<Character, String> ingredients = new LinkedHashMap<>();
        private final List<String> shapelessIngredients = new ArrayList<>();
        private String ingredient;
        private String base;
        private String addition;
        private String template;
        private String resultId;
        private int resultCount = 1;
        private final Map<String, Object> resultComponents = new LinkedHashMap<>();
        private boolean uiOnly;
        private String category;
        private String group;
        private Double experience;
        private Integer time;

        private Builder(String id, String type) {
            this.id = id.toLowerCase(Locale.ROOT);
            this.type = type.toLowerCase(Locale.ROOT);
        }

        public Builder pattern(List<String> pattern) {
            this.pattern.clear();
            if (pattern != null) {
                this.pattern.addAll(pattern);
            }
            return this;
        }

        public Builder ingredient(char key, String item) {
            if (key != ' ') {
                this.ingredients.put(key, item);
            }
            return this;
        }

        public Builder ingredients(Map<Character, String> ingredients) {
            if (ingredients != null) {
                this.ingredients.putAll(ingredients);
            }
            return this;
        }

        public Builder shapelessIngredient(String item) {
            this.shapelessIngredients.add(item);
            return this;
        }

        public Builder ingredient(String item) {
            this.ingredient = item;
            return this;
        }

        public Builder base(String base) {
            this.base = base;
            return this;
        }

        public Builder addition(String addition) {
            this.addition = addition;
            return this;
        }

        public Builder template(String template) {
            this.template = template;
            return this;
        }

        public Builder result(String resultId, int resultCount) {
            this.resultId = resultId;
            this.resultCount = resultCount;
            return this;
        }

        public Builder resultComponents(Map<String, Object> components) {
            if (components != null) {
                this.resultComponents.putAll(components);
            }
            return this;
        }

        public Builder uiOnly(boolean uiOnly) {
            this.uiOnly = uiOnly;
            return this;
        }

        public Builder category(String category) {
            this.category = category;
            return this;
        }

        public Builder group(String group) {
            this.group = group;
            return this;
        }

        public Builder experience(Double experience) {
            this.experience = experience;
            return this;
        }

        public Builder time(Integer time) {
            this.time = time;
            return this;
        }

        public CustomRecipe build() {
            if (this.resultId == null || this.resultId.isBlank()) {
                throw new IllegalStateException("recipe " + this.id + " has no result");
            }
            switch (this.type) {
                case "shaped" -> {
                    if (this.pattern.isEmpty() || this.ingredients.isEmpty()) {
                        throw new IllegalStateException("shaped recipe " + this.id + " needs a pattern and ingredients");
                    }
                }
                case "shapeless" -> {
                    if (this.shapelessIngredients.isEmpty()) {
                        throw new IllegalStateException("shapeless recipe " + this.id + " needs ingredients");
                    }
                }
                case "smelting", "blasting", "smoking", "campfire_cooking", "stonecutting" -> {
                    if (this.ingredient == null || this.ingredient.isBlank()) {
                        throw new IllegalStateException(this.type + " recipe " + this.id + " needs an ingredient");
                    }
                }
                case "smithing_transform" -> {
                    if (this.base == null || this.base.isBlank()) {
                        throw new IllegalStateException("smithing_transform recipe " + this.id + " needs a base");
                    }
                }
                default -> throw new IllegalStateException("unsupported recipe type: " + this.type);
            }
            return new CustomRecipe(this);
        }
    }
}