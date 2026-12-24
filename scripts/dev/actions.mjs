import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { action, environment, node, root, run } from './run.mjs'
import { launch, accept } from './android.mjs'

export const title = '墨页 · 手机端'
const labels = JSON.parse(readFileSync(join(root, 'locales/dev.zh-CN.json'), 'utf8'))
const command = (id, steps, execute, caution = false) => {
    const [group, text, detail] = labels[id]
    return action(group, id, text, detail, steps, execute, caution)
}

function config() {
    const env = environment(['ANDROID_HOME', 'ANDROID_SERIAL', 'JAVA_HOME', 'GRADLE_USER_HOME',
        'APP_SIGNING_HOME', 'DEVECO_SDK_HOME', 'QA_API'])
    env.ANDROID_HOME ||= env.ANDROID_SDK_ROOT
    if (env.ANDROID_HOME) env.ANDROID_SDK_ROOT = env.ANDROID_HOME
    return env
}

const debug = ':androidApp:assembleDebug'
const release = ':androidApp:assembleRelease'
const checks = [':shared:jvmTest', ':androidApp:testDebugUnitTest', ':androidApp:lintDebug', ':androidApp:lintRelease']

function gradle(env, ...tasks) {
    const java = env.JAVA_HOME ? join(env.JAVA_HOME, 'bin/java') : 'java'
    // Use the checked-in wrapper on every OS without asking a shell to parse device data.
    run(java, ['-classpath', 'gradle/wrapper/gradle-wrapper.jar',
        'org.gradle.wrapper.GradleWrapperMain', '--console=plain', ...tasks], { env })
}
function sign(env, verifyOnly = false) {
    const args = ['-NoProfile', '-File', 'scripts/sign.ps1']
    if (verifyOnly) args.push('-VerifyOnly')
    run('pwsh', args, { env })
}

function ios() {
    if (process.platform !== 'darwin') throw new Error('此操作需要 macOS 和 Xcode。')
    const options = { cwd: join(root, 'ios'), env: config() }
    run('xcodegen', ['generate'], options)
    run('xcodebuild', ['-project', 'LeafNote.xcodeproj', '-scheme', 'LeafNote', '-configuration', 'Debug',
        '-destination', 'generic/platform=iOS Simulator', 'CODE_SIGNING_ALLOWED=NO', 'build'], options)
}

const qaSteps = ['创建独立 AVD、adb 密钥和端口', '安装并检查启动、旋转、夜间模式和字体切换，冷启动核对选择，保存截图与性能记录', '结束本次模拟器并回收临时磁盘']
export const items = [
    command('android-dev', [debug, 'adb -s <设备> install -r …', '启动 org.leafnote.mobile.dev'], () => {
        const env = config()
        if (!env.ANDROID_SERIAL) throw new Error('请先设置 ANDROID_SERIAL，或运行 android-qa 进行隔离验收。')
        gradle(env, debug)
        launch(env)
    }, true),
    command('android-build', [debug], () => gradle(config(), debug)),
    command('check', ['检查源码地图、插件和资料导出格式', ...checks], () => {
        run(node, ['sourcemap/map.mjs', 'check'])
        run(node, ['scripts/check/plugins.mjs'])
        run(node, ['scripts/check/library.mjs', '--self-test'])
        run(node, ['scripts/fonts.mjs'])
        gradle(config(), ...checks)
    }),
    command('android-qa', [debug, ':androidApp:assembleDebugAndroidTest', '在临时库检查事务、身份、删除和导出', ...qaSteps], () => {
        const env = config()
        gradle(env, debug, ':androidApp:assembleDebugAndroidTest')
        return accept(env, false)
    }),
    command('android-signed-qa', ['检查 dist 中的 LeafNote-Android-universal.apk', ...qaSteps], () => {
        const env = config()
        sign(env, true)
        return accept(env, true)
    }),
    command('release', [release], () => gradle(config(), release)),
    command('sign', [release, 'pwsh -File scripts/sign.ps1', '写入 dist/LeafNote-Android-universal.apk'], () => {
        const env = config()
        gradle(env, release)
        sign(env)
    }, true),
    command('verify', ['pwsh -File scripts/sign.ps1 -VerifyOnly'], () => sign(config(), true)),
    command('ios', ['xcodegen generate', 'xcodebuild · iOS Simulator'], ios),
    command('harmony', ['bash harmony/build.sh'], () => run('bash', ['harmony/build.sh'], { env: config() })),
]
