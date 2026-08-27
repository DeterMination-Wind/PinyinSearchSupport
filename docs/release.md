# 版本与发布

PinyinSearchSupport 的发版规则、构建产物链与 CI 分工。原则：**版本号与产物都在本地或 CI 构建中确定，Release 由 tag 推送触发**。

## 版本号体系

- 语义化三段版本 `X.Y.Z`（当前 `2.3.2`），同时写在 `mod.json` 的 `version` 与 `build.gradle` 的 `version` 两处，发版前人工保持一致。
- tag 只用 `v*` 形态（如 `v2.3.2`）：CI 靠它触发；游戏内更新检查用 tag 去掉 `v` 前缀后按数字段比较，非数字 tag 会让版本判断失效。
- dev 形态（本地开发，按工作区约定）：`mod.json` 的 `version` 置 `0.0.0`、`name` 加 `-dev` 后缀；`build.gradle` 据此把产物标签置为 `dev`，且**不复制进 `dist/`**（避免开发产物混入发布目录）。
- 每个版本的发布说明写在根目录 [RELEASE_NOTES.md](../RELEASE_NOTES.md)（中英双语），CI 会把它原样用作 Release body。

## 发布前本地必做步骤

1. 更新 `mod.json` / `build.gradle` 版本号与 `RELEASE_NOTES.md`。
2. 本地完整构建（需 D8 可用，见[开发指南](development.md)）：
   ```powershell
   .\gradlew.bat clean deploy
   ```
3. **清理并核对 `dist/`**：`clean deploy` 会把合并 jar 与 zip 复制进 `dist/`，但本地的 `jarMod` / `jarAndroid` 也会往里拷桌面 jar 与 `-android.jar`。发布前必须确认 `dist/` 里只有一个 `.jar`（合并包），否则不要手工上传。
4. 推 tag，交给 CI 出正式 Release（见下）。

## 构建产物链

`deploy` = `jarMerged` + `zipMerged`，背后的任务链：

```text
classes ──► d8InputJar ──► dexAndroid ──► jarMerged ──► zipMerged ──► dist/ + 构建/
             (classes+      (d8 --min-api   (classes+依赖+   (同内容 zip)
              pinyin4j       14 --release    classes.dex+
              解包,无副作用)                 描述文件)
```

要点：

- `d8InputJar` 是 D8 专用输入，不留 dist 副作用。
- `dexAndroid` 的 D8 探测顺序与失败条件见[开发指南](development.md)。
- `jarMerged` / `zipMerged` 是**唯一可分发形态**（含 `classes.dex`，桌面安卓通用）；`jarMod` 的桌面 jar 与 `jarAndroid` 的 `PinyinSearchSupport-android.jar` 是分平台产物，仅供本地调试。
- 非 dev 构建时所有打包任务会自动复制：`dist/` 用固定文件名，`构建/PinyinSearchSupport/` 带版本标签（`V<version>` 或 `dev`）。

## CI（`.github/workflows/release.yml`）

触发：推送 `v*` tag 或手动 dispatch。流程：

1. Temurin 17 + Gradle + Android SDK（`build-tools;34.0.0`）。
2. 下载官方 `v159` Mindustry jar 到 `.ci/Mindustry.jar`，以 `-PmindustryJar` 注入编译。
3. `rm -rf dist` 后 `gradle --no-daemon clean deploy` —— **CI 侧 dist 是干净的**，只有合并 jar 与 zip。
4. `softprops/action-gh-release` 上传 `dist/*.jar` 与 `dist/*.zip`，body 取 `RELEASE_NOTES.md`。

## Release 资产安全规则

Mindustry 游戏内安装器会取 Release API 返回的**第一个 `.jar`**，且不按操作系统挑资产。因此：

- 一个 Release 必须有且只有一个 `.jar` 资产，即合并包 `PinyinSearchSupport.jar`（含 `mod.json` + 桌面主类 + `classes.dex`）；`.zip` 资产内容与之相同。
- 严禁把 `PinyinSearchSupport-android.jar`、`jarMod` 桌面 jar 或 `d8InputJar` 传上 Release——CI 的 `rm -rf dist` 是防线，手工发布时靠第 3 步人工核对。
- 游戏内更新检查按平台选默认资产：桌面拿 `.zip`、安卓拿 `.jar`，所以合并 jar 必须含有效 dex。
- 发布后用 API 复查：
  ```bash
  gh release view <tag> --json assets
  ```
  发现多余 `.jar` 立即删除。
