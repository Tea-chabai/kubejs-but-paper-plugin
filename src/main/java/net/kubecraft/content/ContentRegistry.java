package net.kubecraft.content;

import net.kubecraft.api.CustomItem;
import net.kubecraft.api.CustomRecipe;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** In-memory view of everything KubeCraft currently knows about. */
public final class ContentRegistry {

    private final Map<String, CustomItem> items = new LinkedHashMap<>();
    private final Map<String, CustomRecipe> recipes = new LinkedHashMap<>();
    private final Map<String, List<String>> tags = new LinkedHashMap<>();

    public void addItem(CustomItem item) {
        CustomItem previous = this.items.put(item.id(), item);
        if (previous != null) {
            throw new IllegalStateException("duplicate item id: " + item.id());
        }
    }

    public void addRecipe(CustomRecipe recipe) {
        CustomRecipe previous = this.recipes.put(recipe.id(), recipe);
        if (previous != null) {
            throw new IllegalStateException("duplicate recipe id: " + recipe.id());
        }
    }

    public Optional<CustomItem> item(String id) {
        return Optional.ofNullable(this.items.get(id));
    }

    public boolean hasItem(String id) {
        return this.items.containsKey(id);
    }

    public Optional<CustomRecipe> recipe(String id) {
        return Optional.ofNullable(this.recipes.get(id));
    }

    public Collection<CustomItem> items() {
        return Collections.unmodifiableCollection(this.items.values());
    }

    public Collection<CustomRecipe> recipes() {
        return Collections.unmodifiableCollection(this.recipes.values());
    }

    public List<String> itemIds() {
        return List.copyOf(this.items.keySet());
    }

    public int itemCount() {
        return this.items.size();
    }

    public int recipeCount() {
        return this.recipes.size();
    }

    public void addTag(String tag, List<String> members) {
        this.tags.put(tag, List.copyOf(members));
    }

    public List<String> tag(String tag) {
        return this.tags.getOrDefault(tag.startsWith("#") ? tag.substring(1) : tag, List.of());
    }

    /** True when {@code itemId} is a member of the named KubeCraft tag. */
    public boolean hasTag(String itemId, String tag) {
        return tag(itemId == null ? null : tag).contains(itemId);
    }

    public Map<String, List<String>> tags() {
        return Collections.unmodifiableMap(this.tags);
    }

    public int tagCount() {
        return this.tags.size();
    }

    public void clear() {
        this.items.clear();
        this.recipes.clear();
        this.tags.clear();
    }
}