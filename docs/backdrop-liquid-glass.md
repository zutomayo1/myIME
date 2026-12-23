# 设置中心液态玻璃：Kyant Backdrop 接入记录

## 来源与许可

- 项目：[Kyant0/AndroidLiquidGlass（Backdrop）](https://github.com/Kyant0/AndroidLiquidGlass)，文档：[kyant.gitbook.io/backdrop](https://kyant.gitbook.io/backdrop)。
- 许可：**Apache License 2.0**。许可全文与归属声明随 APK 放在 `app/src/main/assets/licenses/backdrop/`。
- 依赖：`io.github.kyant0:backdrop:1.0.6`，Maven Central，2026-12-02 发布。
- 范围：**只替换设置中心的液态玻璃**。键盘侧 `ui/theme/LiquidGlass.kt`、键帽透镜与皮肤完全没动；旧 Qyin 设置适配与 vendored 源码已删除。

### 为什么固定 1.0.6，而不是最新 2.0.2

实测 2.0.2 的 AAR 要求 `compileSdk 37`，且依赖 JetBrains Compose 1.13；本工程 AGP 9.1 最高配 `compileSdk 36`，实际解析 AndroidX Compose 1.11.4。2.0.1/2.0.0 同样要求 compileSdk 37，直接引入会在 `checkDebugAarMetadata` 失败。

1.0.6 是官方仍发布的 Android 稳定线：AAR 要求 `compileSdk 36`，依赖 AndroidX Compose 1.10.3（由本工程升级解析到 1.11.4），不引入 JetBrains Compose 平行发行线。已在当前 Kotlin 2.4.20 / AGP 9.1.0 下编译、打包、安装验证。以后升级到 2.x 需先整体升级 AGP/compileSdk 并重新走查，不能只改版本号。

## 实现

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
- 设置页滚动 `gfxinfo`（debug，105 帧）：现代口径 Janky 0、Missed Vsync 0、Slow UI thread 0、Slow bitmap uploads 0，p50 5 ms / p90 19 ms / p95 20 ms / p99 27 ms。仅作无卡顿回归参考，不是与旧版同条件的性能对比。
- **透镜未在 MuMu 上验证**：API 32 没有 RuntimeShader，只走色彩、模糊、高光路径；折射透镜需 Android 13+ 真机或模拟器目视验收。默认强度保守且无色散，但 API 33+ 的最终观感与性能仍应真机确认。
- 合成底图是每块玻璃自己的局部渐变，不是实时模糊卡片背后的滚动文字；这是为了跨子页一致与可控洁净度做的取舍。若以后要「透出背后列表内容」，需把页面重构为背景层 + 前景玻璃层分离，不能直接把现有控件塞进 `layerBackdrop`。
- 未跑单元测试（沿用本项目当前约定）；未改键盘皮肤；版本升到 0.4.2（versionCode 6）；未推送。
