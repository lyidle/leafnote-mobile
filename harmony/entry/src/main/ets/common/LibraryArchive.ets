import { taskpool, util } from '@kit.ArkTS'
import { zlib } from '@kit.BasicServicesKit'
import { fileIo as fs } from '@kit.CoreFileKit'
import { decode } from './Files'

export function checkpoint(): void {
  if (taskpool.Task.isCanceled()) {
    throw new Error('已取消导出')
  }
}

// Runs in TaskPool. Read just the selected, bounded text file, never a device directory or media URI.
export function readEntry(path: string, limit: number): ArrayBuffer {
  checkpoint()
  const file = fs.openSync(path, fs.OpenMode.READ_ONLY | fs.OpenMode.NOFOLLOW)
  try {
    const stat = fs.statSync(file.fd)
    if (!stat.isFile() || stat.size < 0 || stat.size > limit) {
      throw new Error('文件不可用或过大')
    }
    const bytes = new ArrayBuffer(stat.size)
    if (stat.size > 0 && fs.readSync(file.fd, bytes) !== stat.size) {
      throw new Error('文件读取不完整')
    }
    decode(new Uint8Array(bytes))
    return bytes
  } finally {
    fs.closeSync(file)
  }
}

// Even the largest allowed single entry fits in ZIP32. Only archive offsets and counts need ZIP64.
function uint64(view: DataView, offset: number, value: number): void {
  view.setUint32(offset, value, true)
  view.setUint32(offset + 4, Math.floor(value / 0x100000000), true)
}

// Compress one entry at a time so cancellation also works during compression. Explicit UTF-8
// entry names keep the cache path and device filenames out of the ZIP.
export class LibraryArchive {
  private file: fs.File
  private offset: number = 0
  private directory: ArrayBuffer[] = []
  private encoder = new util.TextEncoder()
  private zip = zlib.createZipSync()
  private checksum = zlib.createChecksumSync()

  constructor(path: string) {
    this.file = fs.openSync(path, fs.OpenMode.WRITE_ONLY | fs.OpenMode.CREATE | fs.OpenMode.TRUNC)
  }

  private write(bytes: ArrayBuffer, length: number = bytes.byteLength): void {
    checkpoint()
    if (fs.writeSync(this.file.fd, bytes, { length: length }) !== length) {
      throw new Error('写入不完整')
    }
    this.offset += length
  }

  async add(path: string, bytes: ArrayBuffer): Promise<void> {
    checkpoint()
    const name = this.encoder.encodeInto(path)
    if (name.length > 0xffff) {
      throw new Error('压缩包条目超出限制')
    }
    let body = bytes
    let length = 0
    let crc = 0
    if (bytes.byteLength > 0) {
      crc = await this.checksum.crc32(0, bytes)
      const buffer = new ArrayBuffer(await this.zip.compressBound(bytes.byteLength))
      const result = await this.zip.compress2(buffer, bytes, zlib.CompressLevel.COMPRESS_LEVEL_BEST_SPEED)
      if (result.status !== zlib.ReturnStatus.OK || result.destLen <= 6 || result.destLen > buffer.byteLength) {
        throw new Error('压缩失败')
      }
      // ZIP method 8 uses raw DEFLATE, without the two-byte zlib header and four-byte Adler trailer.
      new Uint8Array(buffer).copyWithin(0, 2, result.destLen - 4)
      body = buffer
      length = result.destLen - 6
    }
    const large = this.offset >= 0xffffffff
    const local = new DataView(new ArrayBuffer(30 + name.length))
    local.setUint32(0, 0x04034b50, true)
    local.setUint16(4, 20, true)
    local.setUint16(6, 0x0800, true)
    local.setUint16(8, bytes.byteLength ? 8 : 0, true)
    local.setUint16(12, 0x21, true)
    local.setUint32(14, crc, true)
    local.setUint32(18, length, true)
    local.setUint32(22, bytes.byteLength, true)
    local.setUint16(26, name.length, true)
    new Uint8Array(local.buffer, 30).set(name)

    const extra = 46 + name.length
    const record = new DataView(new ArrayBuffer(extra + (large ? 12 : 0)))
    record.setUint32(0, 0x02014b50, true)
    record.setUint16(4, large ? 45 : 20, true)
    new Uint8Array(record.buffer, 6).set(new Uint8Array(local.buffer, 4, 26))
    record.setUint32(42, Math.min(this.offset, 0xffffffff), true)
    new Uint8Array(record.buffer, 46).set(name)
    if (large) {
      record.setUint16(6, 45, true)
      record.setUint16(30, 12, true)
      record.setUint16(extra, 1, true)
      record.setUint16(extra + 2, 8, true)
      uint64(record, extra + 4, this.offset)
    }
    this.directory.push(record.buffer)
    this.write(local.buffer)
    if (length > 0) {
      this.write(body, length)
    }
  }

  async finish(manifest: string): Promise<void> {
    const bytes = this.encoder.encodeInto(manifest)
    if (bytes.byteLength > 32 * 1024 * 1024) {
      throw new Error('资料清单过大')
    }
    await this.add('library.json', bytes.buffer as ArrayBuffer)
    const start = this.offset
    for (const entry of this.directory) {
      this.write(entry)
    }
    const count = this.directory.length
    const size = this.offset - start
    if (count >= 0xffff || start >= 0xffffffff || size >= 0xffffffff) {
      this.end64(count, size, start)
    }
    const end = new DataView(new ArrayBuffer(22))
    end.setUint32(0, 0x06054b50, true)
    end.setUint16(8, Math.min(count, 0xffff), true)
    end.setUint16(10, Math.min(count, 0xffff), true)
    end.setUint32(12, Math.min(size, 0xffffffff), true)
    end.setUint32(16, Math.min(start, 0xffffffff), true)
    this.write(end.buffer)
    fs.fsyncSync(this.file.fd)
  }

  private end64(count: number, size: number, start: number): void {
    const end = new DataView(new ArrayBuffer(56 + 20))
    end.setUint32(0, 0x06064b50, true)
    uint64(end, 4, 44)
    end.setUint16(12, 45, true)
    end.setUint16(14, 45, true)
    uint64(end, 24, count)
    uint64(end, 32, count)
    uint64(end, 40, size)
    uint64(end, 48, start)
    end.setUint32(56, 0x07064b50, true)
    uint64(end, 64, this.offset)
    end.setUint32(72, 1, true)
    this.write(end.buffer)
  }

  close(): void {
    fs.closeSync(this.file)
  }
}
