package net.kubecraft.command;

import net.kubecraft.KubeCraftPlugin;
import net.kubecraft.api.CustomItem;
import net.kubecraft.api.CustomRecipe;
import net.kubecraft.craftengine.CraftEngineBridge;
import net.kubecraft.content.ContentRegistry;
import net.kubecraft.platform.ItemCreationException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** {@code /kubejs} administration command. */
public final class KubeCraftCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("reload", "list", "info", "give", "recipe", "recipes", "tags", "drops", "selftest", "validate", "pack", "scripts", "debug", "help");

    private final KubeCraftPlugin plugin;

    public KubeCraftCommand(KubeCraftPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("kubecraft.admin")) {
            sender.sendMessage(Component.text("你没有权限使用该命令。", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                sender.sendMessage(Component.text("正在重载内容...", NamedTextColor.GRAY));
                boolean ok = this.plugin.reloadContent("command", true);
                if (ok) this.plugin.reloadScripts();
                int items = this.plugin.registry().itemCount();
                int recipes = this.plugin.registry().recipeCount();
                sender.sendMessage(Component.text()
                        .append(Component.text(ok ? "重载完成: " : "重载完成(有错误): ", ok ? NamedTextColor.GREEN : NamedTextColor.YELLOW))
                        .append(Component.text(items + " 个物品, " + recipes + " 个配方", NamedTextColor.WHITE))
                        .build());
                if (!this.plugin.lastErrors().isEmpty()) {
                    for (String error : this.plugin.lastErrors()) {
                        sender.sendMessage(Component.text(" - " + error, NamedTextColor.RED));
                    }
                }
                if (this.plugin.craftEngine() != null) {
                    sender.sendMessage(Component.text("提示：新增物品需要重启服务器后基岩版客户端才会注册。", NamedTextColor.DARK_GRAY));
                }
            }
            case "list" -> list(sender);
            case "info" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("用法: /kubejs info <物品id>", NamedTextColor.RED));
                    return true;
                }
                info(sender, args[1]);
            }
            case "give" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("用法: /kubejs give <玩家> <物品id> [数量]", NamedTextColor.RED));
                    return true;
                }
                give(sender, args);
            }
            case "validate" -> validate(sender);
            case "recipe" -> recipe(sender, args);
            case "drops" -> {
                var drops = this.plugin.dropTables();
                sender.sendMessage(Component.text("额外掉落: " + drops.blocks().size() + " 个方块, "
                        + drops.entities().size() + " 个实体", NamedTextColor.GOLD));
                drops.blocks().forEach((key, list) -> sender.sendMessage(Component.text(" block " + key + " -> " + list, NamedTextColor.GRAY)));
                drops.entities().forEach((key, list) -> sender.sendMessage(Component.text(" entity " + key + " -> " + list, NamedTextColor.GRAY)));
                if (!drops.replaceBlocks().isEmpty() || !drops.replaceEntities().isEmpty()) {
                    sender.sendMessage(Component.text("替换原版战利品表:", NamedTextColor.GOLD));
                    drops.replaceBlocks().forEach((key, list) -> sender.sendMessage(Component.text(" replace block " + key + " -> " + list, NamedTextColor.GRAY)));
                    drops.replaceEntities().forEach((key, list) -> sender.sendMessage(Component.text(" replace entity " + key + " -> " + list, NamedTextColor.GRAY)));
                }
            }
            case "tags" -> {
                sender.sendMessage(Component.text("已加载标签 (" + this.plugin.registry().tagCount() + "):", NamedTextColor.GOLD));
                for (var entry : this.plugin.registry().tags().entrySet()) {
                    sender.sendMessage(Component.text(" #" + entry.getKey() + " -> " + entry.getValue(), NamedTextColor.GRAY));
                }
            }
            case "selftest" -> selfTest(sender);
            case "recipes" -> {
                sender.sendMessage(Component.text("已加载配方 (" + this.plugin.registry().recipeCount() + "):", NamedTextColor.GOLD));
                for (var recipe : this.plugin.registry().recipes()) {
                    sender.sendMessage(Component.text(" - " + recipe.id() + " [" + recipe.type() + "]", NamedTextColor.GRAY));
                }
            }
            case "scripts" -> {
                if (this.plugin.scriptHost() == null) {
                    sender.sendMessage(Component.text("脚本引擎未启用。", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text()
                            .append(Component.text("脚本: ", NamedTextColor.GOLD))
                            .append(Component.text(this.plugin.scriptHost().loadedScripts() + " 个文件, "
                                    + this.plugin.scriptHost().handlerCount() + " 个事件处理器", NamedTextColor.WHITE))
                            .build());
                }
            }
            case "debug" -> debug(sender, args);
            case "pack" -> {
                CraftEngineBridge bridge = this.plugin.craftEngine();
                if (bridge == null) {
                    sender.sendMessage(Component.text("当前未启用 CraftEngine 桥接。", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("CraftEngine 资源包目录: " + bridge.packDirectory().getAbsolutePath(),
                            NamedTextColor.WHITE));
                }
            }
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Component.text("KubeCraft 命令:", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/kubejs reload - 重载 items/recipes 并同步到 CraftEngine", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/kubejs list - 列出已加载的自定义物品", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/kubejs info <id> - 查看物品或配方详情", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/kubejs give <玩家> <id> [数量] - 给予自定义物品", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/kubejs validate - 显示最近的加载错误", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/kubejs pack - 显示生成的 CraftEngine 内容包路径", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/kubejs recipes - 列出所有配方", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/kubejs debug craft <id> - 用 1x1 合成输入测试配方匹配", NamedTextColor.GRAY));
    }

    private void list(CommandSender sender) {
        ContentRegistry registry = this.plugin.registry();
        if (registry.itemCount() == 0) {
            sender.sendMessage(Component.text("当前没有自定义物品。", NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text("自定义物品 (" + registry.itemCount() + "):", NamedTextColor.GOLD));
        for (CustomItem item : registry.items()) {
            boolean ready = this.plugin.itemFactory().isRegistered(item.id());
            sender.sendMessage(Component.text()
                    .append(Component.text(" - " + item.id(), NamedTextColor.WHITE))
                    .append(Component.text(" [" + item.material() + "]", NamedTextColor.DARK_GRAY))
                    .append(Component.text(ready ? " 就绪" : " 待重载", ready ? NamedTextColor.GREEN : NamedTextColor.YELLOW))
                    .build());
        }
    }

    private void info(CommandSender sender, String rawId) {
        String id;
        try {
            id = net.kubecraft.util.Ids.normalize(rawId, this.plugin.defaultNamespace());
        } catch (IllegalArgumentException e) {
            sender.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
            return;
        }
        CustomItem item = this.plugin.registry().item(id).orElse(null);
        if (item != null) {
            sender.sendMessage(Component.text("物品 " + item.id(), NamedTextColor.GOLD));
            sender.sendMessage(Component.text("  材质: " + item.material(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("  模型: " + (item.itemModel() == null ? "(自动)" : item.itemModel()), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("  纹理: " + (item.texture() == null ? "(占位生成)" : item.texture()), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("  平台已注册: " + this.plugin.itemFactory().isRegistered(item.id()), NamedTextColor.GRAY));
            try {
                ItemStack preview = this.plugin.createItem(item.id(), 1);
                sender.sendMessage(Component.text("  预览: " + preview.getType() + " x" + preview.getAmount(), NamedTextColor.GRAY));
                String detail = this.plugin.itemFactory().describe(preview);
                if (!detail.isBlank()) {
                    sender.sendMessage(Component.text("  平台数据: " + detail, NamedTextColor.DARK_GRAY));
                }
            } catch (ItemCreationException e) {
                sender.sendMessage(Component.text("  预览失败: " + e.getMessage(), NamedTextColor.RED));
            }
            return;
        }
        CustomRecipe recipe = this.plugin.registry().recipe(id).orElse(null);
        if (recipe != null) {
            sender.sendMessage(Component.text("配方 " + recipe.id(), NamedTextColor.GOLD));
            sender.sendMessage(Component.text("  类型: " + recipe.type(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("  产出: " + recipe.resultId() + " x" + recipe.resultCount(), NamedTextColor.GRAY));
            return;
        }
        sender.sendMessage(Component.text("找不到物品或配方: " + id, NamedTextColor.RED));
    }

    private void give(CommandSender sender, String[] args) {
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("玩家不在线: " + args[1], NamedTextColor.RED));
            return;
        }
        String id;
        try {
            id = net.kubecraft.util.Ids.normalize(args[2], this.plugin.defaultNamespace());
        } catch (IllegalArgumentException e) {
            sender.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
            return;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(99, Integer.parseInt(args[3])));
            } catch (NumberFormatException e) {
                sender.sendMessage(Component.text("数量必须是数字。", NamedTextColor.RED));
                return;
            }
        }
        try {
            this.plugin.giveItem(target, id, amount);
            sender.sendMessage(Component.text("已给予 " + target.getName() + " " + id + " x" + amount, NamedTextColor.GREEN));
        } catch (ItemCreationException e) {
            sender.sendMessage(Component.text("给予失败: " + e.getMessage(), NamedTextColor.RED));
        }
    }

    private void recipe(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("用法: /kubejs recipe remove <配方id>", NamedTextColor.RED));
            return;
        }
        if (!"remove".equalsIgnoreCase(args[1])) {
            sender.sendMessage(Component.text("未知子命令: " + args[1] + "（可用: remove）", NamedTextColor.RED));
            return;
        }
        int removed = net.kubecraft.recipe.RecipeRemover.removeByIds(java.util.List.of(args[2]));
        sender.sendMessage(Component.text(removed > 0 ? "已移除配方: " + args[2] : "未找到配方: " + args[2],
                removed > 0 ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
    }

    private void selfTest(CommandSender sender) {
        var checks = new net.kubecraft.selftest.SelfTest(this.plugin).run();
        int passed = 0;
        for (var check : checks) {
            if (check.passed()) {
                passed++;
            }
            sender.sendMessage(Component.text((check.passed() ? "✔ " : "✘ ") + check.name() + " — " + check.detail(),
                    check.passed() ? NamedTextColor.GREEN : NamedTextColor.RED));
        }
        sender.sendMessage(Component.text("自检: " + passed + "/" + checks.size()
                        + (passed == checks.size() ? " 全部通过" : " 存在失败项"),
                passed == checks.size() ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
    }

    private void validate(CommandSender sender) {
        if (this.plugin.lastErrors().isEmpty()) {
            sender.sendMessage(Component.text("内容校验通过，没有错误。", NamedTextColor.GREEN));
            return;
        }
        sender.sendMessage(Component.text("内容错误 (" + this.plugin.lastErrors().size() + "):", NamedTextColor.RED));
        for (String error : this.plugin.lastErrors()) {
            sender.sendMessage(Component.text(" - " + error, NamedTextColor.RED));
        }
    }

    /**
     * {@code /kubejs debug craft <id> [amount]} — builds a 1x1 crafting input and asks
     * CraftEngine which recipe matches, which is exactly the server-side crafting lookup.
     */
    private void debug(CommandSender sender, String[] args) {
        if (args.length >= 3 && args[1].equalsIgnoreCase("recipe")) {
            String id;
            try {
                id = net.kubecraft.util.Ids.normalize(args[2], this.plugin.defaultNamespace());
            } catch (IllegalArgumentException e) {
                sender.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
                return;
            }
            String info = this.plugin.itemFactory().recipeInfo(id);
            sender.sendMessage(info == null
                    ? Component.text("平台没有该配方: " + id, NamedTextColor.YELLOW)
                    : Component.text("配方已注册: " + info, NamedTextColor.GREEN));
            var key = org.bukkit.NamespacedKey.fromString(id);
            boolean bukkitHas = key != null && org.bukkit.Bukkit.getRecipe(key) != null;
            sender.sendMessage(Component.text("Bukkit 视角: " + (bukkitHas ? "存在" : "不存在"), NamedTextColor.GRAY));
            return;
        }
        if (args.length < 3 || !args[1].equalsIgnoreCase("craft")) {
            sender.sendMessage(Component.text("用法: /kubejs debug <craft|recipe> <物品id> [数量]", NamedTextColor.RED));
            return;
        }
        ItemStack stack;
        try {
            String id = net.kubecraft.util.Ids.normalize(args[2], this.plugin.defaultNamespace());
            if (this.plugin.registry().hasItem(id)) {
                stack = this.plugin.createItem(id, 1);
            } else {
                Material material = Material.matchMaterial(args[2]);
                if (material == null) {
                    sender.sendMessage(Component.text("未知物品: " + args[2], NamedTextColor.RED));
                    return;
                }
                stack = new ItemStack(material);
            }
        } catch (ItemCreationException | IllegalArgumentException e) {
            sender.sendMessage(Component.text("构建物品失败: " + e.getMessage(), NamedTextColor.RED));
            return;
        }
        if (args.length >= 4) {
            try {
                stack.setAmount(Math.max(1, Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) {
                // keep amount 1
            }
        }
        String match = this.plugin.itemFactory().matchCrafting(stack);
        if (match == null) {
            sender.sendMessage(Component.text("1x1 合成输入无匹配配方: " + stack.getType(), NamedTextColor.YELLOW));
        } else {
            sender.sendMessage(Component.text("匹配配方: " + match, NamedTextColor.GREEN));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                out.add(player.getName());
            }
            return out;
        }
        if ((args.length == 2 && args[0].equalsIgnoreCase("info"))
                || (args.length == 3 && args[0].equalsIgnoreCase("give"))) {
            String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
            for (String id : this.plugin.registry().itemIds()) {
                if (id.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(id);
                }
            }
            return out;
        }
        return out;
    }
}