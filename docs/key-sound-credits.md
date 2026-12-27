# 按键音色素材来源与许可

「按键效果 → 按键音效 → 按键音色」现有十三种音色：

| 音色 | 来源 | 作者 | 许可 | 说明 |
| --- | --- | --- | --- | --- |
| Rain75 紫薇轴 `mahjong` | 用户实录 | 项目用户 | 随项目 | 默认音色；原有素材，未改 |
| 经典音色 `default` | 应用自带（屏幕键盘原音） | 上游 CyIME | GPL-3.0 | 原有素材，未改 |
| 红轴 `hongzhou` | Mechvibes `mechvibes-mx-red`（OpenThock 逐键切分）：`30-down / 14-down / 57-down / 28-down.wav` | Hai Nguyen（Mechvibes）；KeyClick 切分；wenayy/OpenThock 转存 | MIT | Cherry MX Red 实录音；裁静音、截到 110–139ms、去直流、RMS 归一到 0.045 |
| 茶轴 `chazhou` | Mechvibes `mechvibes-mx-brown`：同上四个按键文件 | 同上 | MIT | Cherry MX Brown 实录音；处理同上，110–144ms |
| 静电容 `jingdianrong` | Mechvibes `mechvibes-topre`：同上四个按键文件 | 同上 | MIT | Topre 实录音；处理同上，93–114ms |
| 青瓷 `qingci` | `tools/gen_key_sounds.py` 程序合成 | Zuto 项目 | GPL-3.0 | 模态合成 + 噪声敲击 |
| 木鱼 `muyu` | `tools/gen_key_sounds.py` 程序合成 | Zuto 项目 | GPL-3.0 | 模态合成 + 木槌噪声 |
| 水滴 `shuidi` | Kenney Interface Sounds：`drop_001/002/004/003.ogg` | Kenney | CC0 1.0 | 裁剪静音、首尾淡入淡出、去直流、响度归一；删除截 115ms |
| 风铃 `fengling` | Kenney Interface Sounds：`glass_005/006/001/002.ogg` | Kenney | CC0 1.0 | 同上；回车用的 `glass_001` 截到 240ms |
| Cherry 原声 `cherry` | Unicae Games《Keyboard Soundpack #1》：`Single Keys/keypress-006/030/017/004.wav` | Unicae Games | CC0 1.0 | Cherry KC 1000 实录；裁剪到 120–180ms、淡出、RMS 归一 |
| 琴弦 `qinxian` | Kenney Interface Sounds：`pluck_001/002.ogg` | Kenney | CC0 1.0 | 普通 `pluck_001`；空格同源降调 ×0.75；回车 `pluck_002`；删除同源升调 ×1.30 |
| 木琴 `muqin` | VCSL 马林巴：`Marimba_hit_Outrigger_{C4,F3,F5,B4}_med_01.wav` | Versilian Studios（VCSL） | CC0 1.0 | 普通 C4 / 空格 F3 / 回车 F5 / 删除 B4；截到 160–360ms、淡出、RMS 归一 |
| 气泡 `qipao` | rubberduck《40 CC0 water / splash / slime SFX》：`bubble_02/01/03.ogg` | rubberduck | CC0 1.0 | 普通 `bubble_02` / 空格 `bubble_01` / 回车 `bubble_03` / 删除 = `bubble_02` 升调 ×1.30；截到 178–400ms |

来源页面：

- Kenney Interface Sounds — <https://kenney.nl/assets/interface-sounds> · <https://opengameart.org/content/interface-sounds>
- Keyboard Soundpack #1 — <https://opengameart.org/content/keyboard-soundpack-1-typing-and-single-keystrokes>
- VCSL（Versilian Community Sample Library）— <https://github.com/sgossner/VCSL>（LICENSE 为 CC0 1.0；`Idiophones/Struck Idiophones/Marimba`）
- 40 CC0 water / splash / slime SFX — <https://opengameart.org/content/40-cc0-water-splash-slime-sfx>
- Mechvibes — <https://github.com/hainguyents13/mechvibes>（MIT，Copyright (c) 2021 Hai Nguyen）
- OpenThock（Packs/mechvibes-*，键位切分来自 KeyClick 提交 d41edb5）— <https://github.com/wenayy/OpenThock>

处理与映射：

- 全部统一为 44.1 kHz、单声道、16-bit PCM，命名为
  `app/src/main/res/raw/kb_<style>_<standard|space|enter|delete>.wav`。
- 水滴 / 风铃：`tools/process_key_sound_sources.py`；
  Cherry / 琴弦 / 木琴 / 气泡：`tools/process_key_sound_sources_batch2.py`。
- 青瓷 / 木鱼：`tools/gen_key_sounds.py` 程序合成；红轴 / 茶轴 / 静电容：来自 Mechvibes 实录音，按同规则裁静音、淡化首尾、去直流、RMS 归一到 0.045（取 `30-down` 普通、`14-down` 删除、`57-down` 空格、`28-down` 回车）；
- 音色卡片的标志是 Compose Canvas 自绘的矢量线稿（键帽 / 音符 / 十字轴心与线性线 / 段落凸起 / 电容穹顶 / 青瓷杯 / 木鱼与槌 / 水滴 / 风铃 / 樱桃 / 里拉琴 / 木琴 / 气泡），
  见 `KeyEffectSettingsScreen.kt` 的 `KeySoundStyleIcon`。
