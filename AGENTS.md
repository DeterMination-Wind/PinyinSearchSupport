# AGENTS.md - PinyinSearchSupport-repo 模组说明

## 文件结构（当前仓库）
```text
PinyinSearchSupport-repo/
|-- .github/
|   \-- workflows/
|       \-- release.yml
|-- Detail.md
|-- dist/
|-- gradlew
|-- src/
|   \-- main/
|       |-- java/
|       \-- resources/
|           \-- bundles/
|-- .gitignore
|-- AGENTS.md
|-- build.gradle
|-- LICENSE
|-- mod.json
|-- README.md
|-- RELEASE_NOTES.md
\-- settings.gradle
```

## 维护约束
- 保持 Java 8 兼容（如本项目包含 Java 源码）。
- 变更优先聚焦性能与可读性，不做无关重构。
- 用户可见文案优先走 bundle/资源文件，不硬编码。

命令操作请使用 PowerShell 7（`pwsh`）。

## 文档索引
- [docs/README.md](docs/README.md)：文档导航（六篇：架构 / 开发 / 发布 / 测试 / 术语表）。
- [docs/architecture.md](docs/architecture.md)：架构总览（入口生命周期、拼音匹配、搜索作用域、更新检查）。
- [docs/development.md](docs/development.md)：开发指南（环境、构建任务、代码风格）。
- [docs/release.md](docs/release.md)：版本与发布（版本号、产物链、CI、Release 资产规则）。
- [docs/testing.md](docs/testing.md)：测试指南（手测清单、Neon 侧回归任务）。
- [docs/glossary.md](docs/glossary.md)：术语表。

## 与 Neon 聚合的关系
- 本仓库是 PinyinSearchSupport 的真源仓库，保持**独立运行形态**：自注册设置分类、自带更新检查。源码中不得出现 `bekBundled` / `bektools` / Neon 引用（用 grep 核查），必须始终可独立构建、独立安装。
- Neon 仓库经 `tools/submods.json`（`localPath = ../PinyinSearchSupport-repo`）同步 `src/main/java/pinyinsearchsupport` 整包；聚合钩子（`bekBundled` 标记、`bekBuildSettings` 设置接管、更新检查收口）由 Neon 侧注入脚本添加在 Neon 副本上，不写回本仓库。改动 `PinyinSearchSupportMod.java` 的结构后，需在 Neon 侧确认注入分支仍然匹配。
- 作用域回归测试 `pinyinScopeContextTest`（`pinyinsearchsupport.ui.PinyinScopeContextTest`）位于 Neon 仓库并挂入其 `test`；改动 `ui/` 作用域相关代码后到 Neon 侧运行。

## 验证与提交
- 提交前至少运行 `.\gradlew.bat compileJava`；涉及产物/打包改动运行 `.\gradlew.bat clean deploy`。本仓库无 `test` 任务。
- 提交信息沿用现有风格：`<type>: <摘要>`（如 `docs:`、`release:`、`perf:`）或 `PinyinSearchSupport: <摘要>`。
- 发布遵循 [docs/release.md](docs/release.md)：tag 只用 `v*`；Release 资产必须有且仅有一个 `.jar`（合并包，含 `classes.dex`），严禁把 `PinyinSearchSupport-android.jar`、桌面中间 jar 或 D8 输入 jar 传上 Release；发布后用 `gh release view <tag> --json assets` 复查。
