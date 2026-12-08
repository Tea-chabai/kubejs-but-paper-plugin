# 光环内容包（解压即用）

把本目录覆盖到服务器的 `plugins/KubeJS/` 下，然后执行 `/kubejs reload`。

```text
plugins/KubeJS/
├── content/        # 光环物品、配方、标签、掉落、资源包
└── scripts/halos/  # 光环保命脚本（标签驱动）
```

## 包含

- 9 个光环主线物品：alice / kei / hoshino 光环、神秘碎片、两种锻造模板、三种不稳定络合物
- 12 条光环配方（锻造台类统一走 `kubecraft:halo_forge`）
- 88 条无法破坏升级配方（`ui_only: true`，只在光环锻造台生效，产物带 `unbreakable`）
- `tags.yml`：`kubecraft:halos` 等标签
- `resourcepack/`：光环 3D 模型与贴图
- `scripts/halos/lifesave.js`：任意光环在头盔位/主手/副手时保命并消耗

## 光环锻造台

`kubecraft:halo_forge` 由插件生成（原版锻造台外观），合成表：

```text
神秘碎片  神秘碎片
木板      木板
木板      木板
```

基岩版同样可以右键打开三槽界面。

需要配套的新版 KubeJS 插件。请合并而非直接覆盖已有配置，并在停用旧光环前验证旧物品 ID。
