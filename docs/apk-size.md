# APK 体积体检（测量时间 2026-12-27，基于 0.4.56）

测量对象：`ZutoIME-0.4.56-arm64-v8a.apk`（68,952,117 字节 ≈ 65.8 MiB），条目 2,349 个。
通用包 `universal` 95,745,153 字节；x86_64 72,033,262 字节。已按 ABI 拆分，arm64 单包不含其它架构。

## 构成（压缩后 / 解压后）

| 区域 | 压缩后 MB | 解压后 MB | 主要条目 |
|---|---:|---:|---|
| lib/arm64-v8a | 22.6 | 61.5 | libonnxruntime.so 10.1/27.3，libsherpa-onnx-jni.so 8.6/23.1，librime_jni.so 2.9/7.8，libc++_shared.so 0.4 |
| classes.dex | 7.7 | 16.3 | R8 压缩后的单 dex |
| assets/rime_ice | 7.7 | 21.1 | cn_dicts/base.dict.yaml 5.83/15.4（雾凇基础词库），radical_pinyin 0.62，lua/lunar.db 0.28 |
| assets/association | 6.4 | 13.7 | lccc-base-v1.bin 2.37，lccc-words-v1 1.95，dict-words-v1 1.79，han-words-2-v1.bin 0.23，completions 0.18 |
| assets/rime | 5.3 | 13.3 | pinyin_simp_ext.dict.yaml 3.02/7.85（被 pinyin_simp.dict.yaml 的 import_tables 引用，不能删），pinyin_simp 0.83，wubi98 1.03，wubi86 0.54 |
| assets/rime_chinese | 3.4 | 8.0 | stroke_phrase 1.34，cyime_cangjie 0.52，opencc/STPhrases 0.46，stroke 0.34 |
| assets/handwriting | 1.7 | 2.7 | japanese_shinjitai_och.bin 0.79，japanese_visual_v1.bin 0.47 |
| assets/english_bigrams.txt | 1.3 | 4.4 | 滑行英文词对频次 |
| assets/glide_phrases.bin | 1.3 | 1.3 | 滑行短语（已不可再压） |
| resources.arsc | 1.2 | 1.2 | |
| assets/speech | 0.5 | 0.8 | silero_vad.onnx 0.50 |
| assets/gloss | 0.4 | 1.3 | japanese_core_dict.tsv 0.45 |

其余约 10 MB 分散在上百个小于 300 KB 的小文件、字体（ChaiPUA 0.25）、图片与 META-INF 签名块。

## 已经生效的瘦身措施（`app/build.gradle.kts`）

- ABI 拆分：arm64 单包 65.8 MiB，通用包 91.3 MiB。
- `packaging.dex.useLegacyPackaging = true` 与 `jniLibs.useLegacyPackaging = true`：dex 由 16.3 MB 不压缩改为压缩，省约 10 MB；native 库进 APK 为压缩存放。
- `isMinifyEnabled = true` + `isShrinkResources = true`（R8 + 资源压缩）。
- resource excludes：Apache Commons Beider-Morse 规则表、`DebugProbesKt.bin`、`kotlin-tooling-metadata.json`。
- `ignoreAssetsPatterns`：`ext.dict.yaml`、`tencent.dict.yaml`（增强词库走在线下载）、`t9_sentence.onnx`（九键长句模型停用）、`<dir>ppocr-v5`（拍照识别模型 21 MB 默认下载，`bundleModels=true` 的完整包才内置）。
- `pickFirsts`：`libonnxruntime.so`、`libc++_shared.so` 去重。
- `noCompress` 只放 OCR 模型（映射读取，省解压空间），其余模型保持压缩。

## 还能砍什么（都需要产品取舍，未实施）

1. **两个 ONNX Runtime 副本（已用 llvm-readelf / llvm-nm 验证）**：`libsherpa-onnx-jni.so` 的 NEEDED 只有 libandroid/liblog/libm/libdl/libc，没有 `libonnxruntime.so`，其 `.text` 约 18.1 MB 且含 onnxruntime 符号，说明它**静态内嵌**了一份 onnxruntime；同时 `libonnxruntime.so`（27.3 MB 解压）又独立存在给手写/OCR 等用。若重建 sherpa-onnx 改为链接共享 onnxruntime（或改成首次使用下载的语音插件），预计压缩后 APK 省 **6–8 MB**。这是第 1 优先项。
2. **模型/联想库按需下载**：association 6.4 MB + handwriting 1.7 MB + gloss 0.4 MB ≈ **8.5 MB**；插件/模型下载通道已有，只需把首次使用改成“安装后自动下载”，会影响首次离线体验。
3. **非拼音方案按需下发**：wubi86/wubi98（1.5 MB）+ rime_chinese 3.4 MB（笔画/仓颉/opencc）+ rime_ice 里非拼音方案词表，预计 **4–5 MB**；代价是用户切换这些方案时要联网下载。
4. `pinyin_simp_ext`（3.0 MB）与 `rime_ice/cn_dicts/base.dict.yaml`（5.8 MB）是核心拼音词库，不能删；APK 里已 deflate，改为自带压缩不会更小。
5. classes.dex（7.7 MB 压缩后）已过 R8 + 资源压缩，继续优化收益有限。

## 结论

不改功能的前提下，最值得做的是第 1 项（确认 sherpa-onnx 是否重复携带 onnxruntime）与第 2 项（把联想库/手写模型改成按需下载）；两项合计有潜力把 arm64 包从 65.8 MiB 降到约 47–50 MiB。


## 2026-12-27 追加：0.4.57 已落实第 1 项

- 语音运行时改为共享链接版 `sherpa-onnx-1.13.8.aar`（去掉其自带 `libonnxruntime.so` 与 c-api/cxx-api），统一用应用里的 1.28.0 `libonnxruntime.so`。
- arm64 APK 68,952,117 → **61,932,472 字节（−7.02 MB，−10.2%）**；universal 95.7 MB → 80.9 MB。
- 剩余可选空间：联动联想库 6.4 MB / 手写 1.7 MB / 日文 0.4 MB 按需下载（≈8.5 MB，需要托管包），本轮未动。
