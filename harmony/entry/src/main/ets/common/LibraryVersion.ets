import { fileIo as fs } from '@kit.CoreFileKit'
import { util } from '@kit.ArkTS'
import { atomicWrite, read } from './Files'

export interface LibraryVersion {
  libraryId: string
  revision: number
}

export function checkId(id: string, seen: Set<string>): void {
  if (typeof id !== 'string' || !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(id) ||
    seen.has(id)) {
    throw new Error('库中存在无效或重复的标识')
  }
  seen.add(id)
}

function load(path: string): LibraryVersion {
  const version = JSON.parse(read(path, 1024)) as LibraryVersion
  checkId(version.libraryId, new Set<string>())
  if (!Number.isSafeInteger(version.revision) || version.revision < 0) {
    throw new Error('库修订号无效')
  }
  return version
}

function initialVersion(): LibraryVersion {
  return { libraryId: util.generateRandomUUID(true).toLowerCase(), revision: 0 }
}

// Existing libraries start at a persisted baseline. Never derive identity from a path or the clock.
export function libraryVersion(root: string): LibraryVersion {
  const path = root + '/library-version.json'
  if (fs.accessSync(path)) {
    return load(path)
  }
  const version = initialVersion()
  atomicWrite(path, JSON.stringify(version))
  return version
}

export function verifyVersion(root: string, snapshot: LibraryVersion): void {
  const current = load(root + '/library-version.json')
  if (current.libraryId !== snapshot.libraryId || current.revision !== snapshot.revision) {
    throw new Error('导出期间资料已变化，请重试')
  }
}

// Reserve before publishing so a crash cannot leave two different snapshots with the same revision.
export function commitLibrary(path: string, body: string): void {
  const stamp = path.slice(0, path.lastIndexOf('/')) + '/library-version.json'
  const version = fs.accessSync(stamp) ? load(stamp) : initialVersion()
  if (version.revision >= Number.MAX_SAFE_INTEGER) {
    throw new Error('库修订号超出范围')
  }
  const next: LibraryVersion = { libraryId: version.libraryId, revision: version.revision + 1 }
  atomicWrite(stamp, JSON.stringify(next))
  try {
    atomicWrite(path, body)
  } catch (e) {
    atomicWrite(stamp, JSON.stringify(version))
    throw new Error('库资料保存失败')
  }
}
