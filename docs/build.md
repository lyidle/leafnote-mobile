# 墨页手机端构建与验证

[使用指南](guide.md) · [资料格式与校验](library.md) · [插件开发](plugins.md) · [代码许可](../LICENSE) · [第三方声明](../THIRD-PARTY.txt) · [桌面仓库](https://github.com/lyidle/leafnote-desktop)

这是独立的 `leafnote-mobile` 工程。Android、iOS 和鸿蒙手机共用 Kotlin 业务规则。每个平台使用自己的界面、文件选择器与本地存储。应用标识为 `org.leafnote.mobile`。

| 位置 | 职责 |
| --- | --- |
| [shared](../shared/src/commonMain/kotlin) | 笔记内容、Markdown 预览、模板和插件订阅规则 |
| [androidApp](../androidApp/src/main/kotlin) | Jetpack Compose、Activity、ViewModel 和 Android 平台接口 |
| [ios](../ios/Sources) | SwiftUI、SQLite 和文件导入导出 |
| [harmony](../harmony/entry/src/main/ets) | ArkUI 页面和系统服务 |
| [harmony/core](../harmony/core) | Kotlin/Native 静态库和 ArkTS 调用入口 |
| [plugins](../plugins/catalog.tsv) | 内置离线目录，三个平台打包同一份内容 |

## 开发菜单与隔离验收

安装 Node.js 20 或更新版本。Windows 和其他平台共享 [scripts/dev/](../scripts/dev/) 中的命令。使用方向键或行首快捷键定位，Enter 执行，P 预览，Q 或 Esc 退出。无交互终端时只列出命令。

```powershell
.\scripts\dev.ps1
.\scripts\dev.ps1 -List
.\scripts\dev.ps1 -Action android-qa -Plan
node scripts/dev.mjs android-build
node scripts/dev.mjs android-signed-qa --plan
node scripts/dev/test.mjs
```

| 命令 | 行为 |
| --- | --- |
| `android-build` | 只编译 .dev 调试包。 |
| `android-dev` | 编译并安装到 `ANDROID_SERIAL` 明确指定的设备，启动开发版。 |
| `check` | 检查源码地图、插件目录和资料导出格式，运行共享层、Android 单测和调试版、正式版 Lint。 |
| `android-qa` | 编译开发版，创建临时 AVD 验收。 |
| `android-signed-qa` | 先验签，再将 `dist/` 下的正式 APK 安装到全新模拟器。 |
| `release` | 编译经过 R8 和资源收缩的未签名 APK。 |
| `sign` / `verify` | 编译并签署正式包，或只校验正式包。 |
| `ios` / `harmony` | 使用对应平台工具链构建模拟器应用或未签名 HAP。 |

命令行直接执行 `node scripts/dev.mjs <命令>`，追加 `--plan` 只预览步骤。`local/dev.json` 只放本机配置并优先于同名环境变量。可配置 `JAVA_HOME`、`ANDROID_HOME`、`GRADLE_USER_HOME`、`DEVECO_SDK_HOME`、`APP_SIGNING_HOME`、`ANDROID_SERIAL`、`QA_API`，取值为字符串，目录使用绝对路径。不要保存口令。

隔离验收需 Android Emulator、platform-tools、可用虚拟化加速和匹配的 AOSP `default` 镜像。x86_64 主机默认使用 `system-images;android-36;default;x86_64`，可在安装对应镜像后将 `QA_API` 设为 `"26"` 检查 Android 8.0。脚本新建专用 adb 端口、密钥和 AVD，通过名称确认归属。启动后检查前台窗口、横屏主操作和崩溃日志，在 `target/qa/check-…/` 保留截图与内存、帧统计，再回收临时设备。API 29 起附加系统夜间模式截图。

## 完整字体与验收

三端复用 [fonts](../fonts/) 中的两份完整字库和 OFL 许可。33.13 MiB 原文件无损压缩为约 12.20 MiB。`node scripts/fonts.mjs` 会逐份解压并校验原文件的 SHA-256。重新生成时传入 `--pack <目录>`，目录中应包含固定版本的 `LXGWWenKai-Regular.ttf` 和 `MochiMono-Regular.otf`。

Android 在后台解码，只加载当前需要的字库。API 29 及以上直接交给内存字体接口，API 26–28 用打开后立即取消目录项的临时文件描述符。iOS 通过 Compression 和 Core Text 在进程内注册。设备上无需额外安装字体。

本轮用 `android-signed-qa` 在独立的 Android 8.0 和 16 x86_64 模拟器上验证了正式 APK 的横竖屏、选中状态、字体切换和冷启动恢复。Android 16 另测了 320 dp 宽度下 125% 和 180% 字号的设置及许可页面。以前台列表静置约 15 秒采样，PSS 为 50,883 KiB，单核 CPU 采样值为 0%，未新增绘制帧。该样本仅反映当前模拟器和演示数据，导入、编辑和滚动时的资源开销会不同。

## Android 发布签名

维护者使用 PowerShell 7.4 和 Android Build Tools 35.0.0。源码仓只记录[正式证书的 SHA-256 指纹](../scripts/signing/android.sha256)。首次构建自己的分支时使用独立应用标识、证书和对应指纹。未持有发布密钥的开发者可直接运行开发版和未签名构建。

```sh
node scripts/dev.mjs sign
node scripts/dev.mjs verify
node scripts/dev.mjs android-signed-qa
```

正式包位于 `dist/LeafNote-Android-universal.apk`。校验同时检查对齐、v2 和 v3 签名、签名者数量和证书指纹，校验无需私钥。签署入口读取本项目 `local/signing/android/` 下的 `release.p12` 与 `alias.txt`。CI 可用 `APP_SIGNING_HOME` 指定包含 `android/` 的签名根目录。本机使用当前用户保护的 `password.dpapi`，其他工作环境只在签名进程中提供 `ANDROID_RELEASE_PASSWORD`。同一应用更新需使用原发布身份。

若要单独校验已取得的发布包，可用 `pwsh -NoProfile -File scripts/sign.ps1 -VerifyOnly -OutputDirectory <目录>`。清单、私钥与恢复资料分别保管。

## Android

使用 JDK 17、Android SDK 36 和 Build Tools 35.0.0。设置 `JAVA_HOME` 与 `ANDROID_HOME` 或将 SDK 位置写到本机 `local.properties`。项目固定 Gradle Wrapper、Kotlin 和 Android Gradle Plugin 的版本。首次构建需要访问依赖仓库。

在仓库根执行以下命令。Windows PowerShell 下用 `.\gradlew.bat` 替换 `./gradlew`。

```sh
node scripts/check/plugins.mjs
node scripts/check/library.mjs --self-test
./gradlew :shared:jvmTest :androidApp:testDebugUnitTest
./gradlew :androidApp:lintDebug :androidApp:lintRelease
./gradlew :androidApp:assembleDebug :androidApp:assembleRelease
```

- Android 最低 API 26。调试版可用 `./gradlew :androidApp:installDebug` 安装到专用测试设备。
- 发布包位于 `androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk`。构建使用 R8、资源收缩和库语言过滤。原生库随通用 APK 压缩，安装时只提取当前 ABI。
- 本仓正式包使用上面的发布签名流程。独立发行时使用自己的证书，随后运行 `apksigner verify --verbose`。不要将密钥、密码、签名参数或设备数据提交到仓库。
- [共享测试](../shared/src/commonTest/kotlin)覆盖笔记分组、导出文件名、Markdown 规则与模板订阅。[Android 测试](../androidApp/src/test/kotlin)覆盖正文摘要、分段按钮宽度、保存失败重试与写入中的撤销。JVM 测试也会编译鸿蒙手机使用的业务入口。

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

首次构建还需 `curl` 与 `tar`。[准备脚本](../harmony/prepare-brotli.mjs)下载固定版本的 [Brotli 1.2.0](https://github.com/google/brotli/releases/tag/v1.2.0)，核对 SHA-256 后只编译解码器。离线构建可将 `BROTLI_ARCHIVE` 指向同一份 `v1.2.0` 源码压缩包的绝对路径。HAP 里只存压缩字库。选择字体时，工作线程从资源流还原整份文件，再注册到当前进程并检查实际字形来源。

目标为 HarmonyOS 5.1.0 API 18、arm64-v8a。准备 Bash、JDK 17、HarmonyOS SDK、Node.js、OHPM 和 Hvigor，将 `DEVECO_SDK_HOME` 指向 SDK 目录，确认 `ohpm` 与 `hvigorw` 可在命令行使用。独立的 [Kotlin 构建](../harmony/core/settings.gradle.kts)使用支持 `ohosArm64` 的 2.2.21-1.3.0 工具链。

```sh
./harmony/build.sh
```

脚本先链接 `libappcore.a`，再将桥接层、插件目录与许可一起打包到 `harmony/entry/build/default/outputs/default/`。分开构建时先执行 `./gradlew -p harmony/core linkReleaseStaticOhosArm64`，确认产物与当前源码一致后运行 `CORE_READY=1 ./harmony/build.sh`。未配置签名的 HAP 只用于检查内容，真机验证请在 DevEco Studio 配置本机签名。

## 交付前

检查离线启动、返回手势、深浅主题、窄屏和横屏、导入取消、权限撤回、保存失败、冷启动恢复以及插件的订阅到移除流程。使用同一测试设备、数据集和发布配置记录包体、系统应用占用、空闲和操作时的资源使用。区分模拟器结果和真机数据。变更依赖后复核随包声明和许可。

## 签名备份与恢复

当前项目的签名材料放在 `local/signing/`，不随 Git、源码包和应用分发。备份工具使用 Windows 当前账户保护本地口令，依赖 PowerShell 7.4+ 和 Git for Windows 自带的 GnuPG。请在可信工作副本和私密终端操作。不要对项目执行会删除忽略文件的清理命令。

| 操作 | 在项目根目录运行 |
| --- | --- |
| 查看本地目录并初始化访问权限 | `pwsh -NoProfile -File scripts/signing/backup.ps1 -Init` |
| 首次备份已有签名材料 | `pwsh -NoProfile -File scripts/signing/backup.ps1 -Create` |
| 检查备份与当前签名身份 | `pwsh -NoProfile -File scripts/signing/backup.ps1 -Check` |
| 本人查看恢复码 | `pwsh -NoProfile -File scripts/signing/backup.ps1 -ShowRecoveryCode` |
| 从离线备份恢复 | `pwsh -NoProfile -File scripts/signing/backup.ps1 -Restore` |

1. 先执行检查，将 `local/signing/backup/leafnote-mobile-recovery.zip.gpg` 复制到其他存储介质。每个项目有独立恢复码。关闭录屏和终端转录后，使用查看命令并手动输入 `SHOW`，将恢复码存入独立的密码管理器。不要把码贴到命令参数、聊天、日志或工单中。
2. 在新机器的可信项目中先运行 `-Init`，把加密包按原文件名放回 `local/signing/backup/`。运行 `-Restore`，按提示输入恢复码，再执行 `-Check` 和发布包验签。已有签名目录不会被覆盖。
3. 私钥、口令与恢复码遗失可能导致无法发布更新。仅复制受当前 Windows 用户保护的 `.dpapi` 文件无法在另一账户恢复。请定期验证离线副本。
