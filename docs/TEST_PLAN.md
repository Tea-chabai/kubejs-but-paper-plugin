# KubeJS 回归测试清单

> 适用版本：Paper 26.3（Minecraft 26.3）+ CraftEngine 26.11 + Geyser-Spigot 2.12.1 + Floodgate 2.2.5 + KubeJS 0.1.0
> 测试对象：自定义物品/配方（YAML）、`kubecraft:halo_forge` 光环锻造台、Rhino 保命脚本 `halo_lifesave.js`、基岩版可见性
> 编写依据：`src/main/java/net/kubecraft/command/KubeCraftCommand.java`、`craftengine/HaloForge.java`、`script/ScriptHost.java`、`script/KubeCraftHelper.java`、`script/ScriptListener.java`、`craftengine/CraftEngineItemFactory.java`、`KubeCraftPlugin.java`、`content/items/halo_chain.yml`、`content/recipes/halo_chain.yml`、`scripts/halo_lifesave.js`（交叉核对见附录 A）

**文档约定**

| 记号 | 含义 |
| --- | --- |
| `<玩家>` | 当前执行命令的 Java 版 OP 玩家名 |
| `<基岩玩家>` | Floodgate 玩家名（通常带 `.` 前缀） |
| ✅ / ❌ / ⚠️ | 通过 / 失败 / 记录型（当前无明确预期，只记录实际行为） |
| 日志 | 指 `E:\server\logs\latest.log` 或服务端控制台 |
| 用例编号 | EP=环境准备、JV=Java 端、BE=基岩端、SC=脚本、RG=回归 |

> ⚠️ **本文档只提供测试步骤，不修改任何代码。文中每个“预期结果”都与当前源码一致**；若你改过源码，请先按附录 A 的核对表复核，再按本清单执行。

---

## 1. 环境准备

### EP-01 冷启动与基线日志

- **步骤**：`cd E:\server; .\start.bat`，等待 `Done`；观察启动阶段日志顺序。
- **预期**：依次出现以下 4 行（顺序固定，内容随内容数量变化）：
  1. `[KubeJS] CraftEngine detected: items and Bedrock resource pack are generated through it.`
  2. `[KubeJS] Generated CraftEngine pack 'kubecraft': 13 items, 17 recipes, N placeholder textures`
  3. `[KubeJS] CraftEngine reload finished (first): 13/13 KubeJS items available`
  4. `[KubeJS] KubeJS enabled: 13 items, 17 recipes, platform=CraftEngine`
  另有脚本行：`[KubeJS] Loaded 1 script(s), 1 handler(s)`
- **失败看**：
  - 出现 `CraftEngine not installed: items fall back to plain Bukkit stacks and Bedrock clients will not get them.` → CE 未加载，全部基岩用例作废。
  - 出现 `CraftEngine did not load item <id>` → 该物品没进 CE，先修内容再测。
  - 行 3 数字不是 `13/13` → `/kubejs list` 看哪些是“待重载”。

> 基线数字 `13 items / 17 recipes` 是本机当前内容（`content/items` 3 个文件、`content/recipes` 4 个文件）的实测值。**如果你改过 content，请以 `/kubejs list` 实际条目数为准**，不要当成本用例失败。

### EP-02 待测文件与目录位置确认

- **步骤**：确认以下路径存在，且 `plugins/KubeJS/` 下不要手工改 `plugins/CraftEngine/resources/kubecraft/`（该目录由插件全量生成，重载会被覆盖）：
  - `E:\server\plugins\KubeJS\config.yml`
  - `E:\server\plugins\KubeJS\content\items\halo_chain.yml`
  - `E:\server\plugins\KubeJS\content\recipes\halo_chain.yml`
  - `E:\server\plugins\KubeJS\scripts\halo_lifesave.js`
  - `E:\server\plugins\CraftEngine\resources\kubecraft\configuration\blocks\halo_forge.yml`
- **预期**：全部存在；`config.yml` 中 `craftengine.enabled: true`、`pack-name: kubecraft`。
- **失败看**：`/kubejs pack` 输出路径是否与上面第四条一致（不一致说明 `pack-name` 被改过）。

### EP-03 清场：/clear + 重新发放（**旧物品不更新**）

- **步骤**：
  1. `/clear <玩家>`
  2. `/kubejs give <玩家> kubecraft:halo_alice 1`
  3. `/kubejs give <玩家> kubecraft:halo_kei 1`
  4. `/kubejs give <玩家> kubecraft:halo_hoshino 1`
  5. `/kubejs give <玩家> kubecraft:halo_upgrade_template 2`
  6. `/kubejs give <玩家> kubecraft:unsafe_compound_alice 1`
  7. `/kubejs give <玩家> kubecraft:unsafe_compound_kei 1`
- **预期**：7 条 `已给予 <玩家> <id> xN`；背包中的光环悬停显示 `alice的光环` / `kei的光环` / `hoshino的光环`。
- **失败看**：
  - 物品名是旧名字或旧 lore → **旧物品坑**：CE/Java 物品的 `item_name`/`lore`/`attribute_modifiers` 改动**不会**刷新已在背包里的 stack，必须 `/clear` 重新发放。日志无报错属正常。
  - `给予失败: 未知物品: kubecraft:xxx` → 该 id 没加载，`/kubejs list` 核对。

> **这是最容易误判的一条**：改了 `halo_chain.yml` 后老物品“看起来没变”，几乎总是没清包，不是代码问题。每次内容改动后的回归**第一件事就是 EP-03**。

### EP-04 获取光环锻造台（注意：不能用 /kubejs give）

- **步骤**：`/ce item give <玩家> kubecraft:halo_forge 1`（CE 命令；若参数顺序不同，用 `/ce item get kubecraft:halo_forge` 给自己发，靠 tab 补全确认）。
- **预期**：CE 提示 `已将 1 个 光环锻造台 给予 <玩家>`；物品名为金色 `光环锻造台`，lore `模板 + 装备 + 不稳定络合物`，图标外观为**原版锻造台**（模型 `minecraft:block/smithing_table`，这是预期，不是 bug）。
- **失败看**：
  - `/kubejs give <玩家> kubecraft:halo_forge` 会报 `给予失败: 未知物品: kubecraft:halo_forge` —— **这是正确的**，锻造台是 CraftEngine 方块物品，不在 KubeJS 物品注册表里。
  - CE 报 `未知的物品“kubecraft:halo_forge”` → `E:\server\plugins\CraftEngine\resources\kubecraft\configuration\blocks\halo_forge.yml` 没生成或 CE 未重载。

### EP-05 双端客户端准备

- **步骤**：
  - Java 端：Minecraft 26.3 客户端，以 `<玩家>` 登录（`server.properties` 中 `online-mode=false`）。
  - 基岩端：Minecraft 基岩版，服务器地址 `127.0.0.1`，端口 `19132`（Geyser），凭 Floodgate 免密登录，角色名形如 `.<名字>`。
- **预期**：两端可同时在线；基岩端进服时收到基岩资源包（CraftEngine 的 `generate_bedrock_pack` 产物）。
- **失败看**：`plugins/Geyser-Spigot/extensions/` 下必须有 `craft-engine-geyser-extension-<版本>.jar`；日志搜 `已注册` / `geyser` / `craftengine.cedata`。

### EP-06 观察日志的方式

- **步骤**：另开一个终端 `Get-Content E:\server\logs\latest.log -Wait -Tail 50`，测试过程中保持盯日志。
- **预期**：任何用例失败时都能立刻定位到本文档给出的关键字（见附录 B）。
- **失败看**：日志里 `[KubeJS]`、`[script]`、`[content]`、`craftengine` 四类前缀是最主要的判据。

### EP-07 测试前快照

- **步骤**：把 `plugins/KubeJS/content/` 与 `plugins/KubeJS/scripts/` 复制一份到 `backup/`（脚本用例 SC-13 会故意改坏文件）。
- **预期**：备份成功，测试后可逐字还原；**不要**备份/还原 `plugins/CraftEngine/resources/kubecraft/`（会被插件重写，无意义）。
- **失败看**：`/kubejs validate` 在还原后应恢复 `内容校验通过，没有错误。`

---

## 2. Java 端

### JV-01 命令入口与帮助

- **步骤**：`/kubejs`（或 `/kc`，`plugin.yml` 中 `aliases: [kc]`）。
- **预期**：输出 9 行：
  ```
  KubeJS 命令:
  /kubejs reload - 重载 items/recipes 并同步到 CraftEngine
  /kubejs list - 列出已加载的自定义物品
  /kubejs info <id> - 查看物品或配方详情
  /kubejs give <玩家> <id> [数量] - 给予自定义物品
  /kubejs validate - 显示最近的加载错误
  /kubejs pack - 显示生成的 CraftEngine 内容包路径
  /kubejs recipes - 列出所有配方
  /kubejs debug craft <id> - 用 1x1 合成输入测试配方匹配
  ```
- **失败看**：帮助里**不应**出现 `selftest`（见 RG-06）；若出现说明有人改了源码但没改本文档。

### JV-02 /kubejs list

- **步骤**：`/kubejs list`
- **预期**：标题 `自定义物品 (13):`，随后每行 ` - <id> [<MATERIAL>] 就绪`（绿色“就绪”）；`kubecraft:halo_alice` / `halo_kei` / `halo_hoshino` 的 material 均为 `NETHERITE_HELMET`。
- **失败看**：出现黄色 `待重载` → CE 还没注册完，等 2 秒再执行；持续“待重载”看 `CraftEngine did not load item <id>`。

### JV-03 /kubejs info（物品路径）

- **步骤**：`/kubejs info kubecraft:halo_alice`
- **预期**：
  ```
  物品 kubecraft:halo_alice
    材质: NETHERITE_HELMET
    模型: <item_model 或 (自动)>
    纹理: archive_halo:item/alice
    平台已注册: true
    预览: NETHERITE_HELMET x1
    平台数据: ceId=kubecraft:halo_alice, itemModel=..., rarity=epic, attrs=11, unbreakable=false
  ```
- **失败看**：`预览失败: ...` → CE 没注册；`attrs=` 与 `halo_chain.yml` 中 `attribute_modifiers` 条数（alice/kei 各 11 条）不一致即为回归。

### JV-04 /kubejs info（配方路径）

- **步骤**：`/kubejs info kubecraft:halo_upgrade_template_duplicate`
- **预期**：注意这条 id **只**是配方名（同名物品不存在），走配方分支：
  ```
  配方 kubecraft:halo_upgrade_template_duplicate
    类型: shaped
    产出: kubecraft:halo_upgrade_template x2
  ```
- **失败看**：若输出物品分支 → 说明有人加了同名物品；输出 `找不到物品或配方` → 配方文件没加载（`/kubejs validate`）。

### JV-05 /kubejs give 边界

- **步骤**：`/kubejs give <玩家> kubecraft:halo_alice 999`
- **预期**：数量被钳到 99，提示 `已给予 <玩家> kubecraft:halo_alice x99`；**随后清包**（`/clear`）再按 EP-03 补发。
- **失败看**：`数量必须是数字。` 是输入非数字的正常提示；`玩家不在线: xxx` 检查玩家名大小写（`getPlayerExact`）。

### JV-06 锻造台右键开 GUI

- **步骤**：把 `光环锻造台` 放在地上，手持任意物品右键它。
- **预期**：
  - 打开一个 **27 格**（3 行 × 9 列）界面，标题 `光环锻造台`；
  - 所有格子先铺**黑色**玻璃板（`BLACK_STAINED_GLASS_PANE`，名字为空格）；
  - 槽位 **10 / 11 / 12 / 15** 是**浅灰**玻璃板，分别带文字：
    - 10 `§7模板槽` + `§8放入光环升级模板`
    - 11 `§7基础槽` + `§8放入下界合金头盔`
    - 12 `§7附加槽` + `§8放入不稳定络合物`
    - 15 `§7结果` + `§8放入正确材料后显示`
  - 槽位 **14** 是箭（`ARROW`），名字 `→`。
- **失败看**：右键无反应 → 日志搜 `CustomBlockInteractEvent` 相关异常；界面格数不对/占位错位 → `HaloForge.java` 的 `SLOT_*` 常量与 `open()`。

> 槽位号含义：这是 27 格界面的“原始槽位号”。第 1 行是 0–8，第 2 行是 9–17，所以 10/11/12 落在第二行第 2/3/4 格，14 为第二行第 6 格，15 为第 7 格。

### JV-07 左键可挖（生存模式）

- **步骤**：切生存模式（`/gamemode survival <玩家>`），空手或任意工具**左键长按**锻造台。
- **预期**：方块可被破坏并**掉落自身**（`loot_table/self`），拾回后仍是 `光环锻造台`。破坏耗时与 `hardness: 2.5` 相符（徒手约 3.75 秒）。
- **失败看**：掉的是原版锻造台/无掉落 → `halo_forge.yml` 的 `loot.template`；完全挖不动 → 右键拦截误判成左键（`HaloForge.onBlockInteract` 只处理 `RIGHT_CLICK`，左键应放行），看日志有无异常。

> **这是已知坑**：`HaloForge` 只在 `RIGHT_CLICK` 时 `setCancelled(true)`，若发现左键也开 GUI，说明 CE 把左键映射成了 RIGHT_CLICK，需要记录 CE 版本。

### JV-08 正确三件套 → 结果槽出现产物

- **步骤**：依次放入 槽10=`光环升级锻造模板`、槽11=`下界合金头盔`（原版）、槽12=`不稳定络合物[alice]`。
- **预期**：槽 15 在下一个 tick 内变成 `alice的光环`（`kubecraft:halo_alice` x1）；三个输入槽物品**原地保留**（此时尚未消耗）。
- **失败看**：结果槽仍是占位 → 三件物品中有一件 id 不匹配（`HaloForge.matches` 对 `minecraft:` 前缀要求“该 stack 不是自定义物品”，所以**用 `/kubejs give` 发的模板不能替换成原版同名模板**）；日志搜 `ItemCreationException`。

### JV-09 点击结果槽完成锻造

- **步骤**：JV-08 状态下点击槽 15。
- **预期**：
  - 聊天栏 `锻造成功: kubecraft:halo_alice`（无颜色）；
  - 背包获得 `alice的光环` x1；
  - 三个输入槽各 **-1**：模板 1→0（槽变回占位）、头盔消失、络合物消失。
- **失败看**：产物没进背包而是掉在脚下（`dropItemNaturally`）= 背包满，属正常兜底；`锻造失败: ...` → `createItem` 失败，查 CE 注册。

### JV-10 模板堆叠时连续锻造

- **步骤**：槽10 放 `光环升级锻造模板` **x2**（右键分堆或直接给 2 个），槽11 头盔、槽12 络合物各 1；点结果槽一次。
- **预期**：第一次产出 1 个光环，模板剩 1（**槽 15 应继续显示**光环，因为模板仍匹配）；再点一次 → 再产出 1 个，模板归 0、槽位回占位。
- **失败看**：第二次点结果槽无产物 → `refresh()` 未重置 `holder.recipe`；模板被整组消耗 → `shrink()` 的 `left <= 0` 分支写错。

### JV-11 shift 左键放入：**不能吞、也不能复制**（高危）

- **步骤**（逐格计数，用 `F3+H` 或悬停看数量）：
  1. 背包放 `光环升级锻造模板` **x5**，`下界合金头盔` **x5**，`不稳定络合物[alice]` **x5**（络合物 `max_stack_size: 1`，可给 5 个占 5 格）。
  2. 在 GUI 内 **shift + 左键** 点击背包里的模板堆叠。
  3. 记录：背包模板数量、槽 10 内数量。
  4. 对头盔、络合物重复。
- **预期**：
  - 槽 10 内为 **1** 个模板；背包模板为 **4** 个（总数守恒 = 5）；
  - 头盔进槽 11、络合物进槽 12，各 1 个，背包各剩 4；
  - 若目标槽已有物品，聊天上方的 actionbar 显示 `对应槽位已经被占用`，且**背包数量不变**。
- **失败看**：
  - **总数变 6（复制）**：`routeIntoSlot()` 里 `event.setCurrentItem(left)` 在**已取消**的 `InventoryClickEvent` 上不生效，而 `holder.inventory.setItem(target, moving.asQuantity(1))` 已经写进去了 → 见附录 C 第 1 条。
  - **总数变 4（吞物品）**：槽内没放进去但背包被减。
  - 两个方向都算失败；日志不会报错，**必须靠计数判据**。

### JV-12 shift 左键点非目标物品

- **步骤**：背包放泥土，shift + 左键点它。
- **预期**：物品**不移动**（原位不动、数量不变），actionbar `这个物品不能放进光环锻造台`。
- **失败看**：泥土进了某个槽 → `targetSlot()` 匹配逻辑回归；无提示 → `player.sendActionBar` 被其它插件覆盖（换纯净环境复测）。

### JV-13 关闭 GUI 退料（不吞物品）

- **步骤**：放入模板 + 头盔 + 络合物（不点结果），直接 `ESC` 关闭。
- **预期**：三件物品**全部**回到背包（原数量），槽位清空；若背包已满，则剩余部分掉落在脚下（`dropItemNaturally`）。
- **失败看**：物品消失 → `onClose` 未触发（基岩端/其它插件强关界面）或 `isPlaceholder` 误判；日志搜 `InventoryCloseEvent` 异常。

### JV-14 占位玻璃板不可被拿取

- **步骤**：对槽 0（黑色玻璃板）、槽 10（浅灰模板占位）分别左键、右键、shift 左键。
- **预期**：占位**永远不会**进入背包或光标；光标无物品时点击占位格只会把占位清成空槽（随后 `refresh` 补回占位）。
- **失败看**：能拿到玻璃板 → `PLACEHOLDER_KEY`（`kubecraft:forge_placeholder`）PDC 写入失败，查 `placeholder()`。

### JV-15 拖拽放入

- **步骤**：手持模板堆叠，在 GUI 内按住左键从槽 10 拖到槽 12（跨输入槽拖拽）。
- **预期**：只有输入槽（10/11/12）接受拖拽；拖到装饰槽/结果槽的拖拽被整体取消；拖拽后结果槽状态与放入内容一致。
- **失败看**：玻璃板被拖走替换 → `onDrag` 的 `rawSlot < SIZE && !isInput(slot)` 取消逻辑；`refresh` 未触发 → `runTask` 未执行。

### JV-16 结果槽防连点

- **步骤**：备好两套材料，**快速双击/连点**槽 15（或用连点器 5 次/秒点 2 秒）。
- **预期**：每次点击最多消耗一套材料、产出 1 个光环；不会出现“消耗 1 套却产出 2 个”。
- **失败看**：产物多于消耗 → `craft()` 与 `refresh()` 之间无锁（当前实现依赖 `shrink` 先改库存，理论安全，需实测确认）。

### JV-17 背包满时产物掉落

- **步骤**：`/clear` 后把背包 36 格塞满（`/give <玩家> minecraft:stone 64` ×36），再执行一次 JV-08 的锻造并点结果。
- **预期**：聊天仍是 `锻造成功: kubecraft:halo_alice`，光环以掉落物形式出现在脚下（`dropItemNaturally`），**不丢失**。
- **失败看**：产物凭空消失 → `craft()` 中 leftovers 处理。

### JV-18 Java 端佩戴光环：属性与 3D 外观

- **步骤**：把 `alice的光环` 装备到头盔位；按 `E` 看角色预览，并看护甲条/属性面板。
- **预期**：
  - 装备成功（`equippable: slot: head`，装备音效 `minecraft:block.respawn_anchor.charge`）；
  - 头顶出现**悬浮光环 3D 模型**（来自 `assets/archive_halo/items/alice.json` 的 `select display_context=head` + `models/item/alice.json` 的 `display.head` 变换）；
  - 护甲值 +8、护甲韧性 +16、攻击力 +7.2、最大生命 +16（`attribute_modifiers` 中 `slot: head` 生效）；
  - 物品栏悬停显示 `alice的光环`（青色下划线）+ lore 两行。
- **失败看**：图标是紫黑格子 → 资源包未发（`/ce feature send-pack <玩家>`）；头顶是下界合金头盔而不是光环 → item model 未生效，查 `resource_pack.missing_item_model` / `已跳过物品 ... 在 ... 上下文中的基岩版展示模型`；属性未变 → `attrs=` 计数（JV-03）。

### JV-19 hoshino 的属性差异（**记录型**）

- **步骤**：装备 `hoshino的光环`，与 JV-18 对比属性面板。
- **预期**：⚠️ **当前内容中 `halo_hoshino` 没有 `attribute_modifiers`（alice/kei 各 11 条）**，所以戴上后**只有护甲材质本体（下界合金头盔）的默认值**，没有 +8 护甲/+16 生命等加成；头顶 3D 光环**仍应显示**（`items/hoshino.json` 存在）。
- **失败看**：若你期望三只光环属性一致，这是**内容缺失**而非代码 bug：`content/items/halo_chain.yml` 的 `halo_hoshino` 段缺 `attribute_modifiers`。记录到问题单，不要当成本次代码回归。

### JV-20 未加载 id 与非法 id 的报错

- **步骤**：
  1. `/kubejs info kubecraft:no_such_item`
  2. `/kubejs info "Bad Name"`
- **预期**：
  1. 红色 `找不到物品或配方: kubecraft:no_such_item`
  2. 红色 `illegal path in id: Bad Name`（`Ids.normalize` 抛出，命令里被捕获后原样输出）
- **失败看**：抛 Java 堆栈到控制台 → 命令层未捕获 `IllegalArgumentException`（回归信号）。

### JV-21 /kubejs debug craft（1x1 判定，含正例）

- **步骤**：
  1. `/kubejs debug craft minecraft:amethyst_block`
  2. `/kubejs debug craft kubecraft:mystery_fragment`
- **预期**：
  1. 绿字 `匹配配方: kubecraft:amethyst_block_to_shards -> minecraft:amethyst_shard x9`（该配方是 1 材料 shapeless，1x1 输入可命中）
  2. 黄字 `1x1 合成输入无匹配配方: PAPER`（`mystery_fragment` 是 3x3 shaped，1x1 不可能命中 —— **这是预期**，不是 bug）
- **失败看**：正例无匹配 → CE 配方没注册（`/kubejs debug recipe kubecraft:amethyst_block_to_shards`）。

### JV-22 /kubejs debug recipe

- **步骤**：
  1. `/kubejs debug recipe kubecraft:halo_alice`
  2. `/kubejs debug recipe kubecraft:nope`
- **预期**：
  1. 绿字 `配方已注册: smithing_transform kubecraft:halo_alice (<serializer>)`
  2. 黄字 `平台没有该配方: kubecraft:nope`
- **失败看**：返回 `配方已注册: error: ...` → CE API 异常，日志搜 `CraftEngine`。

### JV-23 原版锻造台（Java 端）与自定义锻造台的分工

- **步骤**：放一个**原版锻造台**，按原版方式放 模板=`光环升级锻造模板`、基础=`下界合金头盔`、追加=`不稳定络合物[alice]`。
- **预期**：Java 端原版锻造台**应能**显示并产出 `alice的光环`（CE 注册的是 `smithing_transform` 类型，走原版锻造台语义）。两种路径产物必须**完全一致**（同 id、同组件、可堆叠性一致）。
- **失败看**：原版锻造台不认自定义模板 → CE 配方未注册（JV-22 交叉验证）；两路径产物不一致 → 记录并比对 `/kubejs info` 的 `平台数据`。

> 说明：`halo_hoshino` **没有**对应 `smithing_transform` 配方（`content/recipes/halo_chain.yml` 只有 `halo_alice`、`halo_kei`），所以 hoshino **只能靠 `/kubejs give` 发放**。若你期望它可锻造，属内容缺口。

---

## 3. 基岩端

> 基岩端一切结论都必须在**基岩客户端里看到**才算数；服务端日志只能作辅证。

### BE-01 基岩客户端登录

- **步骤**：基岩版 → 服务器 `127.0.0.1:19132` → 用 Floodgate 名登录。
- **预期**：进服成功、无“无法连接”；`<基岩玩家>` 出现在玩家列表；Java 端看到的是带 `.` 前缀的名字。
- **失败看**：日志搜 `Geyser` / `Failed to` / `Floodgate`；`plugins/Geyser-Spigot/config.yml` 的 `bedrock.port: 19132`。

### BE-02 新增物品必须重启才在基岩端出现（**已知坑**）

- **步骤**：
  1. `/kubejs give <基岩玩家> kubecraft:halo_alice 1` → 确认基岩端**看得到**；
  2. 在 `content/items/halo_chain.yml` 里**新增**一个物品（如 `halo_test_new`）；
  3. `/kubejs reload`；
  4. `/kubejs give <基岩玩家> kubecraft:halo_test_new 1`；
  5. 重启服务器后再给一次。
- **预期**：
  - 步骤 3 后日志出现 `New items were added: Bedrock clients only receive them after a server restart, because the Geyser extension reads craftengine.cedata at startup.`
  - 步骤 4：基岩端拿到的是**无贴图的占位/紫黑块或原版纸**（未注册）；
  - 步骤 5：重启后正常显示。
- **失败看**：步骤 5 仍不显示 → `craftengine.cedata` 未更新，检查 CE 的 `generate_bedrock_pack` 步骤；日志搜 `已注册 .* 个自定义物品变体`。

> 结论：**基岩端物品注册只在服务器/Geyser 启动时完成**，`/kubejs reload` 只更新 Java 侧与文件。所以基岩端回归前必须**重启一次**。

### BE-03 /clear + 重新发放（基岩端同样适用）

- **步骤**：`/clear <基岩玩家>`，然后按 EP-03 重新发放三只光环与材料。
- **预期**：基岩端背包里名称、lore、图标与 Java 端一致（同一份 CE 物品定义）。
- **失败看**：基岩端名称是英文/乱码 → CE 基岩包的语言或 `item_name` 解析问题；名称对但图标错 → `resource_pack.bedrock.item.binding` 类日志。

### BE-04 基岩端佩戴头盔 + 3D 外观（**`equippable.asset_id` 已删除**）

- **步骤**：
  1. 基岩端把 `alice的光环` 戴到头盔槽（长按物品 → 装备，或拖到头盔格）。
  2. 切第三人称看头顶。
  3. 检查日志。
- **预期**：
  - **能戴上**（`equippable.slot: head` 在 Java 侧生效，基岩端通过 CE 映射为“可装备头部件”）；
  - 基岩端**不出现** Java 端那种悬浮 3D 光环，头上是**原版头盔的装备层外观**（`equippable` 中已无 `asset_id`，CE 无法生成基岩版盔甲 attachable）；
  - 物品栏/手持图标正常（基岩包里有 `archive_halo:item/alice` 贴图）。
- **失败看**：
  - 日志出现 `已跳过物品 kubecraft:halo_alice 的基岩版盔甲，装备配置为 ...`（CE 的 `resource_pack.bedrock.item.armor_skipped`）→ **这是预期现象**，说明 `asset_id` 删除后基岩盔甲被跳过；
  - 若日志出现 `未找到id为“xxx”的装备`（`invalid_asset_id`）→ 说明 `equippable.asset_id` 又被加回来了，必须删掉；
  - 戴不上 → 基岩端把该物品当成了非装备物品，检查 CE 的物品映射。

> **回归要点**：`halo_chain.yml` 里三只光环的 `equippable` 只应有 `slot` / `equip_sound` / `allowed_entities`，**不能**有 `asset_id`。加回 `asset_id` 会让基岩端装备解析失败（CE 报 `invalid_asset_id`）。

### BE-05 基岩端右键打开锻造台 GUI

- **步骤**：基岩端放置 `光环锻造台`，**点按/长按**它（基岩端右键等价操作）。
- **预期**：打开 27 格界面，标题 `光环锻造台`，槽位布局与 JV-06 完全一致（基岩端会渲染成容器界面，槽号不变）。
- **失败看**：基岩端点按变成“挖掘”（开始破坏动画）→ 基岩端的交互映射被当成左键，记录 CE/Geyser 版本；界面能开但槽位错位 → 基岩端容器渲染差异，记录截图。

### BE-06 基岩端左键挖掘锻造台

- **步骤**：基岩端**长按**锻造台直到破坏。
- **预期**：方块被破坏并掉落 `光环锻造台` 自身，可拾回；不会打开 GUI。
- **失败看**：挖了不掉落 → CE 未把 loot table 应用到基岩端破坏；长按后开 GUI → 交互判定反了（与 BE-05 一起记录）。

### BE-07 基岩端 shift 放入（容器转移）

- **步骤**：基岩端打开 GUI，手持 `光环升级锻造模板`，使用容器的“快速移动”（基岩端是点击物品后的 `移动` / 长按拖拽，不同版本文案不同）。
- **预期**：与 JV-11 相同的守恒判据：进 1 个、背包 -1，**不复制、不吞**。
- **失败看**：基岩端走的是服务端同一个 `InventoryClickEvent`（`MOVE_TO_OTHER_INVENTORY`）路径；若基岩端出现复制/吞物品而 Java 端正常，记录为**基岩端特有的点击序列**问题（Geyser 翻译层差异）。

### BE-08 基岩端工作台合成（`mystery_fragment`）

- **步骤**：基岩端在原版工作台按 3x3 摆：`下界合金锭 / 回响碎片 / 下界之星 / 龙息`（图案见 `content/recipes/halo_chain.yml` 的 `mystery_fragment`：`ERE/RNR/EDE`）。
- **预期**：产出 `神秘碎片` x1（`kubecraft:mystery_fragment`），名称/lore/图标正确。
- **失败看**：配方书里没有、手动摆也不出 → 基岩端配方翻译问题，日志搜 `craftengine` / `geyser`；用 Java 端同图案对照，确认是服务端配方还是基岩翻译问题。

### BE-09 基岩端熔炉（`amber`）

- **步骤**：基岩端熔炉烧 `sand`（`content/recipes/test.yml` 中 `amber_from_smelting`：`minecraft:sand` → `kubecraft:amber`，经验 0.5，时间 100 ticks ≈ 5 秒）。
- **预期**：产出 `Amber`（`kubecraft:amber`，物品名为英文 `<!i><gold>Amber`）x1，耗时约 5 秒；Java 端同样。
- **失败看**：基岩端烧出原版物品或什么都不出 → 熔炼配方未翻译到基岩端；这属于 **CE/Geyser 的配方翻译差异**，请记录而不是改 KubeJS 代码。

### BE-10 基岩端酿造台（无自定义配方，确认不误报）

- **步骤**：基岩端用酿造台做一次原版酿造（如 `下界疣` → `粗制的药水`），再检查是否有任何 KubeJS 药水/酿造配方。
- **预期**：原版酿造**完全正常**；KubeJS **没有** brewing 配方类型（`content/recipes` 只支持 shaped / shapeless / smelting / blasting / smoking / campfire_cooking / stonecutting / smithing_transform），所以酿造台**不应**出现任何自定义产出。
- **失败看**：若自定义物品跑进酿造台 → 一定是有其它插件/数据包；`/kubejs recipes` 中不应出现 brewing 类配方。

### BE-11 基岩端原版锻造台 vs 自定义锻造台（**关键差异**）

- **步骤**：
  1. 基岩端放**原版锻造台**，尝试 模板=`光环升级锻造模板`、基础=`下界合金头盔`、追加=`不稳定络合物[alice]`；
  2. 再放 `kubecraft:halo_forge` 走 JV-08 的流程。
- **预期**：
  - 步骤 1：⚠️ **记录型**。基岩端锻造台 UI 由客户端渲染，自定义模板槽/配方通常**不显示**自定义配方；预期结果是**原版锻造台在基岩端无法产出光环**（或产出后物品 id 不是 `kubecraft:halo_alice`）；
  - 步骤 2：**必定成功**，这是基岩端唯一受支持的锻造路径。
- **失败看**：步骤 1 若“能合出光环”，必须核对产物 id（悬停/给 Java 端 `/kubejs info` 反查）——可能是基岩端把自定义模板映射成了原版模板导致误合。步骤 2 失败但 Java 端成功 → 基岩端 GUI 交互问题（BE-05）。

> 结论：**基岩端必须以 `kubecraft:halo_forge` 为唯一锻造入口**；原版锻造台只作对照记录。

### BE-12 基岩端命令与 tab 补全

- **步骤**：基岩端聊天框输入 `/kubejs `，看补全；再执行 `/kubejs list`、`/kubejs recipes`。
- **预期**：补全列出 `reload/list/info/give/recipes/validate/pack/scripts/debug/help`（按字母序来自 `SUBCOMMANDS`）；`list` 正常输出 13 行；控制台无报错。
- **失败看**：基岩端 `/` 后看不到命令 → Geyser 的命令同步/权限问题；`你没有权限使用该命令。` → 基岩端账号没有 `kubecraft.admin`（默认仅 OP）。

---

## 4. 脚本（`halo_lifesave.js`）

> 脚本逻辑（源码事实）：
> - 监听 `EntityEvents.hurt`（Bukkit `EntityDamageEvent`，`EventPriority.HIGH`，用 `getFinalDamage()`）；
> - 只有 `event.damage >= event.health` 才继续；
> - 按 **`kubecraft:halo_alice` → `halo_kei` → `halo_hoshino`** 的顺序找，找到就用；
> - 查找位顺序：**头盔槽 → 主手 → 副手**（`KubeJSHelper.findItem`）；
> - 触发后：取消伤害 → `setHealth(1.0)` → 5 个效果 → 音效 → 消息 → **消耗找到的那一个**。

### SC-01 /kubejs scripts 预期输出

- **步骤**：`/kubejs scripts`
- **预期**：`脚本: 1 个文件, 1 个事件处理器`（`scripts/` 下只有 `halo_lifesave.js`，它只注册了 1 个 `entity.hurt` 处理器）。
- **失败看**：`脚本引擎未启用。` → `scriptHost` 为 null（Rhino 初始化失败，日志搜 `Could not initialise the script engine`）。

### SC-02 启动期脚本日志

- **步骤**：重启服务器，日志搜 `script`。
- **预期**：`[KubeJS] Loaded 1 script(s), 1 handler(s)`。
- **失败看**：`Script error in halo_lifesave.js` → 脚本语法/API 错误（带堆栈）；`Loaded 0 script(s)` → `scripts/` 目录不对（应为 `plugins/KubeJS/scripts`）。

### SC-03 头盔位触发（alice）

- **步骤**：
  1. 满血戴 `alice的光环`（无其它光环在身上）。
  2. `/damage <玩家> 1000 minecraft:generic`
- **预期**：
  - 玩家**不死**，血量变成 **1**；
  - 收到 `§b邦邦卡邦！光环替你挡下了致命一击`；
  - 播放 `minecraft:block.respawn_anchor.deplete`；
  - 获得 5 个效果：吸收 V（2400 ticks）、瞬间治疗 X（20）、抗性提升 II（1200）、抗火（9600）、生命恢复 V（600）；
  - 头盔槽**清空**（光环被消耗）。
- **失败看**：日志 `[script] lifesave check: <名字> dmg=1000.0 hp=<血量> found=kubecraft:halo_alice@head` 后应有 `[script] halo saved ...`。若只有 `check` 没有 `saved` → `findItem` 没找到（看 `found=none`，说明物品不在头/主手/副手，或 `/kubejs give` 发的 stack 不是 CE 物品）。

### SC-04 主手位触发

- **步骤**：光环拿在**主手**（不戴头盔），`/damage <玩家> 1000 minecraft:generic`。
- **预期**：同上保命成功；**主手**的那 1 个光环被消耗（数量 -1 或整格清空）。
- **失败看**：`found=...@main` 应出现在日志；若 `found=none` 而主手确实有光环 → `idOf` 返回 null（物品不是 CE 物品）。

### SC-05 副手位触发

- **步骤**：光环放**副手**（F 键交换），`/damage <玩家> 1000 minecraft:generic`。
- **预期**：保命成功；副手消耗。
- **失败看**：`found=...@off`；若主手也有光环，按“头盔→主手→副手”顺序应优先主手（见 SC-10）。

### SC-06 三种光环都能触发

- **步骤**：对 `halo_alice` / `halo_kei` / `halo_hoshino` 分别执行一次 SC-03（每次都 `/clear` 后只给 1 个）。
- **预期**：三者**全部**能保命；`found=` 分别是 `kubecraft:halo_alice` / `halo_kei` / `halo_hoshino`。
- **失败看**：hoshino 不触发 → `HALOS` 数组被改；或物品 id 拼错（必须与 `content/items/halo_chain.yml` 的 `halo_hoshino` 完全一致）。

### SC-07 触发后消耗的精确性

- **步骤**：给 1 个光环在头盔位，触发一次；再给 2 个同类光环（分 2 格）分别放头盔/主手，触发一次。
- **预期**：第一次后头盔槽**空**；第二次**只消耗一件**（另一件仍在原槽），不会两件同时消失。
- **失败看**：`KubeJS.consume` 的 `found.slot` 分支；日志 `halo saved ... (head|main|off)` 的槽位与实际消失位置必须一致。

### SC-08 非致命伤害不触发

- **步骤**：满血（20/20）时 `/damage <玩家> 5 minecraft:generic`。
- **预期**：正常扣血，**不消耗**光环、无保命消息、无 `lifesave check` 日志（`damage < health` 直接 return）。
- **失败看**：出现 `[script] lifesave check:` → 说明伤害被算成致命（其它插件改了伤害），记录。

### SC-09 无光环时正常死亡

- **步骤**：`/clear` 后 `/damage <玩家> 1000 minecraft:generic`。
- **预期**：玩家**正常死亡**；日志 `[script] lifesave check: <名字> dmg=1000.0 hp=20.0 found=none`（**这行会打印**，因为它在 `if (!found)` 之前），随后**没有** `halo saved`。
- **失败看**：无任何日志 → `EntityEvents.hurt` 处理器没注册（SC-01）；玩家没死 → 其它插件拦截。

### SC-10 查找优先级：光环种类顺序

- **步骤**：同时持有 `kei的光环`（头盔位）与 `alice的光环`（主手），触发一次。
- **预期**：按 `HALOS` 数组顺序（alice 在前）→ 消耗**主手的 alice**，头盔的 kei **保留**；日志 `found=kubecraft:halo_alice@main`。
- **失败看**：消耗了 kei → `HALOS` 顺序被改或 `findItem` 实现变了。**这条用于锁定“先按种类、后按槽位”这一易错语义**。

### SC-11 查找优先级：槽位顺序（同种光环）

- **步骤**：`/kubejs give <玩家> kubecraft:halo_alice 3`；一个戴头、一个主手、一个副手；触发一次。
- **预期**：消耗**头盔位**那个（`@head`），主手/副手各留 1；再触发 → 消耗主手；再触发 → 消耗副手；第四次触发 → 死亡。
- **失败看**：消耗顺序错 → `findItem` 的 head/main/off 顺序被改。

### SC-12 日志锚点核对

- **步骤**：SC-03 执行后，日志搜 `lifesave` 与 `halo saved`。
- **预期**（格式固定）：
  ```
  [KubeJS] [script] lifesave check: <名字> dmg=1000.0 hp=<触发前血量> found=kubecraft:halo_alice@head
  [KubeJS] [script] halo saved <名字> from 1000.0 damage (head)
  ```
- **失败看**：`hp=` 的值应等于**触发前**的当前血量（戴 alice 时最大生命 36，满血即 36.0）。`dmg` 是 `getFinalDamage()`，可能不等于你输入的 1000（受护甲/伤害类型影响），**不要**拿 1000 硬当判据。

### SC-13 脚本报错隔离（不拖垮服务器）

- **步骤**：
  1. 在 `halo_lifesave.js` 末尾加一行 `this is not js`；
  2. `/kubejs reload`；
  3. 恢复文件，再 `/kubejs reload`。
- **预期**：
  - 步骤 2：日志 `Script error in halo_lifesave.js` + 堆栈；`/kubejs scripts` 变 `0 个文件`（或该文件不计入）；服务器**不崩**、其它功能正常；
  - 步骤 3：恢复为 `1 个文件, 1 个事件处理器`，保命重新可用。
- **失败看**：整个 `/kubejs reload` 抛异常中断 → `ScriptHost.reload()` 的 try/catch 被改坏（`Level.SEVERE "Could not initialise the script engine"`）。

### SC-14 reload 同时重载脚本

- **步骤**：改脚本里保命消息文案 → `/kubejs reload` → 触发一次。
- **预期**：新文案立即生效（`reload` 会调 `reloadScripts()` 并重新 `dispatch("server.loaded")`），无需重启。
- **失败看**：文案没变 → `reloadScripts` 未调用；日志应重新出现 `Loaded N script(s), M handler(s)`。

### SC-15 `/kill` 与虚空伤害（**记录型**）

- **步骤**：戴光环后分别 `/kill <玩家>`、跳到虚空。
- **预期**：⚠️ 记录实际结果。`/kill` 走 `minecraft:generic_kill`，虚空走 `minecraft:out_of_world`，都属于服务端强制致死路径；若脚本取消无效（仍死亡），**属已知限制**，不要当回归失败。
- **失败看**：日志有 `halo saved` 但玩家仍死亡 → 伤害在事件后仍被强制结算，记录该伤害类型。

### SC-16 `death_protection` 组件与脚本叠加（**高危，记录型但必须做**）

- **步骤**：
  1. 戴 `alice的光环`（物品自带 `death_protection` 组件），触发一次，记录：是否消耗光环、血量、效果、日志；
  2. 戴 `hoshino的光环`（**没有** `death_protection` 组件，只靠脚本），同样触发，记录同样项；
  3. 对比两次结果。
- **预期**：
  - `alice`/`kei` 同时具备**原版 `death_protection` 组件**与**脚本**两条保命链路；`hoshino` **只有脚本**。
  - 因此三者行为**可能不一致**：若原版组件先接管，脚本可能看到 `damage < health`（组件已把伤害压回去）而不打印 `lifesave check`，此时光环**不消耗**；只有脚本接管时才消耗。
  - **判据**：`hoshino` 必须 100% 走脚本（有 `lifesave check` + `halo saved` + 消耗）；`alice`/`kei` 记录实际走了哪条链路。
- **失败看**：
  - `alice` 触发后**既不消耗、也不给效果** → 组件与脚本都没生效（严重）；
  - `hoshino` 不触发 → 脚本问题（SC-06）；
  - 想统一行为 → 需要内容/代码决策（删组件或让脚本兼容），**不在本清单范围**，记录到问题单。

---

## 5. 回归（命令、缺口、易回归项）

### RG-01 `/kubejs reload` 输出

- **步骤**：`/kubejs reload`
- **预期**（顺序固定）：
  ```
  正在重载内容...
  重载完成: 13 个物品, 17 个配方
  提示：新增物品需要重启服务器后基岩版客户端才会注册。
  ```
  （第三条仅在有 CraftEngine 时出现；若有内容错误，第二条变黄字 `重载完成(有错误): ...` 并追加红色 ` - <错误>`）
- **失败看**：日志 `[content] <error>`；`Reload already in progress, ignoring request (command)` → 上一次重载还没跑完（见 RG-10）。

### RG-02 reload 后 CraftEngine 侧仍完整

- **步骤**：`/kubejs reload`，等 CE 重载完成（约 2 秒），再看日志与 `/kubejs list`。
- **预期**：`Generated CraftEngine pack 'kubecraft': 13 items, 17 recipes, ...` → `CraftEngine reload finished (later): 13/13 KubeJS items available`；`/kubejs list` 全部“就绪”。
- **失败看**：行尾不是 `13/13` 或出现 `CraftEngine did not load item <id>` → 生成的 pack 有问题。

### RG-03 `/kubejs validate`

- **步骤**：`/kubejs validate`
- **预期**：`内容校验通过，没有错误。`（绿色）
- **失败看**：`内容错误 (N):` + 每条 ` - ...`；对应 `[content]` 日志行。

### RG-04 `/kubejs pack`

- **步骤**：`/kubejs pack`
- **预期**：`CraftEngine 资源包目录: E:\server\plugins\CraftEngine\resources\kubecraft`（绝对路径，与 EP-02 一致）。
- **失败看**：`当前未启用 CraftEngine 桥接。` → CE 未启用（全部基岩用例作废）。

### RG-05 `/kubejs recipes`

- **步骤**：`/kubejs recipes`
- **预期**：`已加载配方 (17):` + 17 行 ` - <id> [<type>]`，其中必须包含：
  - ` - kubecraft:halo_alice [smithing_transform]`
  - ` - kubecraft:halo_kei [smithing_transform]`
  - 且**不应**出现 `kubecraft:halo_hoshino`（无该配方）
- **失败看**：类型显示成 `SHAPED` 大写或空 → `CustomRecipe.type()` 回归；条数不对 → `content/recipes` 改动过。

### RG-06 `/kubejs selftest` —— **当前源码不存在此子命令**

- **步骤**：`/kubejs selftest`
- **预期**：⚠️ 当前 `KubeJSCommand` 的 `switch` 没有 `selftest` 分支（`SUBCOMMANDS` 里也没有），所以命令**落到 `default -> help(sender)`，输出 JV-01 的 9 行帮助**，不会执行任何自检。
- **失败看**：如果你看到的是自检结果而不是帮助，说明源码已接线，请同步更新本文档；如果你看到 `Unknown command` → 命令注销了。

> `/kubejs selftest` 已接线，当前输出 **9 项**（原 7 项 + 标签成员可解析 + 掉落配置可解析），全部通过时输出 `自检: 9/9 全部通过`：
>
> | # | 检查名 | 通过条件 | 失败时的 detail 期望 |
> | --- | --- | --- | --- |
> | 1 | 内容已加载 | `itemCount > 0 && recipeCount > 0` | `<N> items / <M> recipes` |
> | 2 | 错误列表为空 | `lastErrors` 为空 | 所有错误拼成一行 |
> | 3 | 全部物品可生成 | 每个物品 `createItem` 不抛 | `<id>: <原因>` |
> | 4 | 全部配方产物可解析 | 每个配方产物可 `createItem` | `<配方> -> <产物>: <原因>` |
> | 5 | 脚本已加载 | `loadedScripts > 0` | `N 文件 / M 处理器` 或 `无脚本` |
> | 6 | 光环锻造台已注册 | `CraftEngineBlocks.byId(kubecraft:halo_forge) != null` | `kubecraft:halo_forge 已注册` / `缺失` |
> | 7 | 成就数据包已安装 | `world/datapacks/kubecraft_advancements/pack.mcmeta` 是文件 | `ok` / `缺少 pack.mcmeta` |
>
> 本机第 7 项所需的 `E:\server\world\datapacks\kubecraft_advancements\pack.mcmeta` **已存在**，接线后可过。

### RG-07 `/kubejs craft` —— **当前无法通过命令触发**

- **步骤**：`/kubejs craft kubecraft:halo_alice`
- **预期**：⚠️ `KubeJSCommand` 里有 `private void craft(...)`，但 `switch` 没有 `craft` 分支，因此同样落到 `default -> help`，只打印帮助；**不是**“找不到配方”。
- **失败看**：若输出 `找不到配方: ...` 或真的执行了合成 → 源码已改，本文档需更新。另注意 `craft()` 是死代码，任何“用 `/kubejs craft` 测试合成”的计划都不成立。

### RG-08 未知子命令与权限

- **步骤**：
  1. `/kubejs nonsense`
  2. 用一个**非 OP** 玩家执行 `/kubejs list`
- **预期**：
  1. 打印帮助（`default` 分支，不报错）
  2. 红色 `你没有权限使用该命令。`
- **失败看**：`plugin.yml` 的 `permissions.kubecraft.admin.default: op`；权限被其它权限插件改过。

### RG-09 tab 补全

- **步骤**：`/kubejs ` → Tab；`/kubejs give ` → Tab；`/kubejs info kubecraft:h` → Tab。
- **预期**：
  1. 10 个候选，顺序按 `SUBCOMMANDS` 声明：`reload / list / info / give / recipes / validate / pack / scripts / debug / help`；
  2. 在线玩家名；
  3. `kubecraft:halo_alice`、`kubecraft:halo_kei`、`kubecraft:halo_hoshino`、`kubecraft:halo_upgrade_template` 等以 `kubecraft:h` 开头的 id。
- **失败看**：补全为空 → `TabCompleter` 未注册（`registerCommand()`）。

### RG-10 并发重载保护

- **步骤**：连续快速执行 `/kubejs reload` 两次（间隔 <0.5 秒，或用一个命令方块循环）。
- **预期**：第二次可能被拒绝，日志 `Reload already in progress, ignoring request (command)`；两次之后内容仍然正确（`/kubejs list` 全“就绪”）。
- **失败看**：内容和 pack 出现半写状态（物品变少 / CE 报缺文件）→ `reloading` 的 CAS 被改坏。

### RG-11 内容 YAML 语法错误的恢复能力

- **步骤**：
  1. 在 `content/items/halo_chain.yml` 顶部插一行 `  bad indent: [`（制造解析错误）；
  2. `/kubejs reload`；
  3. 还原文件，`/kubejs reload`。
- **预期**：
  1. 聊天：`重载完成(有错误): 0 个物品, 0 个配方`（或物品数明显下降）+ 红色错误行；日志 `[content] <错误>`；`/kubejs validate` 列出同样的错误；
  2. 还原后恢复到 `13 个物品, 17 个配方`，`validate` 通过。
- **失败看**：服务器崩溃/玩家数据异常 → `ContentLoader` 的异常未兜住（回归信号，优先级高）。

### RG-12 CraftEngine 未安装时的兜底（可选，改环境）

- **步骤**：临时把 `plugins/craft-engine-paper-plugin-*.jar` 移走重（或用 `config.yml` 的 `craftengine.enabled: false`）。
- **预期**：`CraftEngine not installed: items fall back to plain Bukkit stacks and Bedrock clients will not get them.`；`/kubejs list` 仍能列出物品；`/kubejs give` 可用（PDC 标记的普通 Bukkit 物品）；`/kubejs pack` 输出 `当前未启用 CraftEngine 桥接。`；日志 `Registered N Bukkit recipes (vanilla fallback)`。
- **失败看**：抛 `NoClassDefFoundError` → 平台隔离（`CraftEngineItemsHolder` 懒加载）被破坏。

### RG-13 旧物品不更新（**最高频误判**）

- **步骤**：
  1. 修改 `content/items/halo_chain.yml` 中 `halo_alice` 的 `name`（例如加个后缀）与某条 `attribute_modifiers` 的 `amount`；
  2. `/kubejs reload`；
  3. 看**已存在于背包**的旧光环；
  4. `/clear` 后 `/kubejs give` 新的一个，再看。
- **预期**：
  3. 旧物品**名称与属性都不变**（这是预期行为，不是 bug —— 组件已在 stack 上固化）；
  4. 新物品显示新名称/新属性。
- **失败看**：**任何测试内容改动后不 `/clear` 就下结论，都会得到假阴性**。请把 EP-03 作为每次回归的第 0 步。

### RG-14 完整冷启动复核（每次发版必做）

- **步骤**：停服 → 启动 → 按 EP-01 核对 4 行日志 → 基岩端登录（BE-01/03/04/05）→ Java 端走一遍 JV-06/08/09 → 脚本走一遍 SC-03。
- **预期**：全部通过；日志无 `SEVERE`/`ERROR`（CE/Geyser 自身的版本提示除外）。
- **失败看**：`logs/latest.log` 里搜 `Exception` / `SEVERE` / `Could not`。

### RG-15 两路径产物一致性

- **步骤**：同一套材料，分别用 ①`kubecraft:halo_forge` GUI、②原版锻造台（Java 端）产出 `alice的光环`。
- **预期**：两个产物 `/kubejs info` 的 `平台数据` 完全一致（`ceId`、`itemModel`、`rarity`、`attrs=11`），可堆叠性一致（`max_stack_size: 1` 所以不可堆叠）。
- **失败看**：`attrs` 不同 → 一个走 CE 物品工厂、一个走原版配方产物的差异，记录到问题单。

---

## 附录 A：源码交叉核对表

本清单中每个“预期”都对应下列源码事实，改动代码后请逐条复核：

| 事实 | 位置 |
| --- | --- |
| 子命令只有 `reload/list/info/give/recipes/validate/pack/scripts/debug/help`（**无 selftest、无 craft**） | `KubeCraftCommand.java:27`、`45-109` |
| 无匹配子命令 → 打印帮助 | `KubeCraftCommand.java:108` |
| `craft(...)` 方法存在但未被 `switch` 调用（死代码） | `KubeCraftCommand.java:209-249` |
| `give` 数量钳制 1–99 | `KubeCraftCommand.java:195` |
| 命令权限 `kubecraft.admin`，无权限提示文案 | `KubeCraftCommand.java:37-40`、`plugin.yml:14-16` |
| `info` 先查物品、再查配方 | `KubeCraftCommand.java:150-176` |
| `debug craft` 只用 1x1 输入测匹配 | `KubeCraftCommand.java:281-314` |
| 锻造台槽位 10/11/12/14/15，界面 27 格 | `HaloForge.java:37-42` |
| 只有 `RIGHT_CLICK` 才 `setCancelled(true)`（左键放行） | `HaloForge.java:52-63` |
| shift 点击被取消后调用 `routeIntoSlot` 放入 1 个并 `setCurrentItem(left)` | `HaloForge.java:147-156`、`176-192` |
| 占位格用 PDC `kubecraft:forge_placeholder` 标记 | `HaloForge.java:43`、`122`、`127-132` |
| 关闭界面把三个输入槽退还给玩家，满则掉落 | `HaloForge.java:231-247` |
| 结果槽点击 → `craft()` → 三个输入各 `shrink` 1 → 背包满则掉落 | `HaloForge.java:158-163`、`305-324` |
| 拖拽只允许输入槽 | `HaloForge.java:212-229` |
| 脚本查找顺序：头 → 主手 → 副手；消耗对应槽位 | `KubeCraftHelper.java:38-71` |
| 脚本致命判定 `event.damage >= event.health`，用 `getFinalDamage()` | `ScriptListener.java:24-33`、`HurtScriptEvent.java:15-19` |
| 保命效果 5 条 / 音效 / 消息 / 消耗 1 | `halo_lifesave.js:36-47` |
| 脚本日志格式 | `halo_lifesave.js:29-30`、`48` |
| 三只光环 id 与 `equippable`（**无 asset_id**） | `halo_chain.yml:129-367` |
| hoshino **无** `attribute_modifiers`、**无** `death_protection` | `halo_chain.yml:354-367` |
| hoshino **无** smithing 配方 | `content/recipes/halo_chain.yml:170-186` |
| `equippable` 允许列表：`slot: head` / `equip_sound` / `allowed_entities` | `halo_chain.yml:142-145`、`250-253`、`358-362` |
| 锻造台方块注册与掉落自身 | `CraftEnginePackWriter.java:274-305` |
| 旧物品不更新 / 新增物品基岩端需重启（日志文案） | `KubeCraftPlugin.java:211-215` |
| reload 输出与物品/配方计数 | `KubeCraftCommand.java:46-64` |
| `selftest` 类存在但未接线 | `selftest/SelfTest.java`（全仓库无 `new SelfTest(`） |

## 附录 B：日志关键字速查

| 关键字 | 含义 / 出现位置 |
| --- | --- |
| `KubeJS enabled:` | 启动完成，含物品/配方数与平台名 |
| `CraftEngine detected:` | CE 桥接已启用 |
| `Generated CraftEngine pack` | 内容包已生成（物品/配方/贴图数） |
| `CraftEngine reload finished (first\|later)` | CE 重载完成，`N/N items available` |
| `CraftEngine did not load item` | 某物品没进 CE（基岩端与 Java 端都会缺） |
| `New items were added: Bedrock clients only receive them after a server restart` | 基岩端新物品要重启 |
| `Reload already in progress` | 并发重载被拒 |
| `[content]` | 内容解析错误 |
| `Registered N Bukkit recipes (vanilla fallback)` | 无 CE 时的兜底注册 |
| `Loaded N script(s), M handler(s)` | 脚本加载结果 |
| `Script error in <file>.js` | 脚本语法/初始化错误 |
| `Script handler failed for event <event>` | 脚本处理器运行期异常 |
| `[script] lifesave check:` | 伤害达到致死线（**无论有无光环都会打印**） |
| `[script] halo saved` | 保命真正触发并消耗 |
| `已注册 .* 个自定义物品变体` | CE/Geyser 侧注册结果（基岩可见性） |
| `已跳过物品 .* 的基岩版盔甲` | CE 跳过基岩盔甲（`asset_id` 缺失后的预期现象） |
| `未找到id为“.*”的装备` | `equippable.asset_id` 又加回来了（必须删） |
| `resource_pack.missing_item_model` | 资源包缺模型文件 |
| `Exception` / `SEVERE` | 兜底排查 |

## 附录 C：最容易回归失败的 3 条

1. **JV-11（shift 左键放入的守恒判据）** —— `HaloForge.onClick` 在 `event.setCancelled(true)` **之后**才调 `routeIntoSlot`，其中 `holder.inventory.setItem(target, ...)` 已把物品放进槽，而 `event.setCurrentItem(left)` 作用在**已取消**的事件上通常不生效。一旦这个假设不成立（或 Bukkit 版本行为变化），后果是**复制物品**（而不是吞物品），且**日志不会报任何错**，只能靠数量守恒发现。测这条必须逐格数数量。
2. **SC-16 / JV-19（alice/kei 与 hoshino 的不对称）** —— `alice`/`kei` 自带 `death_protection` 组件 + 11 条 `attribute_modifiers`，`hoshino` **两者都没有**；而脚本对三者一视同仁。于是同一次“致命伤”在三只光环上可能走两条不同链路（原版组件 vs 脚本），表现成“有时消耗、有时不消耗、属性加成不同”。这既是测试最容易误判的点，也是内容最容易在后续编辑中被“顺手补齐”而破坏的点。
3. **BE-02 / BE-04（基岩端注册与外观）** —— 基岩端物品只在**服务器/Geyser 启动时**注册（`/kubejs reload` 不够），而 `equippable.asset_id` 删除后 CE 会**跳过基岩版盔甲**（日志 `已跳过物品 ... 的基岩版盔甲`）。这两条叠加，导致“改了内容 → 基岩端看不到 / 头上没有光环”极易被当成代码 bug；反过来，谁把 `asset_id` 加回去，基岩端就会直接报 `未找到id为...的装备`。

---

## 用例统计

| 章节 | 用例数 |
| --- | --- |
| 1. 环境准备（EP） | 7 |
| 2. Java 端（JV） | 23 |
| 3. 基岩端（BE） | 12 |
| 4. 脚本（SC） | 16 |
| 5. 回归（RG） | 15 |
| **合计** | **73** |