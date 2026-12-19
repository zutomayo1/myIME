# Zuto（ZutoIME）修改声明与署名

Zuto 是 [CyIME](https://github.com/Cyletix/CyIME) 1.16.13 的修改版；CyIME 基于 [Xime](https://github.com/ximeiorg/Xime) 与 [Rime](https://rime.im/) 引擎，fork 自 Xime。本项目遵循 **GNU General Public License v3.0**（见 [LICENSE](LICENSE)），上游版权、作者署名与第三方许可声明全部保留。

- 源码仓库：<https://github.com/zutomayo1/myIME>，分支 `mozhu`
- 修改起始日期：2026-12-18
- 发布签名：`mozhu-release.jks`（别名 `mozhu`，RSA 2048，有效期至 2054-05-02）
- 签名证书 SHA-256：`06:4E:6F:71:16:7A:C1:47:FC:92:74:28:C8:0C:1A:1C:9B:01:D0:4B:64:C5:82:07:4C:BB:10:9B:31:12:A7:F7`

## 与上游的主要差异

- 应用名 **Zuto**、包名 `com.zuto.ime`、启动图标与 Zuto 品牌；`namespace` 保留 `com.kingzcheung.xime`，协议与格式标识（`cyime://`、mDNS、`X-CyIME-*`、Rime 方案与资源文件名）不变，以便兼容已有配置、词库与插件。
- 版本号独立编号（当前 `0.1.0` / `versionCode 1`），APK 命名 `ZutoIME-<版本>[-full][-debug]-<abi>.apk`。
- 应用内更新地址指向本仓库 Releases：`https://api.github.com/repos/zutomayo1/myIME/releases`；安装完整性自检的官方证书指纹改为 Zuto 发布证书（不再认可上游 CyIME 证书 `e0d419cb…`）。
- 设置中心重构为五套风格各有骨架：流光、素雅、Miuix、Material 3 Expressive、iOS 简约。
- 独立发布签名；上游作者的签名密钥不在本仓库中。
- 键盘、输入方案与引擎跟随上游，未列明的修改以仓库提交历史（`git log`）为准。

## 子模块与可复现源码

输入引擎子模块保留为上游仓库的 commit，本地改动不进上游子模块历史，而是以可审计的补丁形式随父仓库提供，构建时自动应用（见 `app/build-logic/tasks-source-patches.gradle.kts` 与 `app/src/main/jni/cmake/`）：

- `patches/cyime-librime.patch` → `app/src/main/jni/librime`
- `patches/cyime-lua-android.patch` → `app/src/main/jni/librime-lua-deps`
- `patches/cyime-rime-schema.patch` → `app/src/main/assets/rime`
- `app/src/main/jni/cmake/OctagramT9.patch` → `app/src/main/jni/librime-octagram`
- `app/src/main/jni/cmake/LuaCollector.patch` → `app/src/main/jni/librime-lua`

首次构建后这些子模块工作区会显示为已修改（补丁已打上），**不要 `git checkout`/还原它们**，否则会丢失 CyIME 的引擎改动。每个发布 tag 对应的仓库提交（含 `.gitmodules` 记录的 commit 与上述补丁文件）即对应源码；获取方式：

```bash
git clone --recursive -b mozhu https://github.com/zutomayo1/myIME.git
cd myIME && git checkout <tag>
# 子模块会停在记录的 commit；构建前 Gradle 会自动打上 patches/
./gradlew :app:assembleRelease   # 构建步骤与双 ABI 约定见 docs/packaging.md、docs/release-checklist.md
```

## 品牌与商标

- **Zuto** 名称、Z 字图标与 Zuto 发布证书归本项目所有。
- CyIME、Xime 名称、Logo 及官方标识归各自权利人所有，见 [TRADEMARKS.md](TRADEMARKS.md)；本仓库不以 CyIME/Xime 官方名义发布，也不包含其官方签名包。
- 第三方组件、模型与数据仍按各自许可分发（见 `app/src/main/assets/NOTICE.txt`）：
  - `libcytranslate.so` 来自 GPL-2.0 的 slimt，作为独立动态库随 APK 分发；
  - 部分联想/手写模型与数据为非商业许可（如 MathWriting 为 CC BY-NC-SA 4.0、部分模型为 CC BY-NC-SA），对外发布时请保留相应声明且不得商用未经许可的模型。
  - 按键音色「水滴」「风铃」「琴弦」使用 Kenney Interface Sounds、「Cherry 原声」使用 Unicae Games Keyboard Soundpack #1、「木琴」使用 VCSL 马林巴、「气泡」使用 rubberduck 水泡音效（均为 CC0 1.0 裁剪/调响度后的样本）；「青瓷」「木鱼」为本项目程序合成。来源与改动见 [docs/key-sound-credits.md](docs/key-sound-credits.md)。

## 联系方式

问题与缺陷请开 [GitHub Issues](https://github.com/zutomayo1/myIME/issues)。上游 CyIME 的问题请反馈给 [Cyletix/CyIME](https://github.com/Cyletix/CyIME/issues)，不要算到上游作者头上。
