import { common } from '@kit.AbilityKit'
import { taskpool } from '@kit.ArkTS'
import { fileIo as fs, picker } from '@kit.CoreFileKit'

export class SaveArchive {
  failure: string = '无法选择保存位置，请检查文件权限'
  private stopped: boolean = false
  private saved: boolean = false
  private task?: taskpool.Task

  cancel(): void {
    if (this.saved) {
      return
    }
    this.stopped = true
    if (this.task) {
      try {
        taskpool.cancel(this.task)
      } catch (e) {
        // The worker may have finished. The transfer still checks stopped.
      }
    }
  }

  async save(context: common.UIAbilityContext, name: string,
    build: (root: string, path: string) => Promise<number>): Promise<number> {
    const options = new picker.DocumentSaveOptions()
    options.newFileNames = [name]
    const targets = await new picker.DocumentViewPicker(context).save(options)
    if (this.stopped || !targets.length || !targets[0]) {
      return -1
    }
    this.failure = '导出失败，请检查库资料和可用空间后重试'
    const dir = await fs.mkdtemp(context.cacheDir + '/export-')
    const path = dir + '/library.zip'
    try {
      if (this.stopped) {
        return -1
      }
      const task = new taskpool.Task(build, context.filesDir, path)
      this.task = task
      const count = await taskpool.execute(task) as number
      this.task = undefined
      if (!this.stopped) {
        this.failure = '保存失败，请检查可用空间和文件权限'
        await this.transfer(path, targets[0])
      }
      return this.stopped ? -1 : count
    } catch (e) {
      if (this.stopped) {
        return -1
      }
      throw new Error('导出失败')
    } finally {
      this.task = undefined
      try {
        if (await fs.access(path)) {
          await fs.unlink(path)
        }
      } finally {
        await fs.rmdir(dir)
      }
    }
  }

  private async transfer(path: string, uri: string): Promise<void> {
    const source = await fs.open(path, fs.OpenMode.READ_ONLY)
    try {
      const size = (await fs.stat(source.fd)).size
      if (this.stopped || size <= 0) {
        throw new Error('压缩包不可用')
      }
      const dest = await fs.open(uri, fs.OpenMode.WRITE_ONLY | fs.OpenMode.CREATE)
      try {
        // DocumentViewPicker creates the destination. Never replace or delete an existing document.
        if ((await fs.stat(dest.fd)).size !== 0) {
          this.failure = '目标文件已有内容，请换一个文件名'
          throw new Error(this.failure)
        }
        const buffer = new ArrayBuffer(128 * 1024)
        let copied = 0
        try {
          while (copied < size && !this.stopped) {
            const length = await fs.read(source.fd, buffer)
            if (this.stopped || length <= 0 || length > size - copied ||
              await fs.write(dest.fd, buffer, { length: length }) !== length) {
              throw new Error('写入不完整')
            }
            copied += length
          }
          if (!this.stopped) {
            await fs.fsync(dest.fd)
          }
          if (this.stopped || copied !== size) {
            throw new Error('已取消导出')
          }
          this.saved = true
        } catch (e) {
          await fs.truncate(dest.fd, 0)
          throw new Error('保存中断')
        }
      } finally {
        await fs.close(dest)
      }
    } finally {
      await fs.close(source)
    }
  }
}
