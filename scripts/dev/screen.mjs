// Read the active accessibility window. A system overlay can leave the app resumed.
export function primaryBounds(xml, app, label) {
    const owner = xml.match(/<node\b[^>]*\bpackage="([^"]+)"/)?.[1]
    if (!owner) throw new Error('未读取到前台控件，检查模拟器状态及截图。')
    if (owner !== app) {
        throw new Error('前台有其他窗口遮挡 · ' + owner + '。请检查系统弹窗和模拟器负载。')
    }
    const nodes = xml.match(/<node\b[^>]*>/g) ?? []
    const control = nodes.find(node => node.includes(' package="' + app + '"') && node.includes(' text="' + label + '"'))
    const bounds = control?.match(/bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/)?.slice(1).map(Number)
    if (!bounds || bounds[3] - bounds[1] < 24 || bounds[2] - bounds[0] < 64) {
        throw new Error('横屏主操作未完整显示，请检查截图。')
    }
    return bounds
}
