# Zuto 发布检查清单

> 更新：2026-12-27（对应当前 0.4.59）。面向对外发布 APK / 打 tag 前的自检：合规（GPL-3.0）、签名单点防护、双 ABI 打包与验证。

## 1. 源码与 GPL-3.0 合规

- [ ] 发布 tag 指向推送后的提交，工作区干净（`git status --short --untracked-files=no`）；
      **子模块显示为已修改属预期**——`patches/` 与 `app/src/main/jni/cmake/` 的补丁已打在子模块工作区，构建任务 `applyCyimeSourcePatches` 会自动重打，不要还原。
- [ ] 修改声明与署名已更新：[NOTICE.md](../NOTICE.md)、`README.md` / `README.en.md` / `README.zh-TW.md`、`app/src/main/assets/NOTICE.txt`；
      `LICENSE` 与上游版权头未改动，`TRADEMARKS.md` 保留。
- [ ] 子模块补丁与当前工作区一致（均应输出 ok / exit 0）：
  ```bash
  git -C app/src/main/jni/librime apply --reverse --check "$(pwd)/patches/cyime-librime.patch"
  git -C app/src/main/jni/librime-lua-deps apply --reverse --check "$(pwd)/patches/cyime-lua-android.patch"
  git -C app/src/main/assets/rime apply --reverse --check "$(pwd)/patches/cyime-rime-schema.patch"
  git -C app/src/main/jni/librime-octagram apply --reverse --check "$(pwd)/app/src/main/jni/cmake/OctagramT9.patch"
  git -C app/src/main/jni/librime-lua apply --reverse --check "$(pwd)/app/src/main/jni/cmake/LuaCollector.patch"
  ```
- [ ] 密钥资料没有进仓库：`app/keystore.properties`、`keystore-base64.txt`、`*.jks` 均应被 `.gitignore` 忽略；
      `git ls-files | grep -Ei '\.jks$|\.keystore$|keystore\.properties$|keystore-base64'` 不应有输出（`keystore.properties.example` 模板除外）。
- [ ] 发布说明只有当前版本会打进 APK：`app/build.gradle.kts` 的 `prepareReleaseNotes` 只复制 `docs/<当前版本>.md`，不再打包上游历史说明。

## 2. 签名密钥与单点防护

Zuto 的发布身份只有一把密钥：`../android-app/mozhu-release.jks`（别名 `mozhu`）。
丢失这把密钥 = 以后所有已安装用户无法覆盖升级；`InstallIntegrity.OFFICIAL_CERTS` 也写死了它的指纹。

- 证书 SHA-256：`06:4E:6F:71:16:7A:C1:47:FC:92:74:28:C8:0C:1A:1C:9B:01:D0:4B:64:C5:82:07:4C:BB:10:9B:31:12:A7:F7`（`064e6f71167ac147fc927428c80c1a1c9b01d04b64c582074cbb109b3112a7f7`）
- 备份位置（建议同时另存离线 U 盘 / 密码管理器，备份包含明文口令，注意保管）：
  `C:\Users\nuton\Documents\zuto-keystore-backup-2026-12-19\`
  （`mozhu-release.jks`、`keystore.properties`、`keystore-base64.txt`、`RECOVERY.md`）
- 如果拆分仓库单独发布或换机器：把 `storeFile` 指向实际的 `mozhu-release.jks`，并重新生成 `keystore-base64.txt` 供 CI 使用。
- GitHub Actions `release.yml` / `nightly.yml` 需要的 4 个 secrets：
  - `SIGNING_KEY` = `keystore-base64.txt` 的内容（整段 base64，不是文件路径）
  - `KEY_STORE_PASSWORD` = `keystore.properties` 里 `storePassword`
  - `KEY_PASSWORD` = `keystore.properties` 里 `keyPassword`
  - `ALIAS` = `mozhu`
- 不要更换密钥。若确需更换，必须同时改 `InstallIntegrity.OFFICIAL_CERTS`、README 的签名指纹、本清单并重新发布；旧证书不再认可会让旧安装无法用新版自检通过，需通知用户卸载重装。

## 3. 双 ABI 构建（当前仓库 SOP）

对外发布只交付 `arm64-v8a` 与 `x86_64`：

1. 临时改 `app/build.gradle.kts` 顶部 `val deliveryAbis = listOf("arm64-v8a", "x86_64")`（`ndk.abiFilters` 与 `splits` 共用它，不再留下其他架构残包），
   并把 `app/src/main/jni/CMakeLists.txt` 的 `cyime_compile=2` 临时改为 `cyime_compile=8`。
   默认构建为轻量版（不传 `-PbundleModels=true`）：OCR 模型/OpenCV、日语词库与引擎、生僻字/日语手写大模板都走下载。
   语音运行时 `prepareSpeechRuntime` 取共享 ORT 版 `sherpa-onnx-1.13.8.aar`（sha256 `633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96`，去掉其自带 `libonnxruntime.so` 与 c-api/cxx-api，用包内 1.28.0 运行时）；直连 GitHub 失败会自动走 gh-proxy.com / ghproxy.net。
2. 构建（本机 JDK 21）：
   `./gradlew.bat :app:assembleDebug :app:assembleRelease --console=plain`（0.4.61 起离线翻译库 libcytranslate.so 已自建放在 `extras/offline-translate/<abi>/`，`prepareOfflineTranslateLibraries` 直接用本地副本，不再需要 `-x`）
3. 构建结束立刻还原两个文件，并确认 `git diff -- app/build.gradle.kts app/src/main/jni/CMakeLists.txt` 为空。
4. 产物复制到 `%LOCALAPPDATA%\Temp\zuto-apk\`（debug 两个包）与 `%LOCALAPPDATA%\Temp\zuto-apk\release\`（release 两个包）；
   `app/build/outputs/apk/release/` 里不应再出现 armeabi-v7a / x86 / universal 的包。

## 4. 构建后验证

- 签名（v1 与 v2 都要通过；`minSdk 28` 时默认跳过 v1 校验，需显式指定 sdk 21）：
  ```bash
  apksigner verify --verbose --min-sdk-version 21 ZutoIME-0.1.0-arm64-v8a.apk
  apksigner verify --print-certs ZutoIME-0.1.0-arm64-v8a.apk   # 指纹应与上一致
  ```
- 版本与调试标记：`aapt2 dump badging ... | grep -E "package:|debuggable|native-code"`：
  `versionName=0.1.0`、`versionCode=1`、无 `DEBUGGABLE`、native-code 只含 `arm64-v8a` / `x86_64`。
- APK 内资源：`assets/release-notes/` 只含 `0.1.0.md`；`assets/NOTICE.txt` 顶部为 Zuto 声明。
- 模拟器（MuMu `127.0.0.1:7555`，x86_64）：安装 release 包，启动后设置向导正常、**无「非官方安装包」弹窗**；
  设置中心五套风格逐一切换截图检查；改完设置页后复测 `dumpsys gfxinfo` 帧统计（Janky 比例与 p95）。
- 设置中心底栏：当前 14 款夏夏款式（label / island / spring / lens / flip / orbit / bookmark / spotlight / split / ink / geo / neumorph / fan / bead）+ 原版 FlClash；夏夏各款不画文字、没有默认点击层（磁吸珠、扇形展开用 `semantics` 语义层供读屏），浅色与深色各截一次；液态玻璃效果页的「底栏预览」同步看一眼。
- 键帽材质（描边 / 机械 / 果冻）需覆盖：普通键、功能键、重输键、左侧符号列（九键 / 笔画 / 数字 / 候选展开页）、工具栏按钮与候选栏两端按钮。
- 设置中心风格改动后按 `docs/settings-center-styles.md` 的规矩缩写验证；构建后提交并推送，tag 与提交对应。
