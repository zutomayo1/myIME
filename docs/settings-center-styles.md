# 设置中心风格体系（交接文档）

> 面向接手这个项目的开发者 / Agent。本文只讲设置中心这一块：架构、怎么加新风格、玻璃材质的取舍、
> 性能规矩、以及构建与实机自测的具体步骤。品牌与打包的通用约定见仓库其它文档。

## 1. 现状一句话

设置中心从「一套页面换五种配色」重构成了「五套风格各有骨架」：风格不再只改 token，
而是各自实现页头、开关、分隔线、分组容器、底栏、滚动标题等组件。公共组件与业务页面只依赖
`SettingsStyle` 的插槽和 `SettingsTokens`，因此换骨架不用改页面代码。

| 风格 id | 名称 | 骨架要点 |
|---|---|---|
| `m3_vibrant` | 流光（默认） | 渐变玻璃页头、胶囊分组标签、亮边玻璃面板、按分组换色图标砖、一行一值、玻璃顶栏与底栏 |
| `m3_calm` | 素雅 | 同一套玻璃但强度 0.45（小圆角、无描边、反光更柔）+ 折叠淡出页头 + 细线顶条 + 左对齐小字加右延细线分组标题（`SectionHeader` 覆写） |
| `miuix` | Miuix | 40sp 超大标题、方搜索框、两列卡片网格首页、带影白卡、无分隔线、蓝色胶囊开关、悬浮胶囊底栏 |
| `material` | Material 3 Expressive | 28sp 中粗大标题、色调顶栏、40dp 图标底板、分段卡片、表达性开关、全宽导航栏、首页滚动后出现的搜索 FAB 与「回到顶部」底部操作栏 |
| `ios` | iOS 简约 | 折叠大标题 + 居中导航条、内嵌白卡 + 50dp 内缩发丝线、蓝色返回、绿色开关、全宽半透明 tab bar |

品牌：应用名 **Zuto**，包名 `com.zuto.ime`，namespace 保留 `com.kingzcheung.xime`（插件与配置兼容）。
可见文案、英文翻译表、插件显示名用 Zuto；协议与格式标识（`cyime://`、mDNS、`X-CyIME-*`、
Rime 方案与资源文件名）保持不变。

## 2. 架构

目录：`app/src/main/java/com/kingzcheung/xime/ui/settings/`

```
theme/SettingsTokens.kt   设计 token（颜色/形状/间距/字号/字重/分组配色/玻璃强度）
theme/SettingsStyle.kt    风格接口 + 风格注册表 + 组件插槽声明
theme/M3StyleBase.kt      M3 系公共基类（按语义层级画表面）
theme/M3VibrantStyle.kt   流光（主风格，也是 SettingsStyleHost 的所在地）
theme/M3CalmStyle.kt      素雅
theme/MiuixStyle.kt       Miuix
theme/MaterialStyle.kt    Material
theme/IosStyle.kt         iOS 简约
theme/SettingsAccent.kt   分组配色的 CompositionLocal
LiquidGlassDock.kt        底栏的四种材质实现（Glass/Miuix/Ios/Material）
SettingsTopBar.kt         风格顶栏入口（转发到风格插槽）
SettingsSwitch.kt         风格开关入口（转发到风格插槽）
SettingsPageShell.kt      页面外壳入口（转发到风格插槽）
SettingsComponents.kt     公共设置组件（分组、分隔线、行、开关项等）
```

### 2.1 组件插槽（`SettingsStyle` 接口）

| 插槽 | 作用 | 默认实现 |
|---|---|---|
| `tokens(dark)` | 全部设计 token | — |
| `Surface(level, modifier, content)` | 按语义层级画面（Page/Card/Field/Inset/Nav/Overlay） | 各风格自己实现 |
| `colorScheme(dark)` | 旧页面的 MaterialTheme 色板 | 各风格自己实现 |
| `Root(content)` | 页面最外层外壳 | 直接调用 content |
| `Header(title, subtitle)` | 页头 | 按排版 token 渲染大标题 + 副标题 |
| `ScrollHeader(listState, title, subtitle)` | 首页标题（可随滚动淡出） | 调 `Header` |
| `HomeTopBar(listState, title)` | 首页顶栏（浮在内容上，不随滚动） | 不画 |
| `TopBar(title, navigationIcon, actions, colors, scrollBehavior)` | 子页面顶栏 | Material3 `TopAppBar` |
| `PageShell(title, onBack, actions, content)` | 顶栏 + 内容区 | Material3 Scaffold + `TopBar` |
| `Switch(checked, onCheckedChange, modifier, enabled, colors)` | 开关 | Backdrop 玻璃开关 |
| `Divider(modifier)` | 行间分隔线 | 内缩 64dp 发丝线 |
| `GroupSurface(modifier, content)` | 一组设置项的容器 | `Surface(Card)` |
| `SectionHeader(title, modifier)` | 分组标题 | 灰色小标题 |
| `Dock(selected, onSelect, items, bottomInset, modifier)` | 底部导航栏 | 抽象方法，各风格必须实现 |
| `HomeSection(title, entries, modifier, searchKey)` | 首页一个分组（组标题 + 数据驱动的设置项） | 纵向列表（`SettingsItem` / `SettingsToggleItem`）；Miuix 覆写为两列卡片网格 |
| `HomeOverlay(listState, onSearch, onScrollToTop, modifier)` | 首页悬浮层（FAB / 底部操作栏） | 不画；Material 覆写为搜索 FAB + 滚动后的「回到顶部」操作栏 |

### 2.1.1 组名与断行约定（2026-12-19 收尾）

- **首页主分组不重复画组名**：四个 Tab 页头已经是大标题「输入／外观／智能／系统」，`HomeSection(title = "")` 不画 `SectionHeader`（默认实现与 Miuix 覆写都有 `if (title.isNotEmpty())` 守卫）；「辅助」这类次级分组照旧显示组名。搜索锚点靠 `searchKey`，不靠可见组名（`TypingStatsEntryTest` 按 `searchKey = "系统"` 定位）。
- **通用列表副标题不用 `LineBreak.Heading`**：实测中文会把「麦克风」「文件」从词中间劈开，改回默认断行，靠文案精简控制。Material 等更窄的行里「模糊音」「分体」仍可能被拆成两行（待继续压文案）。
- **Miuix 两列网格卡片**：标题始终 `LineBreak.Heading`；副标题按文字分流——含 CJK 用 `Heading`（中文「九键」「验证码复制」不拆），拉丁文案用 `LineBreak.Simple`（`Heading` 会把本可两行的英文说明均衡成三行，还会在 hold / space 之间断）。英文、日文副标题文案已按窄卡宽度缩短到两行内；日文 `Heading` 仍可能按字符拆长词，靠压到两行内放下来规避。这轮只有 en / ja 因宽度改短，zh / zh-Hant 原已是短版。
- **Material 顶栏**：首页 `HomeTopBar` 与子页 `TopBar` 底色改为 `tokens.surface.copy(alpha = 0.97f)`（原 `tokens.card`），子页底边画 1px `outlineVariant` 发丝线（首页线随滚动 `progress` 淡入）。深色下不再出现贴在页顶的亮色块。
- **物理键盘页**：10 处 `titleMedium` 组名改走 `SettingsGroupTitle`（带搜索锚点）。

### 2.2 主要 token（`SettingsTokens`）

- 颜色/形状/间距/字号：见文件
- 排版：`pageTitleWeight / pageTitleLetterSpacing / pageSubtitleWeight / sectionTitleWeight /
  sectionTitleLetterSpacing / rowTitleWeight / rowSubtitleWeight / valueWeight`
- 页头留白：`headerTop / headerBottom / headerSubtitleTop`
- 列表留白：`homeBottomPadding`（首页底部给底栏 / FAB 让位，Material 为 184dp）
- 分组配色：`accentPalette: List<SettingsAccent>`（容器色 + 图形色）
- 一行一值：`trailingValueRows`（有右侧状态值的行不再铺第二行说明；流光/素雅/iOS/Material 都开启，Miuix 网格卡片自己排版）
- 玻璃强度：`glassIntensity`（1 = 流光；只缩放反光、亮边、雾感，不动玻璃底色）

## 3. 加一套新风格

1. 在 `theme/` 新建 `XxxStyle.kt`，实现 `SettingsStyle`：至少要实现 `tokens`、`colorScheme`、
   `Surface`、`Dock`，其余插槽按需重写。
2. 在 `theme/SettingsStyle.kt` 的 `SettingsStyleId` 加枚举（`id`、`label`），
   并在 `SettingsStyles.styleFor` 注册。
3. 在 `ui/settings/SettingsStyleScreen.kt` 的 `styleDescription` 补一句描述。
4. 页面代码不用动：公共组件与业务页面只依赖插槽。

## 4. 玻璃材质的取舍（重要）

- 设置中心的液态玻璃已统一换成 **Kyant Backdrop 1.0.6**（Apache-2.0，见 `docs/backdrop-liquid-glass.md`）。
  键盘侧 `ui/theme/LiquidGlass.kt` 是另一套实现，不受设置风格影响。
- **小面积交互件**（开关、胶囊按钮、分段、滑条、底栏、图标砖）用 `Modifier.backdropGlass(Capsule/Tile)`：
  Backdrop 的 `colorControls → blur → lens`，色散固定关闭；透镜仅 Android 13+，低版本自动跳过。
  运动由 `FlGlassMotion.kt` 的 Compose 弹簧驱动，参数与轨迹原生移植自 FlClash/prism_ui：
  底栏可抬起、拖动、拉伸的移动透镜，按钮弹性膨胀/拉拽/指尖光晕，开关滑块过冲与液态抬起。
- **大面积表面**（卡片、弹层、列表行）用 `backdropGlass(Surface/Row)`：只做色彩校正、模糊、表面覆色与
  Backdrop `Highlight`，不跑透镜。列表行用横向渐变，逐行衔接不出现斜纹。
- 每块玻璃的底图是 `rememberCanvasBackdrop` 提供的受控冰蓝/淡紫柔光渐变，**不抓屏、不跨窗口**；
  深色用低饱和石墨蓝/靛灰，避免整页发蓝发紫。这是为了跨子页一致与洁净度的取舍，不是实时模糊背后文字。
- 玻璃参数（反光类型/高光/透明度/模糊/折射）由「液态玻璃效果」页调整，
  走 `LocalBackdropGlassConfigState`（正式）与 `LocalBackdropGlassPreviewConfigState`（预览），
  拖动时只重绘预览区，松手才提交写偏好。

许可：Backdrop 以 Maven 依赖引入，Apache-2.0 全文与归属声明在 `app/src/main/assets/licenses/backdrop/`。

## 5. 性能规矩

- 轻量列表 + **局部**重材质；不要为了质感把整页做成逐帧重绘。
- 玻璃表面用 `drawWithCache` 缓存几何与画刷；配置在绘制阶段读，不要在组合阶段读。
- 参数类控件用「预览状态 + 正式状态」分离（见 `M3VibrantStyle.kt` 里的 `SettingsStyleHost`）。
- 已测指标（2026-12-20 复测，MuMu x86_64，1080×1920，输入 Tab 首页，reset 后 4 段 500ms 慢滑交替上下）：
  Miuix 204 帧 / Janky 0（0.00%）/ p50 5ms / p95 5ms / p99 5ms / Missed Vsync 0；
  Material 208 帧 / Janky 0（0.00%）/ p50 5ms / p95 5ms / p99 8ms / Missed Vsync 0。
  历史基线（c0967d577 时）：Miuix 258 帧、Material 263 帧，Janky 均为 0。改动后请复测，别只看编译过。

## 6. 构建与实机自测 SOP

**构建（必须双 ABI）**

1. 临时改 `app/build.gradle.kts`：`val deliveryAbis = listOf("arm64-v8a", "x86_64")`（原为四 ABI）
2. 临时改 `app/src/main/jni/CMakeLists.txt`：`set_property(GLOBAL PROPERTY JOB_POOLS cyime_compile=8 cyime_link=1)`（构建快一点）
3. 构建：

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
.\gradlew.bat :app:assembleDebug --console=plain -x prepareOfflineTranslateLibraries
```

4. **构建完必须还原**：`deliveryAbis` 恢复四 ABI `armeabi-v7a, arm64-v8a, x86, x86_64`、`cyime_compile=2 cyime_link=1`，
   并确认 `git diff -- app/build.gradle.kts app/src/main/jni/CMakeLists.txt` 为空。
5. 删掉 `app/build/outputs/apk/debug/ZutoIME-0.1.0-debug-universal.apk`；把 arm64-v8a / x86_64 两个 APK 复制到
   `%LOCALAPPDATA%\Temp\zuto-apk`（release 放其 `release\` 子目录），再 `adb -s 127.0.0.1:7555 install -r` 装 x86_64。

**实机（MuMu x86_64）**

- adb：`%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`，设备 `127.0.0.1:7555`
- 安装：`adb -s 127.0.0.1:7555 install -r <apk>`；启动：
  `adb shell am start -n com.zuto.ime/com.kingzcheung.xime.MainActivity`（首启等 9–12 秒）
- 截图必须用 Python 的 `subprocess.run([adb, "-s", dev, "exec-out", "screencap", "-p"], stdout=PIPE)`
  写文件（PowerShell 重定向会破坏二进制）
- 帧统计：`adb shell dumpsys gfxinfo com.zuto.ime reset` → 操作 → `dumpsys gfxinfo com.zuto.ime`
- 首页四个 Tab 坐标（1080×1920）：输入 (135,1805)、外观 (405,1805)、智能 (675,1805)、系统 (945,1805)
- 常用入口：外观 Tab 滚动后「设置中心风格」「液态玻璃效果」；输入 Tab「键盘布局 → 布局管理」
- 单测：`.\gradlew.bat :app:testDebugUnitTest --console=plain`。Robolectric 4.14.1 运行时要下载
  `org.robolectric:android-all-instrumented`（SDK 34/35/29/30/33 共约 600MB），从 Maven Central 很慢
  （本次一个 151MB 的 jar 花了约 6 分钟）。已预置到
  `%USERPROFILE%\.m2\repository\org\robolectric\android-all-instrumented\`（14-robolectric-10818077-i7、
  15-robolectric-12650502-i7、10-robolectric-5803371-i7、11-robolectric-6757853-i7、13-robolectric-9030017-i7；
  来自华为 Maven 镜像，已校验 SHA-512）。

## 7. 还没做的

- release 签名已就绪（`mozhu-release.jks` 复用为 Zuto 官方证书，v1+v2 验签通过）；正式分发还差
  在 GitHub 仓库配好 `SIGNING_KEY` / `KEY_STORE_PASSWORD` / `KEY_PASSWORD` / `ALIAS` 四个 secrets，
  以及打 tag / 发 GitHub Release，见 `docs/release-checklist.md`。
- Gradle 单测（2026-12-20 00:18–00:29，`:app:testDebugUnitTest` 首次跑完）：`6884 tests completed, 65 failed,
  100 skipped`，耗时 10m32s。卡住的原因是 Robolectric 首次下载 SDK jar（见 §6）。65 条失败里大部分是本 fork
  旧断言的存量问题：品牌文案仍断言 `CyIME`（实际已是 `Zuto`，如剪贴板导出名、反馈分享、WebDAV 目录名、
  备份/词库导出、打字统计分享），插件最低版本 `v1.15.37` 与当前 `v0.1.0` 不符，功能表/布局表/词表等
  期望值落后，以及仓库文件被 autocrlf 写成 CRLF 而对 `\n` 的断言失败；另有一些方案过滤器门禁
  （`t9_pinyin` 等）、`SettingsEffectGateTest`、`SettingsSearchCoverageTest` 等失败。**单测尚未全绿**，
  这些失败与本轮设置中心风格改动无直接关系，本轮没有改这些测试。
- 中文通用列表窄行（Material）里「全拼…模糊音」「…分体」仍会被拆成两行（「模」/「糊音」、「分」/「体」）；
  英文/日文 Miuix 窄卡片本轮已压到两行内。彻底解决要在文案或断行上继续做。
- 风格选择页的选项行：标题与单选圈同行、描述独占整行（`StyleOptionRow`）；搜索框占位文案
  保持短到能完整显示（`SettingsSearch`）。
- Material 首页的搜索 FAB 与「回到顶部」操作栏都只在页面滚离顶部后出现，首屏不压卡片。
- `transcribe/TranscribeScreen.kt`、`CustomLayoutActivity.kt` 这类**独立功能页**：
  布局管理已纳入风格体系；转写页是功能界面，刻意不套设置风格。

## 8. 相关提交

```
e192b861c 设置中心：文案去孤字、首页主分组去重、Material 顶栏同底色、物理键盘组名走插槽
1477c3a5a 主题与外观页组名统一走风格插槽
c0967d577 风格页描述不再孤字，统一一行一值，Material FAB 滚动后出现
988af49e0 设置中心首页插槽化：Miuix 两列卡片网格、Material 搜索 FAB 与回到顶部操作栏（含发布说明修正）
72c1f5f77 布局管理页纳入风格体系，风格页描述改准确
bfd6b5da6 流光去掉品牌标识头：页头只留标题与副标题
cde5e7c29 素雅找回玻璃：新增玻璃强度 token，素雅是流光的安静版
fe438784c 设置中心收尾：流光一行一值、素雅折叠标题、流光玻璃顶栏与 0.1.0 发布说明
c65047519 设置中心风格体系重构 + 品牌改名 Zuto
```
