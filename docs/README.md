# PinyinSearchSupport 文档

拼音搜索支持（PinyinSearchSupport，`pss`）的分类文档。文档以中文为主，功能名保留英文本名，便于与代码和设置界面对照。

## 从哪里开始

| 你是 | 从这里开始 |
| --- | --- |
| 玩家（只想知道怎么用） | [README](../README.md) 与[术语表](glossary.md) |
| 想了解代码怎么组织 | [架构总览](architecture.md) |
| 想改代码 | [开发指南](development.md) 与[架构总览](architecture.md) |
| 准备发版 | [版本与发布](release.md) |
| 改完想验证 | [测试指南](testing.md) |
| 遇到不认识的词 | [术语表](glossary.md) |

## 文档地图

```text
docs/
|-- README.md         本页：文档导航
|-- architecture.md   架构总览：入口生命周期、拼音匹配、搜索作用域、Neon 聚合形态
|-- development.md    开发指南：环境、构建命令、代码风格、调试
|-- release.md        版本与发布：版本号、构建产物链、CI、Release 资产规则
|-- testing.md        测试指南：回归测试归属、按功能手测清单
`-- glossary.md       术语表
```

## 相关文件

- [README.md](../README.md)：项目主页（英文）。
- [RELEASE_NOTES.md](../RELEASE_NOTES.md)：当前版本的中英双语发布说明；CI 会把它原样用作 Release body。
- [AGENTS.md](../AGENTS.md)：仓库维护约束（文件结构、Java 8 兼容、Neon 聚合关系、提交规范）。

## 维护约定

- 架构与开发文档只描述**本仓库的独立运行形态**；并入 Neon 聚合包后的差异统一在 [architecture.md](architecture.md) 的"与 Neon 聚合的关系"一节说明，其他篇章不重复展开。
- 搜索作用域、匹配算法等机制的描述必须与 `src/main/java/pinyinsearchsupport` 下的实际代码一致；改代码先改文档或同一次提交内同步。
- 设置项名称以 `src/main/resources/bundles/bundle*.properties` 的 key 为准（如 `pss-fuzzy`），中文界面名可引 bundle 译文。
