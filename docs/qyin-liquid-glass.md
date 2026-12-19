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

## 背景与配色

- 各控件通过 `rememberQyinBackdrop(表面底色)` 把所在卡片/页面底色交给青音镜片采样（卡片白色、页面浅灰/深色底），保证文字可读并保留晶莹高光。
- 开关轨道取原 `checkedTrackColor`、滑块取原 `checkedThumbColor`；分段与导航文字沿用主题主色/次要色，不改变原布局与功能。

## 源码

`app/src/main/java/com/qyin/liquidglass/` 为核心绘制与 Compose 组件（仅对 `GlassTabs.kt` 增加可选 `slotModifier` 以保留测试定位标签）。
