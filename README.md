# KubeJS（Paper 内容与脚本层）

> 在 Paper 服务端上用 **YAML + JavaScript** 注册自定义物品、配方、标签、掉落与事件，并通过 CraftEngine 把物品同步给基岩版客户端。
> 目标：把 KubeJS 的内容开发体验带到插件服，同时保留基岩版兼容能力。

**状态：早期可用（alpha）**，在 Paper 26.3 + CraftEngine 26.11 + Geyser 2.12.1 上实测通过。

---

## 特性

| 分类 | 能力 |
| --- | --- |
| 物品 | YAML 注册自定义物品：材质、模型、稀有度、属性、不可破坏、装备槽、任意原版组件透传 |
| 配方 | `shaped` / `shapeless` / `smelting` / `blasting` / `smoking` / `campfire_cooking` / `stonecutting` / `smithing_transform`；支持运行时删除原版配方 |
| 标签 | `content/tags.yml` 定义插件级标签，脚本、锻造台、配方都能引用 `#kubecraft:halos` |
| 掉落 | `content/drops.yml`：**叠加**掉落，或 **替换** 原版方块/实体战利品表 |
| 事件 | 15 个 KubeJS 风格事件（方块、物品、玩家、实体） |
| 脚本 | Rhino（与 KubeJS 同源引擎），`plugins/KubeJS/scripts/*.js`，`/kubejs reload` 热重载 |
| 自定义站台 | 光环锻造台 `kubecraft:halo_forge`：右键三槽 GUI，服务端校验配方，基岩端同样可用 |
| 资源包 | 自动同步 `content/resourcepack`，生成 Java 资源包与基岩版 `craftengine.cedata` |
| 成就 | 自动安装成就数据包 |
| 运维 | `/kubejs selftest`（9 项自检）、`validate`、`debug`、`pack` |

---

## 环境要求

| 组件 | 版本 | 必需 |
| --- | --- | --- |
| Paper | **26.3**（Java 25） | ✅ |
| CraftEngine | 26.11 | **自定义方块必需**；仅用物品/配方时可选（降级为原版物品 + Bukkit 配方） |
| Geyser + Floodgate + CE Geyser 扩展 | 2.12.x / 2.2.x / 26.11 | 可选（仅基岩版需要） |
| PlaceholderAPI | 任意 | 可选（物品名/描述占位符） |

---

## 安装

1. 把 `kubejs-0.1.0.jar` 放进 `plugins/`；
2. （可选）安装 CraftEngine 与 Geyser 扩展；
3. 启动服务器，生成 `plugins/KubeJS/`（**插件不内置任何示例内容**，目录初始为空）；
4. 放入自己的 `content/` 与 `scripts/`，执行 `/kubejs reload`。

> 从旧版本升级：首次启动会自动把 `plugins/KubeCraft/` 迁移到 `plugins/KubeJS/`。

---

## 快速开始

### 1. 一个物品

`plugins/KubeJS/content/items/example.yml`

```yaml
items:
  kubecraft:ruby:
    material: minecraft:diamond
    name: "<red>红宝石"
    lore:
      - "<gray>一颗会发光的石头"
    texture: kubecraft:item/ruby
    rarity: RARE
```

### 2. 一个配方

`plugins/KubeJS/content/recipes/example.yml`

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

### 3. 一个脚本

`plugins/KubeJS/scripts/example.js`

```js
ItemEvents.rightClicked('kubecraft:ruby', function (event) {
    KubeCraft.message(event.player, '§d你摸了摸红宝石');
    event.cancel();
});
```

### 4. 生效

```text
/kubejs reload      # 重载 content + scripts
/ce reload all      # CraftEngine 重新生成资源包（插件会自动触发）
```

新增物品后，基岩版需要重启服务器/Geyser 才会注册。

---

## 命令

主命令 `/kubejs`，别名 `/kjs`、`/kubecraft`、`/kc`；权限 `kubejs.admin`（保留 `kubecraft.admin`）。

| 命令 | 说明 |
| --- | --- |
| `/kubejs reload` | 重载内容与脚本 |
| `/kubejs selftest` | 9 项自检：内容、物品、标签、掉落、脚本、方块、成就包 |
| `/kubejs list` | 列出已加载物品 |
| `/kubejs info <id>` | 查看物品/配方详情 |
| `/kubejs give <player> <id> [数量]` | 发放自定义物品 |
| `/kubejs recipes` | 列出所有配方 |
| `/kubejs recipe remove <id>` | 运行时删除配方 |
| `/kubejs tags` | 列出标签与成员 |
| `/kubejs drops` | 列出叠加/替换掉落配置 |
| `/kubejs scripts` | 查看脚本加载数量 |
| `/kubejs pack` | 显示生成的 CraftEngine 内容包路径 |
| `/kubejs validate` | 查看最近的内容加载错误 |
| `/kubejs debug craft|recipe <id>` | 调试配方匹配 |
| `/kubejs help` | 帮助 |

---

## 目录结构

```text
plugins/KubeJS/
├── config.yml
├── content/
│   ├── items/            # 物品定义 *.yml
│   ├── recipes/          # 配方定义 *.yml
│   ├── tags.yml          # 插件级标签
│   ├── drops.yml         # 叠加/替换掉落
│   ├── remove_recipes.yml# 启动时删除的配方
│   └── resourcepack/     # 原样同步进 CraftEngine 资源包
└── scripts/              # Rhino 脚本 *.js
```

---

## 脚本 API

事件（KubeJS 风格）：

```js
ItemEvents.rightClicked(id?, fn)   // 右键物品
ItemEvents.leftClicked(id?, fn)
ItemEvents.crafted(fn)             // 合成完成
ItemEvents.smelted(fn)             // 烧炼取出
ItemEvents.pickedUp(fn)
ItemEvents.dropped(fn)

BlockEvents.broken(fn)             // 破坏方块
BlockEvents.placed(fn)
BlockEvents.rightClicked(fn)
BlockEvents.leftClicked(fn)

EntityEvents.hurt(fn)              // 可取消
EntityEvents.death(fn)

PlayerEvents.tick(fn)              // 只有注册了才会跑
PlayerEvents.joined(fn)
PlayerEvents.death(fn)
PlayerEvents.respawn(fn)
PlayerEvents.chat(fn)

ServerEvents.loaded(fn)
```

事件对象：`player` `entity` `block` `item` `message` `amount`，以及预计算的 `entityType` / `blockType` / `itemType`（形如 `minecraft:zombie`）。可取消事件支持 `event.cancel()`。

> 注意：Paper 的 `Craft*` 实现类是包私有的，Rhino 无法直接调用其接口方法；请用预计算字段和下面的 helper，而不是 `event.entity.getType()`。

Helper（全局 `KubeCraft`）：

| 方法 | 作用 |
| --- | --- |
| `itemId(stack)` | 取自定义物品 id |
| `findItem(player, id)` | 依次查头盔位 → 主手 → 副手 |
| `findTaggedItem(player, tag)` | 同上，但按标签匹配 |
| `hasTag(stack, tag)` | 物品是否属于标签 |
| `consume(player, found, n)` | 扣除找到的物品 |
| `effect(player, id, ticks, amp)` | 药水效果 |
| `sound / message / give` | 音效 / 消息 / 发放 |
| `health / setHealth / entityType / blockType` | 实体与方块辅助 |

---

## 基岩版说明

- CraftEngine 负责生成 `craftengine.cedata`，Geyser 扩展在启动时读取并注册物品；
- 工作台、熔炉、酿造台等**服务端驱动**的站台，自定义配方可用；
- 原版锻造台会校验槽位类型，自定义材料放不进去 —— 因此提供 **光环锻造台** `kubecraft:halo_forge`（右键三槽 GUI）；
- 基岩版 3D 头盔外观暂未实现（`equippable.asset_id` 会启用护甲渲染器，覆盖 3D 模型），详见 [ROADMAP](docs/ROADMAP.md)。

---

## 构建

```bash
./gradlew build        # Linux/macOS
gradlew.bat build      # Windows
```

产物：`build/libs/kubejs-0.1.0.jar`

依赖：`paper-api 26.3`、`craft-engine-core/bukkit 26.11`（`compileOnly`）、Rhino 1.7.15（shaded 并重定位到 `net.kubecraft.libs.rhino`）。

---

## 现成内容包

仓库内提供光环内容包示例：[`examples/halo-content`](examples/halo-content)，覆盖到 `plugins/KubeJS/` 即可使用，包含 9 个光环物品、100 条配方、成就数据包、资源包与保命脚本。

插件本身不打包任何模板资源：`content/` 为空时不会生成任何文件，成就也只在 `content/advancements/` 存在时才安装。

## 文档

- [内容开发指南](docs/CONTENT_GUIDE.md) —— 物品/配方/标签/掉落/资源包/事件全部字段与示例
- [测试清单](docs/TEST_PLAN.md) —— 73 条 Java / 基岩回归用例
- [路线图](docs/ROADMAP.md) —— 已完成 / 进行中 / 已搁置

---

## 已知限制

- **自定义方块重度依赖 CraftEngine**：Paper 没有方块注册 API，没有 CE 就没有光环锻造台和任何自定义方块（原因与降级矩阵见 [CONTENT_GUIDE 第 16 节](docs/CONTENT_GUIDE.md)）；
- 不做流体 / 实体注册（插件服基于原版生物修改即可）；
- 不做客户端脚本与客户端 UI（Paper 没有客户端）；
- CE 自定义物品本质是「原版基底 + 组件」，因此插件级标签不是原版 item tag；
- 基岩版自定义配方只有光环锻造台 GUI 这一条路。

---

## 许可证

[MIT](LICENSE) © 2026 Tea-chabai

### 光环迁移

插件 JAR 不含正式光环的物品、配方、标签和贴图。另装构建产物
kubejs-halo-content-*.zip（或本仓库的 examples/halo-content/），将其
content/ 和 scripts/ 合并到 plugins/KubeJS/，不要覆盖服内自定义配置。
旧数据包或插件的物品 ID 若与新包不同，不会自动转换；切换前用真实旧物品验证并备份旧包。
新版光环脚本使用 PlayerEvents.lethalDamage；未修改的旧内置脚本在加载时自动使用新版，
自定义改过的脚本需手动迁移。

CraftEngine/resources/<pack-name> 专供插件生成，手写配置应放在独立包中或写入
plugins/KubeJS/content/。发现不属于本插件或已手改的输出目录时会拒绝覆盖。
旧目录若拒绝迁移，停服后先把旧目录备份到 CraftEngine 的 resources/ 之外，
把手写内容迁到源目录或独立包，再启动；不要让两个包重复注册同一批物品 ID。
启动时只有包变更或物品仍未注册才触发自动重载。新增基岩物品仍需重启对应服务。
