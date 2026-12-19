# 青音液态玻璃 2.0 接入记录

- 组件来源：Qyin Liquid Glass 2.0.0（https://github.com/Qyin24/qyin-liquid-glass，MIT，许可随源码保存在 `app/src/main/java/com/qyin/liquidglass/LICENSE-MIT`）。
- 本项目默认值：反光 `CRYSTAL`（晶莹）、显现 `PERSISTENT`（常驻）、画质 `AUTO`；弹性/拉伸/跟随/回弹均为青音标准值 1.0。
- 减少动态效果：沿用 `GlassStyle.reduced()`，系统关闭动画或动画时长缩放为 0 时停用弹性位移与追光，保留即时状态反馈。
- 键盘与读屏：开关保留角色、勾选状态、空格/回车切换；分段选择保留可聚焦与选中语义；按钮保留点击/长按与焦点。

## 接入点

| 位置 | 原实现 | 现实现 |
| --- | --- | --- |
| 设置中心底部导航栏 `LiquidGlassDock.kt` | FlClash/prism_ui 复刻 AGSL 底栏 | 青音 `GlassTabs`（四项、62dp、图标与配色沿用） |
| `SettingsChoiceControls.kt` 的 `SettingsSegmented` | Material 分段按钮 | 青音 `GlassTabs`（透明胶囊 + 活动镜片） |
| `SettingsChoiceControls.kt` 的 `SettingsStepSlider` | Material Slider | 青音 `GlassSlider` |
| 设置内全部 `Switch` | Material3 Switch | `QyinGlass.kt` 的 `Switch` 封装 → 青音 `GlassSwitch` |
| 设置页悬浮胶囊、首次向导、推荐配置页主按钮 | Material Button / FilledTonalButton | `QyinCapsuleButton` → 青音 `GlassButton` |
| 设置搜索胶囊 `SettingsSearch.kt` | 浅灰底色圆角 Row | `Modifier.qyinGlass(Capsule)` 半透明胶囊 + 亮边，保留输入、选区、清除按钮 |
| 卡片与弹层 `theme/M3StyleBase.kt` | 白卡片 + 1dp 描边 | `Modifier.qyinGlass(Surface)` 玻璃卡片，圆角与配色沿用 tokens |
| 列表分组行 `SettingsComponents.kt` 的 `SettingsGroupRow` | 逐行纯色卡片 | `Modifier.qyinGlass(Row)`，组首画上边、组尾画下边，行间不出现横向接缝 |
| 图标砖（`SettingsItem`、`SettingsToggleItem`、向导与风格预览） | 淡紫圆角方块 | `Modifier.qyinGlass(Tile)`，保留圆角方形轮廓与淡紫底色 |
| 推荐配置页选项卡 `SetupGuideScreen.kt` | Material Surface + 边框 | `Modifier.qyinGlass(Surface)`，保留选中主色边框 |

## 背景与配色

- 各控件通过 `rememberQyinBackdrop(表面底色)` 把所在卡片/页面底色交给青音镜片采样（卡片白色、页面浅灰/深色底），保证文字可读并保留晶莹高光。
- 开关轨道取原 `checkedTrackColor`、滑块取原 `checkedThumbColor`；分段与导航文字沿用主题主色/次要色，不改变原布局与功能。

## 轻量玻璃的边界

- 搜索胶囊、卡片、列表行与图标砖的圆角并不都是「圆角 = 短边一半」的胶囊/圆形，面积也远大于按钮；青音 `GlassLens` 的折射路径只适配胶囊，逐帧采样大面积也不划算。按青音规范，这些地方改用宿主轻量材质（`QyinGlassSurface.kt`）：半透明底色 + 方向性高光 + 斜向反光 + 亮边/内圈细线，观感沿用「晶莹 + 常驻」。
- 轻量材质不读取滚动中的真实背景内容，背景按控件所在表面纯色（页面浅灰/深灰、卡片白）近似；没有真实折射弯曲，但保留方向性反光、透底和亮边。
- 图标砖保持圆角方形（默认 12dp、素雅 9dp），不套胶囊光学路径。
- 深色主题自动降低白色高光、保留边缘微光；玻璃本身为静态绘制，不新增动效，因此「减少动态效果」下无需额外降级。

## 可调效果

「外观 › 液态玻璃效果」（路由 `glass_effect`，`GlassEffectScreen.kt`）可实时调整并保存到 `kime_settings`（`QyinGlassPreferences.kt`）：

| 项目 | 默认 | 范围 | 作用 |
| --- | --- | --- | --- |
| 反光类型 | 晶莹 | 晶莹 / 柔和 / 微光 | 青音 `GlassStyle.reflection`；轻量玻璃按比例缩放高光、反光带与亮边 |
| 透明度 | 100% | 50%–180% | 越高越通透；换算 `GlassStyle.opacity = 2 - 透明度/100`，轻量玻璃按同一系数缩放底色覆盖 |
| 磨砂 | 100% | 20%–160% | 青音 `frost`；轻量玻璃让反光更散并叠加淡淡的雾面 |
| 厚度 | 100% | 50%–170% | 青音 `thickness`；轻量玻璃同时调整亮边/内圈宽度与边缘纵深 |
| 折射 | 100% | 40%–160% | 青音 `refraction`；轻量玻璃缩放斜向反光带与高光团 |
| 弹性 / 拉伸 / 跟随 / 回弹 | 100% | 40%–160% | 青音手感参数，只影响底栏、开关、分段、滑条与按钮等交互镜片 |

拖动时只改内存即时预览，松手或离开页面时持久化；「恢复默认效果」一键回到上表默认值。状态由 `SettingsStyleHost` 通过 `LocalQyinGlassConfig` / `LocalQyinGlassApply` 提供，所有青音控件和轻量玻璃一起重组。

## 源码

`app/src/main/java/com/qyin/liquidglass/` 为核心绘制与 Compose 组件（仅对 `GlassTabs.kt` 增加可选 `slotModifier` 以保留测试定位标签）。
