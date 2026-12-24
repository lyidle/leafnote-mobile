// Every acceptance run owns its AVD, adb key, emulator console and adb server.
import { spawn } from 'node:child_process'
import { createServer } from 'node:net'
import { closeSync, existsSync, mkdirSync, mkdtempSync, openSync, writeFileSync } from 'node:fs'
import { rm } from 'node:fs/promises'
import { basename, dirname, join, resolve } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { run, win } from './run.mjs'

export const avdName = reply => reply.split(/[\r\n]/, 1)[0].trim()

function free(port) {
    return new Promise(resolve => {
        const listener = createServer()
        listener.once('error', () => resolve(0))
        listener.listen(port, '127.0.0.1', () => {
            const value = listener.address().port
            listener.close(() => resolve(value))
        })
    })
}

async function ports() {
    for (let p = 5584; p >= 5554; p -= 2) {
        if (await free(p) && await free(p + 1)) {
            const server = await free(0)
            if (server && server !== p && server !== p + 1) return [p, String(server)]
        }
    }
    throw new Error('模拟器端口已占用。')
}

function configure(env, dir, name) {
    const abi = process.arch === 'arm64' ? 'arm64-v8a' : 'x86_64'
    const api = env.QA_API ?? '36'
    if (!/^(?:2[6-9]|3[0-6])$/.test(api)) throw new Error('QA_API 应为 26 到 36。')
    const image = join('system-images', 'android-' + api, 'default', abi)
    if (!existsSync(join(env.ANDROID_HOME, image, 'system.img'))) throw new Error('请先安装 SDK 系统镜像 ' + image)
    const avd = join(dir, 'avd', name + '.avd')
    mkdirSync(avd, { recursive: true })
    writeFileSync(join(dir, 'avd', name + '.ini'),
        ['avd.ini.encoding=UTF-8', 'path=' + avd, 'target=android-' + api, ''].join('\n'))
    writeFileSync(join(avd, 'config.ini'), [
        'AvdId=' + name, 'abi.type=' + abi, 'image.sysdir.1=' + image + '/',
        'tag.id=default', 'tag.display=Default', 'hw.cpu.arch=' + (abi === 'x86_64' ? abi : 'arm64'),
        'hw.gpu.enabled=yes', 'hw.lcd.width=1080', 'hw.lcd.height=2400', 'hw.lcd.density=420',
        'hw.ramSize=2304', 'vm.heapSize=256', 'disk.dataPartition.size=3G', 'showDeviceFrame=no', ''
    ].join('\n'))
}

export async function inEmulator(settings, adb, out, inspect) {
    const [port, server] = await ports()
    const name = 'QA_' + basename(out).replaceAll('-', '_')
    const serial = 'emulator-' + port
    const dir = mkdtempSync(join(out, 'leafnote-avd-'))
    const env = {
        ...settings, ANDROID_USER_HOME: dir, ANDROID_AVD_HOME: join(dir, 'avd'),
        ANDROID_EMULATOR_HOME: dir, ADB_VENDOR_KEYS: join(dir, 'adbkey'), ANDROID_SERIAL: serial,
        ADB_SERVER_SOCKET: 'tcp:localhost:' + server, ANDROID_ADB_SERVER_PORT: server,
        HOME: dir, USERPROFILE: dir, TEMP: dir, TMP: dir
    }
    const call = (args, options) => run(adb, ['-P', server, ...args], {
        env, stdio: ['ignore', 'pipe', 'pipe'], timeout: 12000, ...options
    })
    const device = (args, options) => call(['-s', serial, ...args], options)
    const log = openSync(join(out, 'emulator.log'), 'w')
    let emulator, started = false, owned = false, launchError
    try {
        configure(env, dir, name)
        call(['keygen', env.ADB_VENDOR_KEYS])
        call(['start-server'])
        started = true
        if (call(['devices']).includes(serial)) throw new Error('模拟器端口冲突。')
        const binary = join(env.ANDROID_HOME, 'emulator', win ? 'emulator.exe' : 'emulator')
        if (!existsSync(binary)) throw new Error('未安装 Android Emulator。')
        emulator = spawn(binary, [
            '-avd', name, '-port', String(port), '-no-snapshot', '-no-window', '-no-boot-anim',
            '-no-audio', '-no-metrics', '-gpu', 'swiftshader_indirect', '-cores', '3',
            '-camera-back', 'none', '-camera-front', 'none'
        ], { env, cwd: out, windowsHide: true, stdio: ['ignore', log, log] })
        emulator.on('error', e => { launchError = e })
        console.log('独立模拟器', name, serial)
        for (const deadline = Date.now() + 240000; Date.now() < deadline;) {
            if (launchError) throw launchError
            if (emulator.exitCode !== null) break
            await delay(1000)
            let booted = false
            try {
                owned = avdName(device(['emu', 'avd', 'name'], { timeout: 4000 })) === name
                if (owned) booted = device(['shell', 'getprop', 'sys.boot_completed']).trim() === '1'
            } catch { continue }
            if (!booted || device(['shell', 'getprop', 'init.svc.bootanim']).trim() === 'running') continue
            // Let System UI finish the first boot before package installation and rotation.
            await delay(4200)
            return await inspect(device)
        }
        throw new Error('独立模拟器未就绪。请查看 ' + join(out, 'emulator.log'))
    } finally {
        closeSync(log)
        if (emulator?.pid && emulator.exitCode === null) {
            try {
                if (avdName(device(['emu', 'avd', 'name'])) === name) device(['emu', 'kill'])
            } catch { /* May already have exited. */ }
        }
        if (emulator?.pid && emulator.exitCode === null) {
            for (let n = 0; n < 45 && emulator.exitCode === null; n++) await delay(250)
            if (emulator.exitCode === null) emulator.kill()
        }
        if (started) {
            try { call(['kill-server']) } catch { console.warn('专用 adb 已不可用。') }
        }
        if (resolve(dirname(dir)) !== resolve(out) || !basename(dir).startsWith('leafnote-avd-')) throw new Error('临时目录校验失败。')
        try {
            await rm(dir, { recursive: true, force: true, maxRetries: 8, retryDelay: 400 })
        } catch (e) {
            process.exitCode = 1
            console.error('清理失败，已保留临时目录', dir, e.code, e.path)
        }
    }
}
