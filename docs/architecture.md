# 架构总览

改 `src/` 下的任何代码前先读本文。PinyinSearchSupport 在游戏内搜索框提供拼音匹配：输入全拼、首字母甚至模糊拼音即可命中中文条目，无需切换输入法。它是纯客户端模组，不修改游戏内容；所有触碰 UI 的路径都必须能安全回退到原版搜索。

## 功能速览

- **拼音匹配**：四级匹配通道（原文 / 全拼 / 首字母 / 逐字读音回溯），支持多音字与模糊拼音（`MatchEngine`）。
- **搜索作用域**：自动识别场景中的搜索框，定位其结果面板并接管过滤；作用域不明确时交回原版（`FieldDispatcher` + `ScopeTree`）。
- **专项适配**：蓝图对话框（`SchematicsAdapter`）与星球界面区域列表（`SectorListAdapter`）走专用过滤路径。
- **更新检查**：启动后按间隔查询 GitHub Release，弹窗或 Toast 提示并可直接下载安装（`GithubUpdateCheck`）。

## 入口与生命周期

唯一入口是 `mod.json` 声明的 `main`：`pinyinsearchsupport.PinyinSearchSupportMod`（无 `mainX`；`hidden: true`）。生命周期集中在 `ClientLoadEvent`：

1. `headless` 直接返回（服务器不加载任何 UI 逻辑）。
2. `GithubUpdateCheck.applyDefaults()` 写入更新检查设置的默认值。
3. `registerSettings()`：通过 `ui.settings.addCategory("@pss.category", Icon.zoom, ...)` 注册**独立的设置分类**（独立形态标志，见下文聚合一节）。
4. `dispatcher.scan()` 立即扫描一次场景树，随后 `Timer.schedule(dispatcher::scan, 0.25f, 0.5f)` 以 0.5s 周期重扫，捕捉界面切换产生的新搜索框、清理已销毁的。
5. `GithubUpdateCheck.checkOnce()`：每 6 小时最多发起一次更新检查。

## 核心类与数据流

| 类 | 职责 |
| --- | --- |
| `match.PinyinIndex` | 汉字→拼音档案 `Profile`（原文/小写/全拼/首字母/逐字读音 `tokens`），基于 pinyin4j，缓存上限 2048 条 |
| `match.MatchEngine` | 四级匹配判定，入参 `MatchOptions(fuzzy, initials, heteronym)` |
| `ui.FieldDispatcher` | 扫描识别搜索框、代理原版监听、防抖、分流到各适配器 |
| `ui.ScopeTree` | 搜索作用域的捕获（`Context`）与结果面板定位（`StructuralScore`），三种布局重排 |
| `ui.SearchTextExtractor` | 从 Label/Button/Group/Tooltip 提取可见文本，带缓存（每次过滤前失效） |
| `ui.CellSnapshot` | 反射快照 `Cell` 布局属性，过滤重排后恢复（pad、colspan 等） |
| `ui.FieldTextProxy` | 反射临时清空 `TextField` 的 text/cursor/selection，触发原版重建后还原 |
| `ui.SchematicsAdapter` | 蓝图对话框专用：反射 `SchematicsDialog` 的 `searchField/search/rebuildPane/firstSchematic`，清空原版搜索词重建后按 `Schematic.name()` 过滤卡片 |
| `ui.SectorListAdapter` | 星球界面（`PlanetDialog`）区域列表专用：按 `Sector.name()` 与 `preset.localizedName` 过滤重建 |
| `GithubUpdateCheck` | GitHub Release 更新检查、镜像下载、自动安装重启 |

一次输入的数据流：

```text
定时 scan() ──► isSearchField 识别 ──► attach（摘走原版 ChangeListener 存 vanillas，挂 proxy）
                                              │
输入变化 ──► onChange ──► 防抖 delayMs(默认120) ──► runFilter
                                              │
   ┌──────────────────────────────────────────┼──────────────────────────────┐
   │ 排除/分流                                  │                              │
   │ · 功能关闭 / mods 浏览器搜索框 → 原版       │ 通用路径：                    │
   │ · 区域列表 → SectorListAdapter（先放行原版  │ FieldTextProxy 置空输入框      │
   │   监听再自行过滤重建）                      │ → 触发原版监听重建完整列表      │
   │ · 蓝图 → SchematicsAdapter                │ → ScopeTree.locate 唯一最佳    │
   │                                           │   结果面板 → postFilter 重排    │
   └──────────────────────────────────────────┴──────────────────────────────┘
                                              │ 任一步作用域失效/异常
                                              ▼
                                        fireVanilla 交回原版
```

## 拼音匹配（match 包）

`MatchEngine.accepts(rawText, query, opts)` 依次尝试：

1. **原文包含**：查询串与原文小写直接比较（输入中文原文也走这条）。
2. **全拼包含**：查询不含 CJK 时，与全拼串 `pinyinFull` 比较。
3. **首字母包含**：`initials` 通道仅对 2~8 字符的查询生效（避免误报）。
4. **逐字回溯（walk）**：开启 heteronym 或 fuzzy 时，对逐字读音 `tokens` 做带回溯的对齐匹配，可跳过装饰字符（如 `·`）。模糊规则：查询的 `z/c/s` 可匹配读音的 `zh/ch/sh`；读音末尾 `n` 后的 `g`（ang/eng/ing 等）可省略。

`PinyinIndex` 用 pinyin4j 生成档案：小写、无调、`WITH_V`；多音字保留全部去重读音；缓存满 2048 条时整表清空（防无限增长）。

## 搜索作用域（ui.ScopeTree）

- **Context.capture**：从输入框向上找所属 `Dialog`（找不到则找带 `ScrollPane` 的局部容器），记录场景、根容器、原始父容器与**全局边界**。`ui.hudGroup` / `ui.menuGroup` 是硬边界：只用来界定局部区域，永远不能自身成为作用域（这是 v2.3.2 修复编辑器 HUD 搜索的关键）。
- **Context.isActive**：校验场景一致、输入框未被重挂载、父链可见、键盘/滚动焦点仍在作用域内。
- **locate**：枚举作用域内所有 `ScrollPane`，用 `StructuralScore`（输入框深度 → 总深度 → 方向惩罚 → 兄弟间距）挑选结果面板；**唯一最低分才接管，平票即放弃**，宁可不生效也不过滤错列表。
- **SubScope.filter**：按 `LayoutMode`（LIST / GRID / SECTIONED）重排结果表：GRID 重排列数、SECTIONED 保留小节标题行；无匹配时插入 `@none.found`；过滤后保持滚动位置。

## 设置系统

设置项直接注册在模组自己的分类下（`@pss.category`，中文界面名"拼音搜索"）：

| 设置 key | 含义 | 默认 |
| --- | --- | --- |
| `pss-enabled` | 启用拼音搜索 | 开 |
| `pss-fuzzy` | 模糊拼音（z/c/s、ang/an 等） | 开 |
| `pss-initials` | 首字母匹配 | 开 |
| `pss-heteronym` | 多音字匹配 | 开 |
| `pss-delay-ms` | 搜索延迟（ms） | 120（可调 0~1500） |
| `pss-updatecheck` | 检查更新 | 开 |
| `pss-updatecheck-dialog` | 弹窗提示（关闭则 Toast） | 开 |

用户可见文案全部走 `src/main/resources/bundles/` 下三份 bundle：`bundle.properties`（英）、`bundle_zh_CN.properties`、`bundle_zh_TW.properties`。

## 更新中心（GithubUpdateCheck）

- 查询 `api.github.com/repos/DeterMination-Wind/PinyinSearchSupport/releases`，失败回退抓取 `raw.githubusercontent.com` 上的 `mod.json` 版本号。
- 版本比较按数字段解析（`normalizeVersion` 去掉 tag 的 `v` 前缀），所以 tag 必须是 `vX.Y.Z` 数字形态。
- 更新对话框区分正式版/预览版、可查看发布说明、选择资产下载；桌面默认选 `.zip`、安卓默认选 `.jar`；可选 `ghfile.geekertao.top` 镜像前缀；下载完成后自动 `importMod` 并重启。
- "忽略此版本"记录到 `pss-updatecheck-ignore`。

## 与 Neon 聚合的关系

本仓库是 PinyinSearchSupport 的**真源仓库（独立形态）**；Neon 聚合模组通过同步机制并入它：

- Neon 仓库的 `tools/submods.json` 以 `localPath = ../PinyinSearchSupport-repo` 指向本仓库，`src/main/java/pinyinsearchsupport` 整包同步。
- 聚合钩子只在 **Neon 侧的注入副本**上存在：Neon 中的 `PinyinSearchSupportMod` 额外带有 `public static boolean bekBundled` 与 `bekBuildSettings(...)`，聚合态下跳过自建设置分类（改由 Neon 总设置页接管）、跳过自带更新检查（改由 Neon 更新中心收口）。**本仓库源码不含 `bekBundled` / `bektools` / Neon 引用**（可用 grep 核查），必须保持可独立构建、独立安装。
- 回归测试 `pinyinScopeContextTest`（主类 `pinyinsearchsupport.ui.PinyinScopeContextTest`，覆盖"拼音搜索的场景作用域：哪些界面生效"）位于 **Neon 仓库**（`Neon/build.gradle` 注册的 JavaExec 任务，挂入 `test`）。本仓库没有测试源码；改动 `ui` 作用域相关代码后应到 Neon 侧跑该任务。

## 目录速查

```text
src/main/java/pinyinsearchsupport/
|-- PinyinSearchSupportMod.java   入口：生命周期、设置分类
|-- GithubUpdateCheck.java        更新检查与下载安装
|-- match/
|   |-- PinyinIndex.java          拼音档案与缓存
|   `-- MatchEngine.java          四级匹配
`-- ui/
    |-- FieldDispatcher.java      扫描/识别/防抖/分流
    |-- ScopeTree.java            作用域捕获与结果面板定位、重排
    |-- SearchTextExtractor.java  可见文本提取
    |-- CellSnapshot.java         Cell 属性快照
    |-- FieldTextProxy.java       输入框内容临时置换
    |-- SchematicsAdapter.java    蓝图对话框适配
    `-- SectorListAdapter.java    星球区域列表适配
src/main/resources/bundles/       bundle*.properties（英/简中/繁中）
```

`dist/` 与 `settings.gradle` 是 gitignore 的本地文件（构建产物副本、编译期本地 Mindustry jar 替换），不属于仓库内容。

## 设计约束（务必保持）

- 纯客户端：不要求服务器安装，不修改游戏内容。
- **一切触碰皆可失败**：作用域不明、反射不可用、监听异常都必须回退原版行为，绝不向原版流程抛异常。
- 反射仅限 Mindustry 内部成员（`SchematicsDialog`、`TextField`、`Cell`），失败后置单向 `unavailable` 开关，本次会话不再重试。
- Java 8 字节码（安卓兼容），不得使用 Java 9+ API。
- 用户可见文案一律走 bundle，不硬编码（更新对话框内的中文提示语为历史遗留，新文案请进 bundle）。
