# 按键音色素材来源与许可

「按键效果 → 按键音效 → 按键音色」的六种音色：

| 音色 | 来源 | 作者 | 许可 | 说明 |
| --- | --- | --- | --- | --- |
| Rain75 紫薇轴 `mahjong` | 用户实录 | 项目用户 | 随项目 | 默认音色；原有素材，未改 |
| 经典音色 `default` | 应用自带（屏幕键盘原音） | 上游 CyIME | GPL-3.0 | 原有素材，未改 |
| 青瓷 `qingci` | 本项目程序合成，见 `tools/gen_key_sounds.py` | Zuto 项目 | GPL-3.0 | 瓷质回响，模态合成 + 噪声敲击 |
| 木鱼 `muyu` | 本项目程序合成，见 `tools/gen_key_sounds.py` | Zuto 项目 | GPL-3.0 | 木质敲击，模态合成 + 木槌噪声 |
| 水滴 `shuidi` | [Kenney Interface Sounds](https://kenney.nl/assets/interface-sounds)（[OpenGameArt 镜像](https://opengameart.org/content/interface-sounds)）的 `drop_001/002/004/003.ogg` | Kenney（kenney.nl） | CC0 1.0 | 裁剪静音、首尾淡入淡出、去直流、响度归一；删除键截到 115ms |
| 风铃 `fengling` | 同一套的 `glass_005/006/001/002.ogg` | Kenney（kenney.nl） | CC0 1.0 | 同上；回车用的 `glass_001` 截到 240ms |

- 打包下载（2026-12-20）：<https://opengameart.org/sites/default/files/kenney_interfaceSounds.zip>
- CC0 1.0 不要求署名，这里仍记录来源；原素材包内的 `License.txt` 就是 CC0 声明。
- 映射：普通键 / 空格 / 回车 / 删除。
  - 水滴：`drop_001` / `drop_002` / `drop_004` / `drop_003`（115ms）
  - 风铃：`glass_005` / `glass_006` / `glass_001`（240ms） / `glass_002`
- 处理后统一为 44.1 kHz、单声道、16-bit PCM，命名为
  `app/src/main/res/raw/kb_{shuidi,fengling}_{standard,space,enter,delete}.wav`。
  处理脚本：[`tools/process_key_sound_sources.py`](../tools/process_key_sound_sources.py)（输入为 ffmpeg 解码成 44.1k/单声道 wav 的源文件）。
- 音色卡片上的标志是 Compose Canvas 自绘的矢量线稿（键帽 / 音符 / 青瓷杯 / 木鱼与槌 / 水滴 / 风铃），见
  `KeyEffectSettingsScreen.kt` 的 `KeySoundStyleIcon`。
