# 按键音色素材来源与许可

「按键效果 → 按键音效 → 按键音色」现有十三种音色：

| 音色 | 来源 | 作者 | 许可 | 说明 |
| --- | --- | --- | --- | --- |
| Rain75 紫薇轴 `mahjong` | 用户实录 | 项目用户 | 随项目 | 默认音色；原有素材，未改 |
| 经典音色 `default` | 应用自带（屏幕键盘原音） | 上游 CyIME | GPL-3.0 | 原有素材，未改 |
| 红轴 `hongzhou` | `tools/gen_key_sounds.py` 程序合成 | Zuto 项目 | GPL-3.0 | 线性轴：低频模态 + 轻噪声敲击，105–165ms |
| 茶轴 `chazhou` | `tools/gen_key_sounds.py` 程序合成 | Zuto 项目 | GPL-3.0 | 微段落：中频模态 + 两段噪声敲击，112–172ms |
| 静电容 `jingdianrong` | `tools/gen_key_sounds.py` 程序合成 | Zuto 项目 | GPL-3.0 | 厚实闷响：更低基频 + 柔和敲击，125–190ms |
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

处理与映射：

- 全部统一为 44.1 kHz、单声道、16-bit PCM，命名为
  `app/src/main/res/raw/kb_<style>_<standard|space|enter|delete>.wav`。
- 水滴 / 风铃：`tools/process_key_sound_sources.py`；
  Cherry / 琴弦 / 木琴 / 气泡：`tools/process_key_sound_sources_batch2.py`。
- 红轴 / 茶轴 / 静电容 / 青瓷 / 木鱼：`tools/gen_key_sounds.py`（合成脚本；本次红/茶/静电容的 wav 由同公式的 Node 脚本生成，纯程序合成无外部素材）；
- 音色卡片的标志是 Compose Canvas 自绘的矢量线稿（键帽 / 音符 / 十字轴心与线性线 / 段落凸起 / 电容穹顶 / 青瓷杯 / 木鱼与槌 / 水滴 / 风铃 / 樱桃 / 里拉琴 / 木琴 / 气泡），
  见 `KeyEffectSettingsScreen.kt` 的 `KeySoundStyleIcon`。
