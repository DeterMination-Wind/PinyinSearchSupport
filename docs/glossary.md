# 术语表

按主题归类的 PinyinSearchSupport 术语。每条说明它在本模组语境下的准确含义。

## 功能与匹配

### 拼音搜索（Pinyin Search）
在游戏内搜索框输入拼音来匹配中文条目的能力，无需切换输入法。由 `FieldDispatcher` 接管搜索框、`MatchEngine` 判定匹配。

### 拼音档案（Profile）
`PinyinIndex.Profile`：一段文本的预计算拼音数据——原文、小写、全拼串（`pinyinFull`）、首字母串（`initials`）与逐字读音数组（`tokens`）。构建后缓存（上限 2048 条）复用。

### 全拼 / 首字母（initials）
两种匹配通道：全拼要求查询串连续出现在全拼串中；首字母只取每个字读音的首字母（如 `gc` 匹配"工厂"），仅对 2~8 字符查询启用以避免误报。

### 多音字匹配（heteronym）
对多音字尝试所有可能读音（如"重"的 zhong/chong）。开启后逐字回溯会遍历每个字的全部候选读音。

### 模糊拼音（fuzzy）
放宽普通话发音近似：查询的 `z/c/s` 可匹配读音的 `zh/ch/sh`；读音末尾 `n` 之后的 `g`（ang/eng/ing 等）可省略。只影响匹配范围，不改写显示文本。

### 逐字回溯（walk match）
把文本拆成逐字读音序列后，从每个起点尝试与查询串对齐的带回溯匹配，可跳过装饰字符（如 `·`）。是多音字/模糊匹配的底层实现。

### 原文通道
查询串包含 CJK 或直接命中原文小写时的匹配路径；查询含汉字时不走拼音通道。

## 搜索作用域

### 搜索作用域（scene scope）
"某个搜索框 + 它所属的局部 UI 区域 + 它的结果面板"三者的绑定关系。作用域有效才接管过滤；界面切换、重挂载、焦点丢失都会使作用域失效并回退原版。

### Context
`ScopeTree.Context`：作用域的环境快照——场景、根容器（所属 Dialog 或局部容器）、原始父容器与全局边界。`owns()` 判定元素归属，`isActive()` 判定作用域当前是否可用。

### 全局边界（hudGroup / menuGroup）
Mindustry 的两个全局 UI 组。它们只能作为作用域的**边界**（界定局部区域范围），自身永远不能成为作用域——否则编辑器 HUD 等界面的结果面板会定位到全局层导致误过滤（v2.3.2 修复）。

### StructuralScore
从输入框到候选结果面板的结构距离评分：输入框深度 → 总深度 → 方向惩罚 → 兄弟间距。取唯一最低分者接管；**平票视为歧义，放弃接管**，宁可不生效也不过滤错列表。

### 布局模式（LayoutMode）
结果表重排策略：`LIST`（逐行）、`GRID`（按检测出的列数重排网格）、`SECTIONED`（保留小节标题行，标题下无匹配项时整节隐藏）。

### CellSnapshot
对 Arc `Cell` 布局属性（pad、colspan 等）的反射快照。过滤重排是把表清空后按匹配结果重新 `add`，快照用于恢复每个单元格的原始布局属性。

### 安全回退（fail-safe fallback）
本模组的最高原则：作用域不明、反射失败、监听抛异常等任何情况下，都恢复原版 `ChangeListener` 的行为，绝不打断原版搜索流程。表现为"功能悄悄失效"，而不是游戏出错。

### 防抖（delay）
停止输入 N 毫秒后才执行拼音过滤（`pss-delay-ms`，默认 120，可调 0~1500）。0 表示立即过滤。

### FieldTextProxy
通过反射临时清空输入框文本（含光标/选区状态）触发原版监听重建完整列表，随后还原的机制。通用过滤路径的第一步。

## 更新与发布

### 更新检查（GithubUpdateCheck）
启动后按 6 小时间隔查询 GitHub Releases，有新版本则弹窗（可查看说明、选资产、选镜像、直接下载安装重启）或 Toast 提示；失败回退抓取仓库 `mod.json` 的版本号。

### 版本标签（versionLabel）
构建产物的文件名后缀：正式版 `V<version>`（如 `V2.3.2`）；`version = 0.0.0` 时为 `dev` 且不复制进 `dist/`。详见[版本与发布](release.md)。

### 合并包（merged jar / zip）
`jarMerged` / `zipMerged` 产物：classes + pinyin4j 依赖 + `classes.dex` + 描述文件，桌面与安卓通用，是唯一允许进入 Release 的 jar 形态。

### D8 / classes.dex
把 Java 字节码转成安卓 `classes.dex` 的工具链。合并包必须含有效 dex 才能被安卓端加载；`--min-api 14 --release`。

## 项目形态

### 独立形态 / 聚合形态（standalone / bundled）
本仓库是独立形态：自注册设置分类、自带更新检查，可单独安装。并入 Neon 聚合模组后为聚合形态：Neon 侧注入副本带 `bekBundled` 标记，设置交给 Neon 总设置页、更新交给 Neon 更新中心。聚合钩子只存在于 Neon 侧，本仓库源码必须保持不含它们。

### bekBundled
Neon 聚合环境标记（`public static boolean`）。仅在 Neon 侧注入副本的 `PinyinSearchSupportMod` 上存在，`true` 时跳过自建设置分类与更新检查。本仓库 grep 不到它——这正是核对"源码未被聚合逻辑污染"的手段。

### pinyinScopeContextTest
拼音搜索场景作用域的回归测试任务，位于 **Neon 仓库**（主类 `pinyinsearchsupport.ui.PinyinScopeContextTest`，JavaExec 挂入 `test`）。本仓库无自动化测试。详见[测试指南](testing.md)。
