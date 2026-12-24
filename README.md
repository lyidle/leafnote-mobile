<h1 align="center"><img src="docs/cover.svg" width="100%" alt="墨页 · LeafNote 手机版"></h1>

<div align="center">

**随手记下一段 Markdown，把草稿整理成清单。**

[上手指南](docs/guide.md)　·　[插件中心](docs/plugins.md)　·　[开发与验收](docs/build.md)　·　[源码地图](sourcemap/INDEX.md)　·　[桌面版](https://github.com/lyidle/leafnote-desktop)

</div>

| [![安卓笔记与正文摘要](docs/notes.png)](docs/notes.png) | [![安卓清单与引用预览](docs/preview.png)](docs/preview.png) | [![安卓插件中心 · 深色模式](docs/plugins.png)](docs/plugins.png) |
| :---: | :---: | :---: |
| 笔记与正文摘要 | 清单与引用预览 | 插件中心 · 深色模式 |

<p align="center"><sub>Android 16 模拟器实拍 · 演示数据 · 点击图片可查看原图</sub></p>

## 从一篇笔记开始

在「设置 → 应用字体」切换**霞鹜文楷**与 **Mochi Mono**，默认使用文楷。编辑与预览共用所选字体，Markdown 原文保持不变。

1. **记录**　新建笔记，或导入 UTF-8 的 Markdown 和纯文本文件。导入会创建本地副本，编辑时自动保存。
2. **排版**　在编辑与预览间切换，核对标题、清单和引用。常用的 Markdown 标记可以从键盘上方的工具栏插入。
3. **找回**　按标题或正文搜索，置顶常用笔记。误删后从回收站恢复。需要转到电脑继续写时，导出 Markdown 文件。

<details>
<summary>查看编辑工具栏与 Markdown 源文</summary>

<p align="center"><img src="docs/editor.png" alt="Markdown 编辑页" width="320"></p>

</details>

## 版本与平台

当前版本 **0.1.0**。Android 构建号 **104**，通用签名 APK 约 **13.52 MiB**。在 Android 16 x86_64 模拟器上覆盖安装后，系统设置显示应用本体为 **16.93 MB**，不含个人数据和缓存。APK 启用了 R8 和资源收缩，安装占用随设备和系统而变。

| 平台 | 系统和架构 | 界面与验收范围 |
| --- | --- | --- |
| Android | 8.0 起，API 26–36，目标 API 36 | Jetpack Compose。已在 Android 8.0 和 16 的 x86_64 模拟器安装正式包，检查启动和横竖屏，另在 16 检查夜间模式和覆盖升级。 |
| iOS | 16.0 起，arm64 设备，Apple 芯片和 Intel 模拟器目标 | SwiftUI。Swift 语法和存储逻辑已检查，完整构建和签名需在 Xcode 验证。 |
| 鸿蒙手机 | HarmonyOS 5.1.0，API 18，arm64-v8a | ArkUI 与 Kotlin/Native。已构建未签名 HAP，设备运行需要本地签名。 |

三个客户端使用 Kotlin Multiplatform 共享业务规则，分别使用平台文件选择器与本机存储。手机和电脑可以订阅同一类插件，个人数据分别保存在各设备上。

## 插件中心

打开 **设置 → 插件中心**，搜索并预览 Markdown 模板。订阅后到「已安装」启用，用模板新建笔记时会自动填入日期和时间。

离线时仍可使用内置目录和已订阅内容。遇到标识相同、来源或作者不同的插件，应用会保留原订阅，可点「查看旧版」核对。更新与卸载由你决定。

想分享自己的作品，可以从[内置目录](plugins/catalog.tsv)复制一条记录，按[插件制作与投稿](docs/plugins.md)校验并提交到[社区目录](https://github.com/lyidle/leafnote-desktop/blob/main/plugins/catalog.tsv)。插件只保存模板文字，不运行第三方脚本。

## 字体与离线使用

[霞鹜文楷](https://github.com/lxgw/LxgwWenKai/releases/tag/v1.530)与 [Mochi Mono](https://github.com/Euphrosina/mochi-mono) 随应用提供。两套字体均保留完整的 Regular 字库，离线可用。字体许可见[霞鹜文楷](fonts/OFL-LXGW.txt)和 [Mochi Mono](fonts/OFL.txt)。

## 开发与签名

准备 Node.js 20 或更新版本、JDK 17、Android SDK 36 和 Build Tools 35.0.0。Windows 运行 [`.\scripts\dev.ps1`](scripts/dev.ps1)，其他平台使用同一个 [Node.js 菜单](scripts/dev.mjs)。

```sh
node scripts/dev.mjs
node scripts/dev.mjs check
node scripts/dev.mjs android-qa --plan
node scripts/dev.mjs release
```

开发包使用 `org.leafnote.mobile.dev`，可与正式包 `org.leafnote.mobile` 共存。正式包签名只在本机进行，仓库仅保存[发布证书指纹](scripts/signing/android.sha256)。环境配置、隔离模拟器、验签步骤和其他平台构建见[构建指南](docs/build.md)。

[维护约定](AGENTS.md) · [GPL-3.0-only](LICENSE) · [第三方许可](THIRD-PARTY.txt)
