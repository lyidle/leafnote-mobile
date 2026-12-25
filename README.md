<h1 align="center"><img src="docs/cover.svg" width="100%" alt="墨页 · LeafNote 手机版"></h1>

<div align="center">

**随手写下想法，整理成分组，把 Markdown 带到电脑上接着写。**

[上手指南](docs/guide.md)　·　[资料导出](docs/library.md)　·　[插件中心](docs/plugins.md)　·　[开发与验收](docs/build.md)　·　[源码地图](sourcemap/INDEX.md)　·　[桌面版](https://github.com/lyidle/leafnote-desktop)

</div>

| [![安卓双列笔记](docs/notes.png)](docs/notes.png) | [![安卓清单与引用预览](docs/preview.png)](docs/preview.png) | [![安卓批量整理](docs/multi.png)](docs/multi.png) |
| :---: | :---: | :---: |
| 双列笔记 | 清单与引用预览 | 批量整理 |

<p align="center"><sub>Android 16 模拟器实拍 · 演示数据 · 点击图片可查看原图</sub></p>

## 从一篇笔记开始

在「设置 → 应用字体」切换**霞鹜文楷**与 **Mochi Mono**，默认使用文楷。编辑与预览共用所选字体，Markdown 原文保持不变。

1. **记录**　点右下角的加号，或从「更多操作」导入 Markdown 与纯文本。编辑时自动保存。撤销、重做和文内查找都在编辑页。
2. **整理**　用双列卡片浏览摘要，或切到单列列表。点左上角的分组名切换范围，长按笔记可批量移动或永久删除。
3. **核对**　在预览里勾选清单，回到编辑页就能看到对应的 Markdown 标记。删除时先核对确认提示，确认后无法在应用里恢复。
4. **带到电脑**　在「更多操作 → 导出笔记库」生成包含分组目录和正文的 ZIP。解压后，用桌面版打开「笔记」文件夹。[了解导出内容](docs/library.md)

> **从旧版升级前**，请先恢复仍需保留的已删除笔记并导出。新版首次打开时会清理旧回收站里的笔记，正常笔记和分组保留。

<details>
<summary>查看编辑工具栏、笔记分组和插件中心</summary>

| [![安卓Markdown 编辑](docs/editor.png)](docs/editor.png) | [![安卓笔记分组](docs/groups.png)](docs/groups.png) | [![安卓插件中心 · 深色模式](docs/plugins.png)](docs/plugins.png) |
| :---: | :---: | :---: |
| Markdown 编辑 | 笔记分组 | 插件中心 · 深色模式 |

</details>

## 版本与平台

当前版本 **0.1.0**。Android 构建号 **106**，通用签名 APK 约 **13.61 MiB**。在 Android 16 x86_64 模拟器上覆盖安装后，系统设置显示应用本体为 **17.20 MB**，不含个人数据和缓存。APK 启用了 R8 和资源收缩，安装占用随设备和系统而变。

| 平台 | 系统和架构 | 界面与验收范围 |
| --- | --- | --- |
| Android | 8.0 起，API 26–36，目标 API 36 | Jetpack Compose。已在 Android 8.0 和 16 的 x86_64 模拟器安装正式包，检查启动和横竖屏，另在 16 检查夜间模式和覆盖升级。 |
| iOS | 16.0 起，arm64 设备，Apple 芯片和 Intel 模拟器目标 | SwiftUI。Swift 语法、存储和导出格式已检查，完整构建和签名需在 Xcode 验证。 |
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
