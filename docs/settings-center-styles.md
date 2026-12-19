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
| `Switch(checked, onCheckedChange, modifier, enabled, colors)` | 开关 | 青音玻璃开关 |
| `Divider(modifier)` | 行间分隔线 | 内缩 64dp 发丝线 |
| `GroupSurface(modifier, content)` | 一组设置项的容器 | `Surface(Card)` |
| `SectionHeader(title, modifier)` | 分组标题 | 灰色小标题 |
| `Dock(selected, onSelect, items, bottomInset, modifier)` | 底部导航栏 | 抽象方法，各风格必须实现 |
| `HomeSection(title, entries, modifier, searchKey)` | 首页一个分组（组标题 + 数据驱动的设置项） | 纵向列表（`SettingsItem` / `SettingsToggleItem`）；Miuix 覆写为两列卡片网格 |
| `HomeOverlay(listState, onSearch, onScrollToTop, modifier)` | 首页悬浮层（FAB / 底部操作栏） | 不画；Material 覆写为搜索 FAB + 滚动后的「回到顶部」操作栏 |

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

- **真折射**（青音 AGSL RuntimeShader）只用在形状允许的地方：开关（`GlassSwitch`）与液态玻璃底栏
  （`GlassTabs`）。这两处是真实折射。
- **大面积表面**（卡片、搜索胶囊、图标砖、列表行）用 `qyinGlass` 轻量玻璃：半透明底色 + 方向性高光 +
  斜向反光 + 亮边描边，背景按页面纯色近似，**不逐帧采样背后内容**。
  原因：真折射需要逐帧采样背后的真实内容，而设置中心是纯色底 + 列表，视觉上几乎看不出差别，
  代价却是每帧重采样（青音 `GlassLens` 对大面积还要按 1.65 倍放大采样）。
  大卡片是当初定成「轻量玻璃」的**有意取舍**，不是没做完。
- 青音 `GlassLens` 只能画圆角 = min(宽,高)/2 的胶囊/圆形，圆形以外的形状用不了真折射。
- 玻璃参数（反光/透明度/磨砂/厚度/折射）由「液态玻璃效果」页调整，
  走 `LocalQyinGlassConfigState`（正式）与 `LocalQyinGlassPreviewConfigState`（预览），
  拖动时只重绘预览区，松手才提交写偏好。

许可：青音组件源码保留 MIT 头与版权声明（`app/src/main/java/com/qyin/liquidglass/`）。

## 5. 性能规矩

- 轻量列表 + **局部**重材质；不要为了质感把整页做成逐帧重绘。
- 玻璃表面用 `drawWithCache` 缓存几何与画刷；配置在绘制阶段读，不要在组合阶段读。
- 参数类控件用「预览状态 + 正式状态」分离（见 `M3VibrantStyle.kt` 里的 `SettingsStyleHost`）。
- 已测指标（MuMu x86_64，1080×1920）：滚动 120 帧、掉帧 0%–2%、50 分位 5ms、Missed Vsync 0。
  改动后请复测，别只看编译过。

## 6. 构建与实机自测 SOP

**构建（必须双 ABI）**

1. 临时改 `app/build.gradle.kts`：`abiFilters += listOf("arm64-v8a", "x86_64")`
2. 临时改 `app/src/main/jni/CMakeLists.txt`：`cyime_compile=8`（构建快一点）
3. 构建：

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
.\gradlew.bat :app:assembleDebug --console=plain -x prepareOfflineTranslateLibraries
```

4. **构建完必须还原**：四 ABI `armeabi-v7a, arm64-v8a, x86, x86_64`、`cyime_compile=2 cyime_link=1`，
   并确认这两个文件的 `git diff` 为空。
5. 产物复制到固定目录 `%LOCALAPPDATA%\Temp\zuto-apk`（release 放其 `release\` 子目录）。

**实机（MuMu x86_64）**

- adb：`%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`，设备 `127.0.0.1:7555`
- 安装：`adb -s 127.0.0.1:7555 install -r <apk>`；启动：
  `adb shell am start -n com.zuto.ime/com.kingzcheung.xime.MainActivity`（首启等 9–12 秒）
- 截图必须用 Python 的 `subprocess.run([adb, "-s", dev, "exec-out", "screencap", "-p"], stdout=PIPE)`
  写文件（PowerShell 重定向会破坏二进制）
- 帧统计：`adb shell dumpsys gfxinfo com.zuto.ime reset` → 操作 → `dumpsys gfxinfo com.zuto.ime`
- 首页四个 Tab 坐标（1080×1920）：输入 (180,1735)、外观 (420,1735)、智能 (660,1735)、系统 (900,1735)
- 常用入口：外观 Tab 滚动后「设置中心风格」「液态玻璃效果」；输入 Tab「键盘布局 → 布局管理」

## 7. 还没做的

- release 签名已就绪（`mozhu-release.jks` 复用为 Zuto 官方证书，v1+v2 验签通过）；正式分发还差
  在 GitHub 仓库配好 `SIGNING_KEY` / `KEY_STORE_PASSWORD` / `KEY_PASSWORD` / `ALIAS` 四个 secrets，
  以及打 tag / 发 GitHub Release，见 `docs/release-checklist.md`。
- Gradle 单测（`testDebugUnitTest`）在本机跑 6 分钟以上仍不出结果；目前只确认
  `compileDebugKotlin` / `compileDebugUnitTestKotlin` 通过，涉及逻辑改动时手动复算断言。
- 风格选择页的选项行：标题与单选圈同行、描述独占整行（`StyleOptionRow`）；搜索框占位文案
  保持短到能完整显示（`SettingsSearch`）。
- Material 首页的搜索 FAB 与「回到顶部」操作栏都只在页面滚离顶部后出现，首屏不压卡片。
- `transcribe/TranscribeScreen.kt`、`CustomLayoutActivity.kt` 这类**独立功能页**：
  布局管理已纳入风格体系；转写页是功能界面，刻意不套设置风格。

## 8. 相关提交

```
988af49e0 设置中心首页插槽化：Miuix 两列卡片网格、Material 搜索 FAB 与回到顶部操作栏（含发布说明修正）
72c1f5f77 布局管理页纳入风格体系，风格页描述改准确
bfd6b5da6 流光去掉品牌标识头：页头只留标题与副标题
cde5e7c29 素雅找回玻璃：新增玻璃强度 token，素雅是流光的安静版
fe438784c 设置中心收尾：流光一行一值、素雅折叠标题、流光玻璃顶栏与 0.1.0 发布说明
c65047519 设置中心风格体系重构 + 品牌改名 Zuto
```
