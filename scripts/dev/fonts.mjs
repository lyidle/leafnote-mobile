import { setTimeout as delay } from 'node:timers/promises'

// Only the app window on our temporary emulator is allowed to receive taps.
// Compose puts selected on the segment and the text on its child.
function controls(xml, app) {
    const parents = []
    const controls = []
    for (const [node] of xml.matchAll(/<\/?node\b[^>]*>/g)) {
        if (node.startsWith('</')) {
            parents.pop()
            continue
        }
        const attributes = Object.fromEntries([...node.matchAll(/([\w-]+)="([^"]*)"/g)].map(([, key, value]) => [key, value]))
        if (attributes.package !== app) throw new Error('验收窗口被遮挡 · ' + attributes.package)
        const label = attributes.text || attributes['content-desc']
        if (label) {
            const bounds = attributes.bounds?.match(/\d+/g)?.map(Number)
            controls.push({ label, bounds, selected: parents.at(-1)?.selected === 'true' })
        }
        if (!node.endsWith('/>')) parents.push(attributes)
    }
    return controls
}

export async function testFonts(shell, app, launch, snapshot) {
    const file = '/sdcard/qa-fonts.xml'
    const read = () => {
        shell('uiautomator', 'dump', file)
        return controls(shell('cat', file), app)
    }
    const tap = control => {
        if (!control?.bounds || control.bounds.length !== 4) throw new Error('找不到字体设置控件。')
        const [l, t, r, b] = control.bounds
        if (r <= l || b <= t) throw new Error('字体控件不可见。')
        shell('input', 'tap', String((l + r) >> 1), String((t + b) >> 1))
    }
    async function settings() {
        tap(read().find(c => c.label === '设置'))
        await delay(550)
    }
    async function expect(choices) {
        for (let i = 0; i < 5; i++) {
            const list = read()
            if (list.some(c => /字体加载失败|重新加载字体|加载字体失败/.test(c.label))) throw new Error('字体加载失败。')
            const groups = choices.map(label => list.filter(c => c.label === label))
            const selected = list.filter(c => c.selected && ['霞鹜文楷', 'Mochi Mono'].includes(c.label))
            if (selected.length === choices.length && groups.every((group, row) => group[row]?.selected)) {
                return (label, row) => tap(list.filter(c => c.label === label)[row])
            }
            await delay(380)
        }
        throw new Error('字体选中状态不符 · ' + choices.join(' / '))
    }

    const wen = '霞鹜文楷'
    const mochi = 'Mochi Mono'
    await settings()
    const choose = await expect([wen])
    snapshot('fonts-default')
    choose(mochi, 0)
    await expect([mochi])
    snapshot('fonts-mochi')
    // Force a cold start only inside this session's disposable AVD.
    shell('am', 'force-stop', app)
    launch()
    await delay(1600)
    await settings()
    await expect([mochi])
    snapshot('fonts-restored')
    console.log('字体切换、选中状态与冷启动恢复均已通过。')
}
