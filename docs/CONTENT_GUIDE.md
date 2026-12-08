# KubeJS 内容开发指南

本文覆盖 `plugins/KubeJS/content` 与 `plugins/KubeJS/scripts` 的全部字段与示例。所有 id、字段均以源码为准。

---

## 1. 三分钟跑通

1. 在 `content/items/example.yml` 写一个物品；
2. 在 `content/recipes/example.yml` 写一个配方；
3. 执行 `/kubejs reload`（插件会自动请求 CraftEngine 重载）；
4. `/kubejs give <玩家> kubecraft:ruby` 验证。

新增物品后，基岩版需要重启服务器/Geyser 才会注册。

---

## 2. 目录结构

```text
plugins/KubeJS/
├── config.yml
├── content/
│   ├── items/              # *.yml，每个文件可含多个物品
│   ├── recipes/            # *.yml，每个文件可含多个配方
│   ├── tags.yml            # 插件级标签
│   ├── drops.yml           # 叠加 / 替换掉落
│   ├── remove_recipes.yml  # 启动时删除的配方
│   ├── advancements/       # 可选：整棵目录写入 world/datapacks/kubecraft_advancements
│   └── resourcepack/       # 原样镜像进 CraftEngine 资源包
└── scripts/                # Rhino 脚本 *.js
```

插件会全量重写 `plugins/CraftEngine/resources/<pack-name>/`，不要手工修改那个目录。

插件不内置任何示例或模板文件：`content/` 与 `scripts/` 初始为空，`content/advancements/` 不存在时也不会安装成就包。

---

## 3. 加载与校验规则

- 扫描 `items/`、`recipes/` 下的 `*.yml`（不递归子目录）；
- 单个条目出错只跳过该条目，其余继续加载；
- 错误写入 `lastErrors`，用 `/kubejs validate` 查看，日志前缀 `[content]`；
- id 规则：`namespace:path`，省略命名空间时使用 `config.yml` 的 `namespace`（默认 `kubecraft`）；
- **未知字段会被静默忽略**，写错字段名不会报错——以本指南和源码为准。

引用解析（配方里的材料、结果）：

1. `#ns:tag` → 标签引用；
2. `ns:name` → 按命名空间解析；
3. 裸名 → 先查自定义物品，再查原版材质。

---

## 4. 物品字段

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `material` | string | 原版基底材质，默认 `paper`，如 `minecraft:diamond` |
| `name` | string | 显示名，支持 `§` 与 MiniMessage 风格颜色 |
| `lore` | list | 描述行 |
| `item_model` | string | 1.21.4+ 物品模型 id，如 `archive_halo:alice` |
| `texture` | string | 贴图路径，裸名会补 `item/`，带命名空间需写全 |
| `custom_model_data` | int | 旧版 CMD |
| `max_stack_size` | int | 堆叠上限 |
| `unbreakable` | bool | 无法破坏 |
| `glint` | bool | 附魔光效 |
| `enchantments` | map | `enchantment: level` |
| `tags` | list | 原版物品标签（写入 CE 数据） |
| `fuel_time` | int | 燃料燃烧时长 |
| `components` | map | 原版数据组件透传（如 `equippable`、`attribute_modifiers`） |
| `craftengine` | map | 透传给 CraftEngine 的额外字段（`model`、`settings` 等） |

### 最小物品

```yaml
items:
  kubecraft:ruby:
    material: minecraft:diamond
    name: "<red>红宝石"
```

### 带模型与组件

```yaml
items:
  kubecraft:halo_alice:
    material: minecraft:netherite_helmet
    name: "<aqua>alice的光环"
    lore:
      - "<gray>戴上它，似乎不会被轻易击倒"
    item_model: archive_halo:alice
    texture: archive_halo:item/alice
    rarity: EPIC
    components:
      equippable:
        slot: head
        equip_sound: minecraft:block.respawn_anchor.charge
        allowed_entities: minecraft:player
      attribute_modifiers:
        - type: minecraft:max_health
          amount: 4
          operation: add_value
          slot: head
```

> 3D 头盔注意：`equippable.asset_id` 一旦存在，Java 会用护甲渲染器覆盖 3D 模型；要在头上显示 3D 模型就不要写 `asset_id`。

---

## 5. 配方

通用字段：

| 字段 | 说明 |
| --- | --- |
| `type` | `shaped` / `shapeless` / `smelting` / `blasting` / `smoking` / `campfire_cooking` / `stonecutting` / `smithing_transform` |
| `result` | `{ id, count }` |
| `experience` | 烧炼经验（可选） |
| `time` | 烧炼时间（可选） |
| `category` / `group` | 配方书分类与分组（可选） |

### shaped

```yaml
recipes:
  kubecraft:ruby_block:
    type: shaped
    pattern:
      - "RRR"
      - "RRR"
      - "RRR"
    ingredients:
      R: kubecraft:ruby
    result:
      id: kubecraft:ruby_block
      count: 1
```

### shapeless

```yaml
recipes:
  kubecraft:ruby_from_block:
    type: shapeless
    ingredients:
      - kubecraft:ruby_block
    result:
      id: kubecraft:ruby
      count: 9
```

### 烧炼 / 切石

```yaml
recipes:
  kubecraft:amber_from_smelting:
    type: smelting
    ingredient: minecraft:amethyst_shard
    experience: 0.3
    time: 200
    result:
      id: kubecraft:amber
      count: 1

  kubecraft:stonecutting_demo:
    type: stonecutting
    ingredient: minecraft:stone
    result:
      id: kubecraft:ruby
      count: 1
```

### smithing_transform（光环锻造台）

```yaml
recipes:
  kubecraft:halo_alice:
    type: smithing_transform
    template: kubecraft:halo_upgrade_template
    base: minecraft:netherite_helmet
    addition: kubecraft:unsafe_compound_alice
    result:
      id: kubecraft:halo_alice
      count: 1
```

`template` / `base` / `addition` 都支持 `#tag` 引用，例如 `#kubecraft:halo_templates`。

`ui_only: true` 的配方不会注册到 CraftEngine，只在自定义站台（光环锻造台）里生效：

```yaml
recipes:
  kubecraft:unbreak_bow:
    type: smithing_transform
    ui_only: true
    template: kubecraft:unbreak_upgrade_template
    base: minecraft:bow
    addition: kubecraft:unsafe_compound_unbreak
    result:
      id: minecraft:bow
      components:
        unbreakable: {}
```

光环锻造台的合成表由插件自动写入 CraftEngine 方块配置：

```text
神秘碎片  神秘碎片
木板      木板
木板      木板
```

---

## 6. 资源包

两条路径：

1. `content/resourcepack/`：整棵目录镜像进 CraftEngine 包，适合 `assets/<ns>/items|models|textures|equipment` 全套资源；
2. 物品的 `texture:` / `item_model:` 字段：插件按约定帮你在包里生成映射，并复制 PNG。

路径约定：

- `texture: ruby` → `assets/<ns>/textures/item/ruby.png`
- `texture: archive_halo:item/alice` → `assets/archive_halo/textures/item/alice.png`
- `item_model: archive_halo:alice` → 复制 `assets/archive_halo/items/alice.json` 与 `models/item/alice.json`

缺失贴图会生成占位图，日志会提示。

---

## 7. 基岩版限制

- 工作台 / 熔炉 / 烟熏 / 高炉 / 营火 / 酿造台：服务端驱动，自定义配方可用；
- **原版锻造台**：客户端校验槽位类型，自定义材料放不进去 → 用光环锻造台 `kubecraft:halo_forge`；
- 新增物品必须在服务器/Geyser 启动时注册，`/kubejs reload` 不够；
- 基岩版 3D 头盔外观暂未实现，详见 [ROADMAP](ROADMAP.md)。

---

## 8. 生效流程

| 改动 | 需要做什么 |
| --- | --- |
| 只改脚本 | `/kubejs reload` |
| 改物品/配方/标签/掉落 | `/kubejs reload` → 等 CE reload 完成 |
| 新增物品（要上基岩） | 重启服务器 |
| 改资源包素材 | `/kubejs reload` 后 CE 重新打包 |

旧物品不会自动更新：物品 NBT 在发放时就固化了，改定义后需要重新 give。

---

## 9. 排错

| 现象 | 排查 |
| --- | --- |
| `给与失败: 未知物品` | id 未加载，`/kubejs list` 对照 |
| 物品没有模型/贴图 | 看日志 `无法生成…`，检查 `texture`/`item_model` 路径 |
| 配方不生效 | `/kubejs debug recipe <id>`，再看 `/kubejs validate` |
| 脚本没跑 | `/kubejs scripts` 看加载数，日志搜 `Script error` / `Script handler failed` |
| 基岩端看不到新物品 | 重启服务器/Geyser |

---

## 10. 命令速查

```text
/kubejs reload | selftest | list | info <id> | give <player> <id> [n]
/kubejs recipes | recipe remove <id> | tags | drops | scripts
/kubejs pack | validate | debug craft|recipe <id> | help
```

---

## 11. 标签（KubeJS tags）

KubeJS 的标签是**插件级逻辑标签**，用于把多个自定义物品归成一组，供脚本和锻造台配方引用。它不是原版 item tag（CE 自定义物品本质是原版基底 + 组件，没有独立注册 id）。

`content/tags.yml`：

```yaml
tags:
  kubecraft:halos:
    - kubecraft:halo_alice
    - kubecraft:halo_kei
    - kubecraft:halo_hoshino
  kubecraft:halo_templates:
    - kubecraft:halo_upgrade_template
    - kubecraft:unbreak_upgrade_template
```

用法：

- 脚本：`KubeCraft.findTaggedItem(player, 'kubecraft:halos')`、`KubeCraft.hasTag(item, tag)`；
- 锻造台配方：`template` / `base` / `addition` 写 `#kubecraft:halo_templates`；
- 命令 `/kubejs tags` 查看，`selftest` 会校验成员都已注册。

---

## 12. 脚本事件

脚本放在 `plugins/KubeJS/scripts/*.js`：

```js
ItemEvents.rightClicked('kubecraft:halo_alice', function (event) { ... });
EntityEvents.hurt(function (event) { ... });
```

| 事件 | 触发时机 | 可用字段 |
| --- | --- | --- |
| `ItemEvents.rightClicked(id?, fn)` | 右键空气/方块且手上有物品 | `player` `item` `block` `hand` |
| `ItemEvents.leftClicked(id?, fn)` | 左键 | `player` `item` `block` `hand` |
| `ItemEvents.crafted(fn)` | 完成一次合成 | `player` `item`（产物） |
| `ItemEvents.smelted(fn)` | 从熔炉取出产物 | `player` `item` `amount` |
| `ItemEvents.pickedUp(fn)` | 玩家捡起物品 | `player` `item` |
| `ItemEvents.dropped(fn)` | 玩家丢弃物品 | `player` `item` |
| `BlockEvents.broken(fn)` | 破坏方块 | `player` `block` |
| `BlockEvents.placed(fn)` | 放置方块 | `player` `block` |
| `BlockEvents.rightClicked(fn)` / `leftClicked(fn)` | 右键/左键方块 | `player` `block` `item` |
| `EntityEvents.hurt(fn)` | 实体受伤 | `entity` `damage` `health` `cancel()` |
| `EntityEvents.death(fn)` | 实体死亡 | `entity` |
| `PlayerEvents.tick(fn)` | 每 tick（注册后才跑） | `player` |
| `PlayerEvents.joined/death/respawn(fn)` | 加入/死亡/重生 | `player` |
| `PlayerEvents.chat(fn)` | 玩家聊天 | `player` `message` |
| `PlayerEvents.lethalDamage(fn)` | 玩家将受到致命伤害（Java 侧预过滤：仅玩家、伤害 ≥ 当前血量） | `entity` `damage` `health` `cancel()` |
| `ServerEvents.loaded(fn)` | 脚本加载完成 | — |

字段说明：

- `entity` `player` `block` `item` 是 Bukkit 对象；`message` 字符串，`amount` 数字；
- 事件对象预计算 `entityType` / `blockType` / `itemType`（如 `minecraft:zombie`）；
  **优先用这三个字段**，不要用 `event.entity.getType()`：Paper 的 `Craft*` 实现类是包私有，Rhino 反射拿不到接口方法；
- `cancel()` 仅对可取消事件有效；
- Helper：`KubeCraft.health/setHealth/entityType/blockType/message/sound/effect/itemId/findItem/findTaggedItem/hasTag/consume/give`。

热重载：`/kubejs reload`，`/kubejs scripts` 查看数量。

---

## 13. 额外掉落（drops.yml）

```yaml
# 叠加（保留原版掉落）
blocks:
  minecraft:coal_ore:
    - item: kubecraft:ruby
      chance: 0.5
      count: 1
entities:
  minecraft:skeleton:
    - item: kubecraft:mystery_fragment
      chance: 0.5
      count: 1

# 替换（清空原版掉落，只掉下面配置）
replace:
  blocks:
    minecraft:stone:
      - item: kubecraft:mystery_fragment
        count: 2
  entities:
    minecraft:zombie:
      - item: kubecraft:ruby
        count: 1
```

- `item` 支持 `kubecraft:*` 与 `minecraft:*`；
- 替换实现：方块 `setDropItems(false)`，实体 `getDrops().clear()`；
- 服务端执行，Java 与基岩表现一致；
- `/kubejs drops` 查看，`selftest` 校验掉落物品可解析。

---

## 14. PlaceholderAPI（可选）

声明为 `softdepend`：

- 装了 PAPI：`/kubejs give` 发出的物品，名称与 lore 里的 `%placeholder%` 按目标玩家展开；
- 没装：原样保留，插件照常工作。

实现位于 `net.kubecraft.util.Placeholders`，反射调用，编译不依赖。

---

## 15. 未能支持的

- 流体 / 实体注册（Paper 无注册表入口）；
- 客户端脚本与客户端 UI；
- 原版 item tag（CE 自定义物品没有独立 id）；
- `result.components` 已支持：目前会应用 `unbreakable`，其它组件解析后忽略。

## 16. 自定义方块与 CraftEngine 的关系（重要）

**自定义方块重度依赖 CraftEngine，没有 CE 就没有自定义方块。**

原因：Paper 插件没有“注册新方块”的 API。CE 能做到，是因为它劫持了原版方块的未使用状态（例如 note_block 的 state），再通过 NMS 挂上自定义模型、碰撞和交互。自己实现等价层等于重写 CE 的方块状态分配器，且需要跟随每个 Minecraft 版本逆向，因此本项目不做。

具体影响：

| 场景 | 有 CraftEngine | 没有 CraftEngine |
| --- | --- | --- |
| 光环锻造台 `kubecraft:halo_forge` | 可用（方块 + GUI） | **不可用**，`/kubejs selftest` 该检查项会失败 |
| 其它自定义方块 | 通过 CE 方块配置注册 | 不可用 |
| 自定义物品 | 完整（模型/贴图/基岩数据） | 降级为原版材质 + PDC 标记，无自定义模型 |
| 配方 | CE 注册 | Bukkit 原版配方（Java 可用） |
| 基岩端 | 物品与方块都同步 | 无 |
| 标签 / 掉落 / 脚本 / 事件 | 不受影响 | 不受影响 |

约定：

- 方块配置由插件生成到 `plugins/CraftEngine/resources/<pack-name>/configuration/blocks/`，该目录**归插件所有**；
- 不要往这个生成目录里手写内容；发现手改或外来包时，插件会把旧包备份为 `<pack-name>.bak-<时间戳>` 再接管；
- 需要自己的方块包时，请放到 CraftEngine 的独立资源包里，不要和生成包重名；
- 基岩端的方块外观由 CE 的基岩打包流程生成，Java 端换了模型后基岩端需要重启服务器/Geyser 才会更新。

