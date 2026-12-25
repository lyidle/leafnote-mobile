import { checkpoint, LibraryArchive, readEntry } from '../common/LibraryArchive'
import { checkId, libraryVersion, LibraryVersion, verifyVersion } from '../common/LibraryVersion'
import { loadIndex, Note, NoteGroup, notePath, NOTE_LIMIT } from './LibraryIndex'
import { ExportNames } from './ExportNames'

interface Folder {
  id: string
  name: string
}

interface Document {
  id: string
  title: string
  folderId: string | null
  modifiedAt: number
  pinned: boolean
  file: string
}

interface Manifest extends LibraryVersion {
  format: string
  version: number
  folders: Folder[]
  notes: Document[]
}

@Concurrent
export async function exportLibrary(root: string, target: string): Promise<number> {
  const catalog = loadIndex(root + '/notes.json')
  const version = libraryVersion(root)
  const manifest: Manifest = { format: 'leafnote.library', version: 1, libraryId: version.libraryId,
    revision: version.revision, folders: [], notes: [] }
  const seen = new Set<string>()
  const folders = new Map<string, string>()
  const names = new Map<string, ExportNames>()
  const unfiled = new ExportNames()
  names.set('', unfiled)
  folders.set('', '笔记/')
  catalog.groups.sort((a: NoteGroup, b: NoteGroup) => a.name.toLowerCase().localeCompare(b.name.toLowerCase()))
  for (const group of catalog.groups) {
    checkpoint()
    checkId(group.id, seen)
    unfiled.reserve(group.name)
    folders.set(group.id, '笔记/' + group.name + '/')
    names.set(group.id, new ExportNames())
    manifest.folders.push({ id: group.id, name: group.name })
  }

  // The index is in creation order. Break equal timestamps by newest insertion, like Android's id DESC.
  catalog.notes.reverse().sort((a: Note, b: Note) =>
    a.pinned === b.pinned ? b.modifiedAt - a.modifiedAt : a.pinned ? -1 : 1)
  const zip = new LibraryArchive(target)
  try {
    for (const row of catalog.notes) {
      checkId(row.id, seen)
      const folder = folders.get(row.groupId)
      const allocator = names.get(row.groupId)
      if (!folder || !allocator || !row.title.trim() || typeof row.pinned !== 'boolean' ||
        !Number.isSafeInteger(row.modifiedAt) || row.modifiedAt < 0) {
        throw new Error('笔记或分组无效')
      }
      const file = folder + allocator.take(row.title)
      await zip.add(file, readEntry(notePath(root, row.id, row.alternate), NOTE_LIMIT))
      manifest.notes.push({ id: row.id, title: row.title, folderId: row.groupId || null,
        modifiedAt: row.modifiedAt, pinned: row.pinned, file: file })
    }
    await zip.finish(JSON.stringify(manifest))
    verifyVersion(root, version)
    return manifest.notes.length
  } finally {
    zip.close()
  }
}
