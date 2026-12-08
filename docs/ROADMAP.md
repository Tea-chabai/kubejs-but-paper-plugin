# KubeJS 路线图

> 最后更新：2026-12-08
> 原则：Java 端优先；基岩端只做「不影响 Java」的兼容，缺失项记录在案，不阻塞主线。

## 已搁置（基岩版专项，等 Java 稳定后再做）

- [ ] **基岩版 3D 头盔外观**：删除 `equippable.asset_id` 后 Java 能显示 3D 模型，但 CE 会跳过基岩版盔甲注册（日志「已跳过物品…的基岩版盔甲」）。
      备选方案：a) 为 CE 写 `equipments` 组件 + 自定义 attachable/geometry；b) 接受基岩端原版头盔外观；c) 基岩端单独用原版材质 + `client_bound_material`。
- [ ] **基岩版自定义配方**：CE 不生成基岩配方；工作台/熔炉/酿造台可用，锻造台走 `kubecraft:halo_forge` GUI。
- [ ] 基岩端物品在服务器/Geyser 启动时注册，`/kubejs reload` 不够——需要重启 Geyser。

## 近期（Java 优先）

> 2026-12-08 Java 端回归全部通过：shift 左键数量守恒、左键可挖、右键三槽 GUI、合成扣材料、3D 头盔外观、保命触发并消耗。

- [x] 配方删除/替换：`content/remove_recipes.yml`（ids / outputs / namespace）
- [x] 自检命令：`/kubejs selftest`（9 项）
- [ ] **修复 shift 左键复制物品**：`HaloForge` 取消事件后 `setCurrentItem` 可能不生效，改为直接写背包槽位
- [x] 光环保命脚本回归：所有光环、头盔位/主手/副手、触发后消耗（2026-12-08 岩浆+火焰实战验证）
- [ ] `halo_hoshino` 属性与描述补齐（定制物品，**不做配方**；保命效果已生效）
- [x] 清理死代码：`/kubejs craft` 的残留方法（已删除）

## 进行中（2026-12-09）

- [x] 移除插件内置模板资源（examples / scripts / advancements 改由内容包提供）

- [x] 主光环脚本拆分到 `scripts/halos/`（脚本加载器支持子目录）
- [x] 88 条 `unbreak_upgrade` 配方迁移到光环锻造台（产物带 `unbreakable` 组件，`ui_only`）
- [x] 光环锻造台合成表：神秘碎片替代铁锭（插件自动写入 CE 方块配置）
- [x] 光环锻造台外观换成无尽锻造台材质（来源：无尽贪婪重生，2026-12-08 游戏内确认）
- [x] 配方 `result.components` 支持（unbreakable）

## 中期（对齐 KubeJS）

- [ ] 标签系统：`content/tags.yml` + 脚本 API，支持 `#minecraft:planks` 这类引用
- [x] 战利品表：`content/drops.yml` 叠加掉落 + 替换原版掉落（2026-12-08 实测通过）
- [x] 事件扩展（2026-12-08 全量实测通过）：`BlockEvents.broken/placed/rightClicked/leftClicked`、`ItemEvents.crafted/smelted/pickedUp/dropped`、`PlayerEvents.death/respawn/chat`、`EntityEvents.death`（2026-12-08，`entity.death` 实测）
- [ ] 物品行为钩子：右键/使用/耐久/攻击的自定义逻辑
- [ ] 方块 DSL：把 `kubecraft:halo_forge` 的硬编码配置改成通用的 `content/blocks/*.yml`
- [x] PlaceholderAPI 软依赖：give 时展开物品名/描述（2026-12-08，未装 PAPI 时自动跳过）

## 长期

- [ ] 能力矩阵：`/kubejs capabilities` 输出当前启用的前置与降级项
- [ ] 无 CE 降级路径实测（vanilla item factory + Bukkit 配方 + 无方块/无基岩）
- [ ] 内容作者文档维护（`docs/CONTENT_GUIDE.md`）
- [ ] 回归清单维护（`docs/TEST_PLAN.md`）

## 明确不做

- 自研方块注册层：Paper 无方块注册 API，真方块必须依赖 CraftEngine 的状态劫持；本项目不自研等价层（详见 CONTENT_GUIDE 第 16 节）
- 流体注册（Paper 无入口）
- 实体注册（插件服基于原版生物修改即可）
- 客户端脚本/UI 渲染（Paper 无客户端）