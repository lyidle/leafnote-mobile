import { writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { run, scratch, win } from './run.mjs'
import { inEmulator } from './emulator.mjs'
import { testFonts } from './fonts.mjs'
import { primaryBounds } from './screen.mjs'

const base = 'org.leafnote.mobile'
const debug = base + '.dev'
const debugFile = 'androidApp/build/outputs/apk/debug/androidApp-debug.apk'
const signedFile = 'dist/LeafNote-Android-universal.apk'
const adbPath = env => {
    if (!env.ANDROID_HOME) throw new Error('请设置 ANDROID_HOME。')
    return join(env.ANDROID_HOME, 'platform-tools', win ? 'adb.exe' : 'adb')
}

export function launch(env) {
    const serial = env.ANDROID_SERIAL
    if (!serial || !/^[a-z0-9][a-z0-9._:-]+$/i.test(serial)) throw new Error('请用 ANDROID_SERIAL 明确选择设备。')
    const adb = adbPath(env)
    const send = args => run(adb, ['-s', serial, ...args], { env })
    send(['install', '-r', debugFile])
    send(['shell', 'am', 'start', '-W', '-n', debug + '/' + base + '.MainActivity'])
}

function snapshot(device, dir, tag) {
    const png = device(['exec-out', 'screencap', '-p'], { encoding: 'buffer', maxBuffer: 16 * 1024 * 1024 })
    if (!png.subarray(0, 8).equals(Buffer.from('89504e470d0a1a0a', 'hex'))) throw new Error('设备未返回 PNG 截图。')
    const width = png.readUInt32BE(16)
    const height = png.readUInt32BE(20)
    if ((width > height) !== (tag === 'landscape')) throw new Error('截图方向不正确 · ' + tag)
    writeFileSync(join(dir, tag + '.png'), png)
}

export async function accept(env, signed) {
    const adb = adbPath(env)
    const out = scratch()
    console.log('验收目录', out)
    await inEmulator(env, adb, out, async device => {
        const shell = (...args) => device(['shell', ...args]).trim()
        const api = shell('getprop', 'ro.build.version.sdk')
        if (api !== (env.QA_API || '36')) throw new Error('模拟器系统版本不匹配。')
        shell('input', 'keyevent', 'KEYCODE_WAKEUP')
        if (Number(api) >= 27) shell('wm', 'dismiss-keyguard')
        else shell('input', 'keyevent', '82')
        const build = signed ? base : debug
        const apk = signed ? signedFile : debugFile
        const result = device(['install', apk], { timeout: 90000 })
        if (!result.includes('Success')) throw new Error(result)
        if (!signed) {
            const tests = device(['install', 'androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk'], { timeout: 90000 })
            if (!tests.includes('Success')) throw new Error(tests)
            const report = shell('am', 'instrument', '-w', debug + '.test/' + base + '.data.LibraryChecks')
            if (!report.includes('library_checks=passed') || !report.includes('INSTRUMENTATION_CODE: -1')) throw new Error(report)
            console.log('本地库与导出检查通过')
        }
        const start = () => {
            const status = shell('am', 'start', '-W', '-n', build + '/' + base + '.MainActivity')
            if (!status.includes('Status: ok')) throw new Error(status)
            return status
        }
        const launch = start()
        console.log(build, '· API', api, launch.match(/TotalTime: \d+/)?.[0])
        await delay(1800)
        const pid = shell('pidof', build)
        if (!pid) throw new Error('应用未保持运行。')
        const check = () => {
            const focus = shell('dumpsys', 'window', 'windows')
            if (!focus.split('\n').some(s => /mCurrentFocus|mFocusedApp|mTopFocusedDisplay|mFocusedWindow/.test(s) && s.includes(build + '/'))) {
                const top = shell('dumpsys', 'activity', 'activities')
                if (!top.split('\n').some(s => /ResumedActivity|topResumedActivity|mResumedActivity/.test(s) && s.includes(build + '/')))
                    throw new Error('当前前台窗口与被测应用不匹配。')
            }
        }
        check()
        snapshot(device, out, 'portrait')
        shell('settings', 'put', 'system', 'accelerometer_rotation', '0')
        shell('settings', 'put', 'system', 'user_rotation', '1')
        await delay(2300)
        check()
        snapshot(device, out, 'landscape')
        const path = '/sdcard/qa-window.xml'
        shell('uiautomator', 'dump', path)
        const xml = shell('cat', path)
        const bounds = primaryBounds(xml, build, '新建笔记')
        console.log('横屏主操作 · 新建笔记', bounds.join(', '))
        shell('settings', 'put', 'system', 'user_rotation', '0')
        if (Number(api) >= 29) {
            shell('cmd', 'uimode', 'night', 'yes')
            await delay(2200)
            check()
            snapshot(device, out, 'night')
        }
        const stats = shell('dumpsys', 'meminfo', build)
        writeFileSync(join(out, 'report.txt'), [build, 'Android API ' + api, launch, stats,
            shell('dumpsys', 'gfxinfo', build)].join('\n'))
        await testFonts(shell, build, start, tag => snapshot(device, out, tag))
        check()
        if (shell('logcat', '-d', '-b', 'events', '-s', 'am_anr').split('\n').some(line => line.includes(',' + build + ','))) {
            throw new Error('应用无响应，请检查事件日志。')
        }
        if (shell('logcat', '-d', '-b', 'crash').includes('Process: ' + build + ',')) throw new Error('应用发生崩溃。')
        console.log('已检查启动、前台状态、横屏主操作和崩溃日志，已保存截图。')
    })
}
