# 文档索引

| 文档 | 内容 |
| --- | --- |
| [CONTENT_GUIDE.md](CONTENT_GUIDE.md) | 内容开发指南：目录结构、物品字段、配方类型、标签、掉落、资源包、脚本事件与 Helper |
| [TEST_PLAN.md](TEST_PLAN.md) | 回归测试清单：环境准备、Java 端、基岩端、脚本、回归共 73 条用例 |
| [ROADMAP.md](ROADMAP.md) | 路线图：已完成、进行中、已搁置（基岩版 3D 头盔等）与明确不做的事 |

## 阅读顺序建议

1. 先看仓库根目录的 [README](../README.md)，跑通最小示例；
2. 写内容时查 [CONTENT_GUIDE.md](CONTENT_GUIDE.md)；
3. 改完做回归时按 [TEST_PLAN.md](TEST_PLAN.md) 走；
4. 想知道下一步做什么看 [ROADMAP.md](ROADMAP.md)。

## 约定

- 内容命名空间当前为 `kubecraft`（物品 id 形如 `kubecraft:halo_alice`）；
- 插件显示名为 KubeJS，数据目录 `plugins/KubeJS`，主命令 `/kubejs`；
- 文档里的 id、字段均以源码为准，遇到不一致以源码为准并提 issue。