# 墨页手机端构建与验证

[使用指南](guide.md) · [插件开发](plugins.md) · [代码许可](../LICENSE) · [第三方声明](../THIRD-PARTY.txt) · [桌面仓库](https://github.com/lyidle/leafnote-desktop)

这是独立的 `leafnote-mobile` 工程。Android、iOS 和鸿蒙手机共用 Kotlin 业务规则。每个平台使用自己的界面、文件选择器与本地存储。应用标识为 `org.leafnote.mobile`。

| 位置 | 职责 |
| --- | --- |
| [shared](../shared/src/commonMain/kotlin) | 笔记内容、Markdown 预览、模板和插件订阅规则 |
| [androidApp](../androidApp/src/main/kotlin) | Jetpack Compose、Activity、ViewModel 和 Android 平台接口 |
| [ios](../ios/Sources) | SwiftUI、SQLite 和文件导入导出 |
| [harmony](../harmony/entry/src/main/ets) | ArkUI 页面和系统服务 |
| [harmony/core](../harmony/core) | Kotlin/Native 静态库和 ArkTS 调用入口 |
| [plugins](../plugins/catalog.tsv) | 内置离线目录，三个平台打包同一份内容 |

## Android

使用 JDK 17、Android SDK 36 和 Build Tools 35.0.0。设置 `JAVA_HOME` 与 `ANDROID_HOME` 或将 SDK 位置写到本机 `local.properties`。项目固定 Gradle Wrapper、Kotlin 和 Android Gradle Plugin 的版本。首次构建需要访问依赖仓库。

在仓库根执行以下命令。Windows PowerShell 下用 `.\gradlew.bat` 替换 `./gradlew`。

```sh
node scripts/check/plugins.mjs
./gradlew :shared:jvmTest :androidApp:testDebugUnitTest
./gradlew :androidApp:lintDebug :androidApp:lintRelease
./gradlew :androidApp:assembleDebug :androidApp:assembleRelease
```

- Android 最低 API 26。调试版可用 `./gradlew :androidApp:installDebug` 安装到专用测试设备。
- 发布包位于 `androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk`。构建使用 R8、资源收缩和库语言过滤。原生库随通用 APK 压缩，安装时只提取当前 ABI。
- 使用自己的发布证书对齐并签名，随后运行 `apksigner verify --verbose`。不要将密钥、密码、签名参数或设备数据提交到仓库。
- [共享测试](../shared/src/commonTest/kotlin)覆盖内容规则、订阅状态和异常输入。[Android 测试](../androidApp/src/test/kotlin)覆盖保存失败重试与写入中的撤销。JVM 测试也会编译鸿蒙手机使用的业务入口。

## iOS

在 macOS 安装 Xcode、XcodeGen 和 JDK 17，完成 Xcode 初始化。根工程同时配置 Android 模块，准备好上述 Android SDK。运行以下命令生成工程并检查 iOS 16 及以上的模拟器目标。

```sh
cd ios
xcodegen generate
xcodebuild -project LeafNote.xcodeproj -scheme LeafNote -configuration Debug \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

[工程声明](../ios/project.yml)的构建阶段会运行 `:shared:embedAndSignAppleFrameworkForXcode` 生成静态 `LeafCore`。在 Xcode 选择自己的开发团队后再真机运行或归档。生成的 Xcode 工程、描述文件和派生目录留在本机。

在含有 Swift 和 SQLite3 模块的环境，还能从仓库根单独验证存储逻辑。

```sh
swiftc ios/Sources/Storage/*.swift ios/Tests/StorageCheck.swift -o "$TMPDIR/leafnote-storage-check"
"$TMPDIR/leafnote-storage-check"
```

## 鸿蒙手机

目标为 HarmonyOS 5.1.0 API 18、arm64-v8a。准备 Bash、JDK 17、HarmonyOS SDK、Node.js、OHPM 和 Hvigor，将 `DEVECO_SDK_HOME` 指向 SDK 目录，确认 `ohpm` 与 `hvigorw` 可在命令行使用。独立的 [Kotlin 构建](../harmony/core/settings.gradle.kts)使用支持 `ohosArm64` 的 2.2.21-1.3.0 工具链。

```sh
./harmony/build.sh
```

脚本先链接 `libappcore.a`，再将桥接层、插件目录与许可一起打包到 `harmony/entry/build/default/outputs/default/`。分开构建时先执行 `./gradlew -p harmony/core linkReleaseStaticOhosArm64`，确认产物与当前源码一致后运行 `CORE_READY=1 ./harmony/build.sh`。未配置签名的 HAP 只用于检查内容，真机验证请在 DevEco Studio 配置本机签名。

## 交付前

检查离线启动、返回手势、深浅主题、窄屏和横屏、导入取消、权限撤回、保存失败、冷启动恢复以及插件的订阅到移除流程。使用同一测试设备、数据集和发布配置记录包体、系统应用占用、空闲和操作时的资源使用。区分模拟器结果和真机数据。变更依赖后复核随包声明和许可。
