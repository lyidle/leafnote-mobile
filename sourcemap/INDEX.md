# 墨页手机端源码地图

[仓库首页](../README.md) · [构建与验收](../docs/build.md) · [插件开发](../docs/plugins.md)

在仓库根目录执行 `node sourcemap/map.mjs check` 检查文件归属和应用标识。新增模块时先在 [project.json](project.json) 指定目录，再用 `node sourcemap/map.mjs update` 更新本页。

| 模块 | 职责 | 文件数 |
| --- | --- | ---: |
| [共享业务](#共享业务) | 文件编解码、Markdown 分段、日期模板、插件订阅与更新 | 5 |
| [测试](#测试) | 共享层与桥接契约、Android 本地逻辑、Swift 存储回归 | 6 |
| [安卓应用](#安卓应用) | Compose 界面、草稿、自动保存、预览和文件权限 | 21 |
| [苹果应用](#苹果应用) | SwiftUI 界面、本地存储、文件处理和系统集成 | 18 |
| [鸿蒙应用](#鸿蒙应用) | ArkUI 界面、生命周期、系统服务和原生接口 | 23 |
| [鸿蒙共享层](#鸿蒙共享层) | Kotlin/Native 静态库、业务入口、ArkTS 桥接协议 | 4 |
| [插件与语言](#插件与语言) | 离线插件目录与开发菜单文案，手机界面使用简体中文 | 2 |
| [开发与分发](#开发与分发) | 构建入口、开发菜单、隔离验收和签名验证 | 24 |
| [离线字体](#离线字体) | 霞鹜文楷与 Mochi Mono 完整字库、原始许可及校验 | 4 |

## 共享业务

文件编解码、Markdown 分段、日期模板、插件订阅与更新

- [shared/src/commonMain/kotlin/org/leafnote/mobile/core/markdown/Markdown.kt](../shared/src/commonMain/kotlin/org/leafnote/mobile/core/markdown/Markdown.kt)
- [shared/src/commonMain/kotlin/org/leafnote/mobile/core/notes/NoteFiles.kt](../shared/src/commonMain/kotlin/org/leafnote/mobile/core/notes/NoteFiles.kt)
- [shared/src/commonMain/kotlin/org/leafnote/mobile/core/plugins/Actions.kt](../shared/src/commonMain/kotlin/org/leafnote/mobile/core/plugins/Actions.kt)
- [shared/src/commonMain/kotlin/org/leafnote/mobile/core/plugins/Catalog.kt](../shared/src/commonMain/kotlin/org/leafnote/mobile/core/plugins/Catalog.kt)
- [shared/src/commonMain/kotlin/org/leafnote/mobile/core/plugins/PluginCenter.kt](../shared/src/commonMain/kotlin/org/leafnote/mobile/core/plugins/PluginCenter.kt)

## 测试

共享层与桥接契约、Android 本地逻辑、Swift 存储回归

- [androidApp/src/test/kotlin/org/leafnote/mobile/data/NoteSummaryTest.kt](../androidApp/src/test/kotlin/org/leafnote/mobile/data/NoteSummaryTest.kt)
- [androidApp/src/test/kotlin/org/leafnote/mobile/editor/DraftTest.kt](../androidApp/src/test/kotlin/org/leafnote/mobile/editor/DraftTest.kt)
- [ios/Tests/StorageCheck.swift](../ios/Tests/StorageCheck.swift)
- [shared/src/commonTest/kotlin/org/leafnote/mobile/core/NotesTest.kt](../shared/src/commonTest/kotlin/org/leafnote/mobile/core/NotesTest.kt)
- [shared/src/commonTest/kotlin/org/leafnote/mobile/core/PluginCenterTest.kt](../shared/src/commonTest/kotlin/org/leafnote/mobile/core/PluginCenterTest.kt)
- [shared/src/jvmTest/kotlin/org/leafnote/mobile/bridge/PortalTest.kt](../shared/src/jvmTest/kotlin/org/leafnote/mobile/bridge/PortalTest.kt)

## 安卓应用

Compose 界面、草稿、自动保存、预览和文件权限

- [androidApp/build.gradle.kts](../androidApp/build.gradle.kts)
- [androidApp/src/main/AndroidManifest.xml](../androidApp/src/main/AndroidManifest.xml)
- [androidApp/src/main/kotlin/org/leafnote/mobile/MainActivity.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/MainActivity.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/NotesModel.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/NotesModel.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/data/NoteSummary.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/data/NoteSummary.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/data/Notebook.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/data/Notebook.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/data/TextFiles.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/data/TextFiles.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/editor/Document.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/editor/Document.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/editor/Draft.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/editor/Draft.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/editor/Preview.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/editor/Preview.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/library/Shelf.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/library/Shelf.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/plugins/PluginPage.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/plugins/PluginPage.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/plugins/Plugins.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/plugins/Plugins.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/Controls.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/Controls.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/EmptyState.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/EmptyState.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/FontLoader.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/FontLoader.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/FontSettings.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/FontSettings.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/LicensePage.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/LicensePage.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/Preferences.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/Preferences.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/Symbols.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/Symbols.kt)
- [androidApp/src/main/kotlin/org/leafnote/mobile/ui/Theme.kt](../androidApp/src/main/kotlin/org/leafnote/mobile/ui/Theme.kt)

## 苹果应用

SwiftUI 界面、本地存储、文件处理和系统集成

- [ios/Sources/Application.swift](../ios/Sources/Application.swift)
- [ios/Sources/Design/Appearance.swift](../ios/Sources/Design/Appearance.swift)
- [ios/Sources/Design/FontSettings.swift](../ios/Sources/Design/FontSettings.swift)
- [ios/Sources/Design/LicenseView.swift](../ios/Sources/Design/LicenseView.swift)
- [ios/Sources/Design/NavigationFonts.swift](../ios/Sources/Design/NavigationFonts.swift)
- [ios/Sources/Design/Segments.swift](../ios/Sources/Design/Segments.swift)
- [ios/Sources/Notes/DocumentScreen.swift](../ios/Sources/Notes/DocumentScreen.swift)
- [ios/Sources/Notes/Draft.swift](../ios/Sources/Notes/Draft.swift)
- [ios/Sources/Notes/MarkdownPreview.swift](../ios/Sources/Notes/MarkdownPreview.swift)
- [ios/Sources/Notes/Notebook.swift](../ios/Sources/Notes/Notebook.swift)
- [ios/Sources/Notes/Shelf.swift](../ios/Sources/Notes/Shelf.swift)
- [ios/Sources/Plugins/CatalogNetwork.swift](../ios/Sources/Plugins/CatalogNetwork.swift)
- [ios/Sources/Plugins/PluginCard.swift](../ios/Sources/Plugins/PluginCard.swift)
- [ios/Sources/Plugins/PluginScreen.swift](../ios/Sources/Plugins/PluginScreen.swift)
- [ios/Sources/Plugins/PluginStore.swift](../ios/Sources/Plugins/PluginStore.swift)
- [ios/Sources/Storage/Files.swift](../ios/Sources/Storage/Files.swift)
- [ios/Sources/Storage/NoteTable.swift](../ios/Sources/Storage/NoteTable.swift)
- [ios/project.yml](../ios/project.yml)

## 鸿蒙应用

ArkUI 界面、生命周期、系统服务和原生接口

- [harmony/AppScope/app.json5](../harmony/AppScope/app.json5)
- [harmony/entry/src/main/cpp/CMakeLists.txt](../harmony/entry/src/main/cpp/CMakeLists.txt)
- [harmony/entry/src/main/cpp/bridge.cpp](../harmony/entry/src/main/cpp/bridge.cpp)
- [harmony/entry/src/main/cpp/font_decode.h](../harmony/entry/src/main/cpp/font_decode.h)
- [harmony/entry/src/main/cpp/fonts.cpp](../harmony/entry/src/main/cpp/fonts.cpp)
- [harmony/entry/src/main/ets/common/Controls.ets](../harmony/entry/src/main/ets/common/Controls.ets)
- [harmony/entry/src/main/ets/common/Core.ets](../harmony/entry/src/main/ets/common/Core.ets)
- [harmony/entry/src/main/ets/common/Files.ets](../harmony/entry/src/main/ets/common/Files.ets)
- [harmony/entry/src/main/ets/common/FontSettings.ets](../harmony/entry/src/main/ets/common/FontSettings.ets)
- [harmony/entry/src/main/ets/common/Fonts.ets](../harmony/entry/src/main/ets/common/Fonts.ets)
- [harmony/entry/src/main/ets/common/Preferences.ets](../harmony/entry/src/main/ets/common/Preferences.ets)
- [harmony/entry/src/main/ets/common/Rows.ets](../harmony/entry/src/main/ets/common/Rows.ets)
- [harmony/entry/src/main/ets/entryability/EntryAbility.ets](../harmony/entry/src/main/ets/entryability/EntryAbility.ets)
- [harmony/entry/src/main/ets/notes/Notebook.ets](../harmony/entry/src/main/ets/notes/Notebook.ets)
- [harmony/entry/src/main/ets/notes/Preview.ets](../harmony/entry/src/main/ets/notes/Preview.ets)
- [harmony/entry/src/main/ets/pages/Editor.ets](../harmony/entry/src/main/ets/pages/Editor.ets)
- [harmony/entry/src/main/ets/pages/Index.ets](../harmony/entry/src/main/ets/pages/Index.ets)
- [harmony/entry/src/main/ets/pages/License.ets](../harmony/entry/src/main/ets/pages/License.ets)
- [harmony/entry/src/main/ets/pages/Plugins.ets](../harmony/entry/src/main/ets/pages/Plugins.ets)
- [harmony/entry/src/main/ets/pages/Settings.ets](../harmony/entry/src/main/ets/pages/Settings.ets)
- [harmony/entry/src/main/ets/plugins/Card.ets](../harmony/entry/src/main/ets/plugins/Card.ets)
- [harmony/entry/src/main/ets/plugins/Catalog.ets](../harmony/entry/src/main/ets/plugins/Catalog.ets)
- [harmony/entry/src/main/module.json5](../harmony/entry/src/main/module.json5)

## 鸿蒙共享层

Kotlin/Native 静态库、业务入口、ArkTS 桥接协议

- [harmony/core/build.gradle.kts](../harmony/core/build.gradle.kts)
- [harmony/core/src/commonMain/kotlin/Portal.kt](../harmony/core/src/commonMain/kotlin/Portal.kt)
- [harmony/core/src/commonMain/kotlin/Product.kt](../harmony/core/src/commonMain/kotlin/Product.kt)
- [harmony/core/src/ohosArm64Main/kotlin/Entry.kt](../harmony/core/src/ohosArm64Main/kotlin/Entry.kt)

## 插件与语言

离线插件目录与开发菜单文案，手机界面使用简体中文

- [locales/dev.zh-CN.json](../locales/dev.zh-CN.json)
- [plugins/catalog.tsv](../plugins/catalog.tsv)

## 开发与分发

构建入口、开发菜单、隔离验收和签名验证

- [build.gradle.kts](../build.gradle.kts)
- [gradle/wrapper/gradle-wrapper.properties](../gradle/wrapper/gradle-wrapper.properties)
- [harmony/build.sh](../harmony/build.sh)
- [harmony/prepare-brotli.mjs](../harmony/prepare-brotli.mjs)
- [scripts/check/plugins.mjs](../scripts/check/plugins.mjs)
- [scripts/dev.mjs](../scripts/dev.mjs)
- [scripts/dev.ps1](../scripts/dev.ps1)
- [scripts/dev/actions.mjs](../scripts/dev/actions.mjs)
- [scripts/dev/android.mjs](../scripts/dev/android.mjs)
- [scripts/dev/emulator.mjs](../scripts/dev/emulator.mjs)
- [scripts/dev/fonts.mjs](../scripts/dev/fonts.mjs)
- [scripts/dev/menu.mjs](../scripts/dev/menu.mjs)
- [scripts/dev/run.mjs](../scripts/dev/run.mjs)
- [scripts/dev/screen.mjs](../scripts/dev/screen.mjs)
- [scripts/dev/test.mjs](../scripts/dev/test.mjs)
- [scripts/fonts.mjs](../scripts/fonts.mjs)
- [scripts/sign.ps1](../scripts/sign.ps1)
- [scripts/signing/android.sha256](../scripts/signing/android.sha256)
- [scripts/signing/archive.ps1](../scripts/signing/archive.ps1)
- [scripts/signing/backup.ps1](../scripts/signing/backup.ps1)
- [scripts/signing/vault.ps1](../scripts/signing/vault.ps1)
- [settings.gradle.kts](../settings.gradle.kts)
- [shared/build.gradle.kts](../shared/build.gradle.kts)
- [sourcemap/map.mjs](../sourcemap/map.mjs)

## 离线字体

霞鹜文楷与 Mochi Mono 完整字库、原始许可及校验

- [fonts/LXGWWenKai-Regular.br](../fonts/LXGWWenKai-Regular.br)
- [fonts/MochiMono-Regular.br](../fonts/MochiMono-Regular.br)
- [fonts/OFL-LXGW.txt](../fonts/OFL-LXGW.txt)
- [fonts/OFL.txt](../fonts/OFL.txt)
