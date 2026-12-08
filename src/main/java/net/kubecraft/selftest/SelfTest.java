package net.kubecraft.selftest;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.api.CustomItem;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.platform.ItemCreationException;
import org.bukkit.Bukkit;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

/**
 * 一组可重复执行的回归检查，覆盖内容加载、物品解析、配方产物、脚本、方块与成就包。
 * 全部通过返回 true；任何一项失败都会给出具体条目。
 */
public final class SelfTest {

    public record Check(String name, boolean passed, String detail) {
    }

    private final KubeCraftPlugin plugin;

    public SelfTest(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public List<Check> run() {
        List<Check> checks = new ArrayList<>();
        checks.add(new Check("内容已加载", this.plugin.registry().itemCount() > 0 && this.plugin.registry().recipeCount() > 0,
                this.plugin.registry().itemCount() + " items / " + this.plugin.registry().recipeCount() + " recipes"));
        checks.add(new Check("错误列表为空", this.plugin.lastErrors().isEmpty(),
                this.plugin.lastErrors().isEmpty() ? "ok" : String.join("; ", this.plugin.lastErrors())));

        List<String> brokenItems = new ArrayList<>();
        for (CustomItem item : this.plugin.registry().items()) {
            try {
                this.plugin.createItem(item.id(), 1);
            } catch (ItemCreationException e) {
                brokenItems.add(item.id() + ": " + e.getMessage());
            }
        }
        checks.add(new Check("全部物品可生成", brokenItems.isEmpty(), brokenItems.isEmpty() ? "ok" : String.join("; ", brokenItems)));

        List<String> brokenRecipes = new ArrayList<>();
        for (CustomRecipe recipe : this.plugin.registry().recipes()) {
            if (this.plugin.registry().recipe(recipe.id()).isEmpty()) {
                brokenRecipes.add(recipe.id() + ": 未注册");
                continue;
            }
            try {
                this.plugin.createItem(recipe.resultId(), Math.max(1, recipe.resultCount()));
            } catch (ItemCreationException e) {
                if (Material.matchMaterial(recipe.resultId().replace("minecraft:", "")) == null) {
                    brokenRecipes.add(recipe.id() + " -> " + recipe.resultId() + ": " + e.getMessage());
                }
            }
        }
        java.util.List<String> brokenTags = new java.util.ArrayList<>();
        for (var entry : this.plugin.registry().tags().entrySet()) {
            for (String member : entry.getValue()) {
                if (!this.plugin.registry().hasItem(member)) {
                    brokenTags.add(entry.getKey() + " -> " + member);
                }
            }
        }
        checks.add(new Check("标签成员可解析", brokenTags.isEmpty(),
                brokenTags.isEmpty() ? this.plugin.registry().tagCount() + " tags" : String.join("; ", brokenTags)));

        checks.add(new Check("全部配方产物可解析", brokenRecipes.isEmpty(), brokenRecipes.isEmpty() ? "ok" : String.join("; ", brokenRecipes)));

        boolean scripts = this.plugin.scriptHost() != null && this.plugin.scriptHost().loadedScripts() > 0;
        java.util.List<String> dropErrors = this.plugin.dropTables().validate();
        checks.add(new Check("掉落配置可解析", dropErrors.isEmpty(),
                dropErrors.isEmpty() ? this.plugin.dropTables().blocks().size() + " blocks / "
                        + this.plugin.dropTables().entities().size() + " entities" : String.join("; ", dropErrors)));

        checks.add(new Check("脚本已加载", scripts,
                scripts ? this.plugin.scriptHost().loadedScripts() + " 文件 / " + this.plugin.scriptHost().handlerCount() + " 处理器" : "无脚本"));

        boolean forge = false;
        String forgeDetail = "CraftEngine 未启用";
        if (this.plugin.craftEngine() != null) {
            try {
                forge = net.momirealms.craftengine.bukkit.api.CraftEngineBlocks.byId(
                        net.momirealms.craftengine.core.util.Key.of("kubecraft:halo_forge")) != null;
                forgeDetail = forge ? "kubecraft:halo_forge 已注册" : "kubecraft:halo_forge 缺失";
            } catch (Throwable t) {
                forgeDetail = "检查失败: " + t.getMessage();
            }
        }
        checks.add(new Check("光环锻造台已注册", forge, forgeDetail));

        java.util.List<java.io.File> candidates = new java.util.ArrayList<>();
        for (org.bukkit.World world : Bukkit.getWorlds()) {
            candidates.add(new java.io.File(world.getWorldFolder(), "datapacks/kubecraft_advancements/pack.mcmeta"));
        }
        candidates.add(new java.io.File(Bukkit.getWorldContainer(), "world/datapacks/kubecraft_advancements/pack.mcmeta"));
        java.io.File found = null;
        for (java.io.File candidate : candidates) {
            if (candidate.isFile()) {
                found = candidate;
                break;
            }
        }
        boolean pack = found != null;
        String packDetail = pack ? found.getPath() : "缺少 pack.mcmeta（已查: " + candidates + "）";
        checks.add(new Check("成就数据包已安装", pack, packDetail));

        return checks;
    }
}