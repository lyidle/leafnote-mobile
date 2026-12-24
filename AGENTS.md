# 墨页手机端开发入口

本目录是独立的 `leafnote-mobile` 仓库。先看[首页](README.md)、[构建与验证](docs/build.md)和[源码地图](sourcemap/INDEX.md)，再在本仓核对 Git 状态。

## 文件归属

- `shared/` 管理共享规则和可重复测试。业务变化先补共享测试，再核对各平台的输入输出。鸿蒙手机通过 `harmony/core/` 连接 Kotlin/Native。
- `androidApp/`、`ios/`、`harmony/entry/` 分别维护 Compose、SwiftUI、ArkUI。按领域拆分页面、状态、存储、系统服务，入口只负责装配。把草稿状态、自动保存、Markdown 预览和文件读写分别维护。
- `plugins/` 是离线目录，本产品公开目录维护在[桌面仓](https://github.com/lyidle/leafnote-desktop/tree/main/plugins)。按[插件约定](docs/plugins.md)检查类型、大小、版本、明暗预览和移除行为。只接收声明式数据。
- `locales/` 保存开发菜单文案。界面使用简体中文，系统资源和权限提示由各平台管理。`local/dev.json` 只放这台机器的路径或设备参数，整个 `local/` 不提交。
- 编译输出、签名包、密钥库、恢复码、临时模拟器和个人数据均不入库。文档截图用演示数据，注明设备和验证范围。

## 工作方式

1. 遵循当前任务授权。没有默认的构建、测试、签名、操作真实设备、提交、推送或发版授权。提交和推送分别确认。在仓库根用 `node scripts/dev.mjs --list` 选择动作，追加 `--plan` 只看步骤。
2. 开发包与正式包使用不同标识。优先通过 `android-qa` 在临时模拟器检查，验签后用 `android-signed-qa` 验收正式包。不要清空真实数据或接管用户已有的模拟器。
3. 复查横竖屏、小高度、键盘遮挡、深浅主题、返回手势、应用恢复和系统减少动画设置。列表使用稳定标识，避免常驻计时器、重复解码和整页刷新。比较正式包大小和内存时记录设备、场景和采样窗口。
4. 新增模块时更新 [project.json](sourcemap/project.json) 和 `node sourcemap/map.mjs update`。用 `node scripts/dev.mjs check`、`node scripts/dev/test.mjs`、`git diff --check` 校验。功能变化同步维护首页与对应指南，分清静态检查、构建、模拟器与真机结果。
5. 使用英文 Conventional Commits，标题以动词原形说明具体对象，不超过 72 字符。正文交代影响，破坏性更改写 `BREAKING CHANGE`。发布前复查远端、可见性和暂存文件。

本仓采用 [GPL-3.0-only](LICENSE)，更新依赖时同步[第三方声明](THIRD-PARTY.txt)。

## 本机签名

签名材料与独立恢复包归当前项目的 `local/signing/`，只允许签名和备份工具在授权范围内使用。禁止提交、输出、随源码或安装包分发，禁止清理此目录。公开指纹与备份脚本在 `scripts/signing/`，操作说明见 [构建指南](docs/build.md)。

在新工作副本中运行 `git config --local core.hooksPath .githooks` 启用提交前检查。用 `node .githooks/pre-commit --self-test` 检查本机资料和密钥排除规则。
