# 设置中心液态玻璃：Kyant Backdrop 接入记录

## 来源与许可

- 项目：[Kyant0/AndroidLiquidGlass（Backdrop）](https://github.com/Kyant0/AndroidLiquidGlass)，文档：[kyant.gitbook.io/backdrop](https://kyant.gitbook.io/backdrop)。
- 许可：**Apache License 2.0**。许可全文与归属声明随 APK 放在 `app/src/main/assets/licenses/backdrop/`。
- 依赖：`io.github.kyant0:backdrop:1.0.6`，Maven Central，2026-12-02 发布。
- 范围：**只替换设置中心的液态玻璃**。键盘侧 `ui/theme/LiquidGlass.kt`、键帽透镜与皮肤完全没动；旧 Qyin 设置适配与 vendored 源码已删除。
- 动效来源：静态材质用 Backdrop，交互运动从 **FlClash/prism_ui** 原生移植（见下节），0.4.3 起生效。

### 为什么固定 1.0.6，而不是最新 2.0.2

实测 2.0.2 的 AAR 要求 `compileSdk 37`，且依赖 JetBrains Compose 1.13；本工程 AGP 9.1 最高配 `compileSdk 36`，实际解析 AndroidX Compose 1.11.4。2.0.1/2.0.0 同样要求 compileSdk 37，直接引入会在 `checkDebugAarMetadata` 失败。

1.0.6 是官方仍发布的 Android 稳定线：AAR 要求 `compileSdk 36`，依赖 AndroidX Compose 1.10.3（由本工程升级解析到 1.11.4），不引入 JetBrains Compose 平行发行线。已在当前 Kotlin 2.4.20 / AGP 9.1.0 下编译、打包、安装验证。以后升级到 2.x 需先整体升级 AGP/compileSdk 并重新走查，不能只改版本号。

## 实现

### FlClash 动效原生移植（0.4.3）

参考 FlClash 仓库 `3bd22c49e67c1ae805a6278d102bd317435ad844` 所锁定的 `plugins/prism_ui` 提交 `c661c8040033daac613f12e8bedae0f4d061e69f`（GPL-3.0，与 Zuto 相同）。上游是 Flutter/Dart + Impeller 专用实现，不能作为 Android Compose 依赖直接引入；这里只把交互物理与轨迹用 Kotlin/Compose 重写，不嵌入 Flutter、不运行 Dart/prism_ui shader。归属声明在 `app/src/main/assets/licenses/prism_ui/NOTICE.txt`。

- **底栏移动透镜**（`FlGlassDock.kt`）：选中不再是静态底色，而是一枚浮在 Backdrop 底栏上的透镜；点选按约 400 ms、bounce .15 的旅行弹簧滑行并轻微过冲。按住时透镜抬升，宽高增长约 16dp，底下图标/文字放大到 116%，松手先完全抬起并到达再落回。透镜形变按目标滞后近似 FlClash 的 velocity/braking 果冻：前冲拉长变薄、过冲时压短变厚。拖动超过触摸阈值后透镜跟手，越过两端按 `_rubberBand` 拉伸整条底栏并限制回弹，松手就近提交目的地，每跨一格触发选择触感。按下整条底栏以 stiffness 311 / ratio .593 的 _pressSpring 膨胀，光晕从指尖快速点亮，松手后扩散淡出。
- **弹性按钮**（`BackdropCapsuleButton`）：整颗胶囊按 FlClash `ElasticPress.growthOf` 膨胀（长边总增长最多 16dp、整体最多 +1/8），拖动位移受最短边 × 7/32 的橡皮筋限制，拉伸最多再 +50%。轻点即使很快松手也先升到 97.5% 再弹回；按下位置点亮径向柔光，松手 500 ms 级别扩散衰减。
- **液态开关**（`BackdropGlassSwitch`）：滑块用带回弹弹簧过冲；按下时轨道微膨胀，滑块抬起变成带白边的通透透镜并沿行进方向拉伸，切换后保留约 200 ms 再落回实色。
- **分段胶囊**（`BackdropGlassTabs`）：选中胶囊从固定换色改成滑行弹簧（stiffness 420 / ratio .72）在档位间移动，靠外层玻璃圆角裁切回弹过冲。
- **滑条**：按下时玻璃胶囊底轻微膨胀，沿用 Material3 Slider 自身的滑块/轨道动画。
- 设置页的系统「移除动画 / 动画时长 0」仍生效：`rememberSettingsMotionEnabled()` 为 false 时直接落到最终位置与状态，不依赖动画完成语义。

边界：这是 FlClash/prism_ui 交互语言的原生部分移植，不是整个引擎。未搬 Flutter Impeller shader 的真实折射/色散捕获、GooSurface 融合、弹窗/菜单/警示框的液态过渡、鼠标悬浮跟随；底栏拖动跟手用一阶低通近似高刚度跟随并产生果冻滞后，光晕用径向渐变近似其 shader 光照。静态玻璃仍由 Backdrop 绘制。

### 表面：`BackdropGlassSurface.kt`

- `Modifier.backdropGlass(fill, dark, kind, corner, …)` 用 `rememberCanvasBackdrop` 给每块玻璃一张受控的柔光底图，再走 Backdrop 的 `drawBackdrop`：`colorControls → blur → lens`，表面覆色在 `onDrawSurface`，边缘高光由 `Highlight` 绘制。
- 底图是冰蓝 → 雾蓝 → 淡紫的渐变与两团很淡的柔光，**不抓屏、不跨窗口**。设置中心有几十个使用不同 Scaffold 背景色的子页面，合成底图能在首页、子页、预览区、深浅色下保持一致；键盘窗口读不到其他应用像素的限制也与此无关。
- 深色用低饱和石墨蓝/靛灰并加较实的深色覆色，避免整页发蓝发紫；浅色保持冰蓝淡紫的通透感。
- `Surface`（卡片/弹层）、`Row`（长列表逐行）只做色彩校正、模糊、覆色与高光，**不跑透镜**；`Row` 用横向渐变，逐行衔接不产生斜纹。
- `Capsule`（搜索框、分段、滑条、开关、按钮、底栏）与 `Tile`（图标砖）额外启用保守的 `lens`。色散固定关闭，避免彩边；折射高度同时受尺寸与圆角限制，默认强度 60%。
- `glassIntensity` 继续生效：流光 1.0，素雅 0.45（更接近中性底、亮边更淡）。
- API 31+ 有 RenderEffect 色彩/模糊；透镜需 API 33+，低版本 Backdrop 自动跳过。API 28–30 无 RenderEffect 时仍绘制渐变底、覆色与普通细描边，不崩溃。

### 交互控件：`BackdropGlass.kt`

| 旧实现 | 新实现 |
|---|---|
| Qyin `GlassSwitch` | `BackdropGlassSwitch`：Backdrop 胶囊轨道 + 圆形滑块，`toggleable(role = Switch)`，保留禁用态与读屏 |
| Qyin `GlassButton` | `BackdropCapsuleButton`：Backdrop 胶囊 + 轻阴影，按下缩放回弹，`clickable/combinedClickable(role = Button)`，保留长按 |
| Qyin `GlassTabs`（分段、底栏） | `BackdropGlassTabs` 与 `GlassDock`：玻璃胶囊轨道 + 主题色半透明选中格，`selectable(role = Tab)`，保留 `slotModifier` 测试定位 |
| Qyin `GlassSlider` | `BackdropGlassSlider`：玻璃胶囊内沿用 Material3 `Slider` 的拖拽/键盘/读屏语义，松手才 `onCommit` |

### 可调参数：`BackdropGlassPreferences.kt`

「外观 › 液态玻璃效果」路由不变，参数改为 Backdrop 自己的语义，使用独立键 `backdrop_glass_*`，不把旧 Qyin 的乳浊度/色散参数硬套过来：

| 参数 | 默认 | 范围 | 作用 |
|---|---:|---:|---|
| 反光类型 | 柔光 | 柔光 / 通透 / 微光 | Backdrop `HighlightStyle.Ambient / Default / Plain`；微光最克制 |
| 高光 | 100% | 0–200% | 亮边强度倍率 |
| 透明度 | 100% | 50–170% | 越高表面覆色越少，底图越明显；越低越接近实色 |
| 模糊 | 100% | 0–200% | `blur(radius)` 倍率；0 不模糊但保留色调与高光 |
| 折射 | 60% | 0–200% | 只作用于 Capsule/Tile 的 `lens`；卡片与列表行不参与 |

拖动只更新 `LocalBackdropGlassPreviewConfigState` 供预览区实时重组，松手或离开页面才写入 `kime_settings`；正式界面读 `LocalBackdropGlassConfigState`。旧 `qyin_glass_*` 键留在原偏好文件里但不再读取，无迁移副作用。

## 验证与边界

- 构建：`:app:compileDebugKotlin`、`:app:assembleDebug` 通过；MuMu Android 12（API 32）x86_64 实机安装走查深/浅色、流光/素雅、开关/分段/滑条/底栏/玻璃效果页。
- 走查记录：深色第一版偏宝蓝，已把深色底图降饱和为石墨蓝/靛灰并提高深色覆色；复测为低饱和深灰蓝玻璃，浅色保持冰蓝淡紫。流光深/浅色、素雅深色均无崩溃；分段「通透」即时切换并落盘，高光滑条拖动到 63% 后落盘，「恢复默认效果」回到柔光/100/100/60/100；真实生产开关「启用按键音」可切换并写回 `sound_enabled`（测后已恢复开启）。
- 动效走查（0.4.3 debug）：截取按下中段/松手/落定，深色可见底栏透镜抬起放大、按住目的地、松手页面切换；拖动中段可见透镜位于两档之间且底栏右缘被拉伸，松手提交到系统页；浅色同样可见。分段胶囊点「通透」后捕获到滑动中段并到达新档位；开关按住时滑块变白、放大成透镜；重置按钮按住时外扩、边框提亮并成功写回默认值。
- 设置页动效 `gfxinfo`（0.4.3 debug，浅色流光，184 帧，含底栏点选、按住与拖动）：现代口径 Janky **0 (0.00%)**、Missed Vsync 0、Slow UI thread 0、Slow bitmap uploads 0，p50 5 ms / p90 17 ms / p95 18 ms / p99 40 ms；legacy 口径 6 帧。仅作本机回归参考，不代表实体机 GPU 性能。
- **透镜未在 MuMu 上验证**：API 32 没有 RuntimeShader，只走色彩、模糊、高光路径；折射透镜需 Android 13+ 真机或模拟器目视验收。默认强度保守且无色散，但 API 33+ 的最终观感与性能仍应真机确认。
- 合成底图是每块玻璃自己的局部渐变，不是实时模糊卡片背后的滚动文字；这是为了跨子页一致与可控洁净度做的取舍。若以后要「透出背后列表内容」，需把页面重构为背景层 + 前景玻璃层分离，不能直接把现有控件塞进 `layerBackdrop`。
- 未跑单元测试（沿用本项目当前约定）；未改键盘皮肤；版本升到 0.4.3（versionCode 7）；未推送。
