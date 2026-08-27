# 开发指南

环境、日常构建命令与代码风格要点。仓库级约束见根目录 [AGENTS.md](../AGENTS.md)，两者冲突时以 AGENTS.md 为准。

## 环境

- **JDK**：产物字节码固定为 Java 8（`build.gradle` 中 `options.release.set(8)`，Mindustry 安卓端要求）；运行 Gradle 本身建议用 JDK 17（CI 使用 Temurin 17）。
- **Mindustry 编译类路径**（按 `build.gradle` 的优先级，三选一）：
  1. `-PmindustryJar=<path>` 或环境变量 `MINDUSTRY_JAR` 指向本地 Mindustry jar；
  2. 根项目存在 `:core` 子项目时直接依赖它；
  3. 兜底走 JitPack `com.github.Anuken.MindustryJitpack:core:v159`（可用 `-PmindustryVersion` 改版本；非 `v` 开头的 Arc 传递坐标会被 resolutionStrategy 自动重定向到对应 tag）。
  - 另有本地便利做法：gitignore 的 `settings.gradle` 会在 `C:/Users/华硕/Documents/Mindustry/desktop/build/libs/Mindustry.jar` 存在时替换掉 JitPack 依赖（仅本机生效，不是仓库逻辑）。
- **pinyin4j 2.5.1** 是唯一运行时外部依赖（汉字→拼音转换），会解包进所有产物。
- **安卓构建需要 D8**：按 `D8_PATH` 环境变量 → `ANDROID_SDK_ROOT` / `ANDROID_HOME` 下 `build-tools`（取最高版本）→ 工作区根的 `commandlinetools-win-*` 目录顺序探测；都找不到时 `dexAndroid` 直接失败。
- Windows 下命令请用 PowerShell 7（`pwsh`）。

## 常用命令

以下均为 `build.gradle` 中真实存在的任务：

```powershell
# 发布产物（桌面+安卓合并 jar 与 zip），日常验证首选
.\gradlew.bat clean deploy

# 只编译检查
.\gradlew.bat compileJava

# 桌面 jar / 桌面 zip（不含 dex）
.\gradlew.bat jarMod
.\gradlew.bat zipMod

# 安卓专用 jar（classes.dex + 资源）
.\gradlew.bat jarAndroid

# 单独出 dex / 单独出合并 jar
.\gradlew.bat dexAndroid
.\gradlew.bat jarMerged
```

注意：本仓库**没有** `test` 任务（见[测试指南](testing.md)），`check` 等于编译检查。

产物去向（`zipMod` / `jarMod` / `jarAndroid` / `jarMerged` / `zipMerged` 都自动复制）：

| 目标 | 条件 | 文件名 |
| --- | --- | --- |
| `dist/` | 仅非 dev 构建（version ≠ `0.0.0`） | `PinyinSearchSupport.jar` / `.zip` / `-android.jar` |
| `../构建/PinyinSearchSupport/` | 总是 | `PinyinSearchSupport-<V版本|dev>[-android].jar/.zip` |

`dist/` 在 gitignore 中，是本地产物暂存；`构建/` 目录与 Neon 工作区约定一致。

## 代码风格要点

- 与 Mindustry 上游一致的花括号风格（`{` 留在行尾，`else{`、`){` 连写），类/方法用 `PascalCase` / `camelCase`。
- 分层：拼音算法在 `match/`（纯逻辑、可独立测试），UI 触碰在 `ui/`；新能力先想清楚放哪层，`match/` 不允许 import 场景类。
- 反射访问（`FieldTextProxy`、`SchematicsAdapter`、`CellSnapshot`）统一模式：懒加载 + `unavailable` 单向熔断 + `Log.warn("[PinyinSearchSupport] ...")`；新增反射点照抄此模式，不要向原版流程抛异常。
- 新增设置项：在 `PinyinSearchSupportMod` 加 `key` 常量并在 `registerSettings()` 注册，bundle 三份文件同步补 `setting.<key>.name/.description`。
- 新增用户可见文案：三份 bundle（`bundle.properties` / `bundle_zh_CN.properties` / `bundle_zh_TW.properties`）一起改，不硬编码。

## 调试建议

- 搜索不生效时按顺序排查：`pss-enabled` 是否开启 → 是否处于排除场景（mods 浏览器搜索不接管）→ 作用域是否定位失败（回退原版是静默的，看 Log 里的 `[PinyinSearchSupport]` warn）。
- Mindustry 版本升级后优先怀疑反射字段名（`SchematicsDialog.searchField` 等）与 Arc `Cell` 内部字段变化——熔断后表现为"拼音搜索失效但游戏正常"。
- 作用域定位问题（过滤错列表、编辑器 HUD 搜索失效）参考 v2.3.2 release notes：`hudGroup` / `menuGroup` 只作边界不作作用域，平票即放弃。
- 改了 `ui` 作用域相关代码，记得到 Neon 仓库跑 `pinyinScopeContextTest` 回归（见[测试指南](testing.md)）。
