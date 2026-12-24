package org.leafnote.mobile.ui

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import org.brotli.dec.BrotliInputStream

// Only the signed application's own resources are decoded, on the IO dispatcher.
internal fun BundledFont.load(context: Context): Typeface =
    context.assets.open(asset, AssetManager.ACCESS_STREAMING).use { compressed ->
        BrotliInputStream(compressed).use { stream ->
            if (Build.VERSION.SDK_INT >= 29) directFont(stream, bytes)
            else mappedFont(context, stream, bytes)
        }
    }

@RequiresApi(29)
private fun directFont(stream: InputStream, length: Int): Typeface {
    val output = ByteBuffer.allocateDirect(length)
    val buffer = ByteArray(64 * 1024)
    while (output.hasRemaining()) {
        val count = stream.read(buffer, 0, minOf(output.remaining(), buffer.size))
        check(count > 0)
        output.put(buffer, 0, count)
    }
    check(stream.read() == -1)
    output.flip()
    val font = Font.Builder(output).build()
    return Typeface.CustomFallbackBuilder(FontFamily.Builder(font).build()).build()
}

// Android 8–9 accepts a seekable descriptor. Unlink the empty file before
// writing so there is no persistent extracted font, even on process death.
private fun mappedFont(context: Context, stream: InputStream, length: Int): Typeface {
    val file = File.createTempFile("font-", ".tmp", context.cacheDir)
    return RandomAccessFile(file, "rw").use { handle ->
        check(file.delete())
        val buffer = ByteArray(64 * 1024)
        var remaining = length
        while (remaining > 0) {
            val count = stream.read(buffer, 0, minOf(remaining, buffer.size))
            check(count > 0)
            handle.write(buffer, 0, count)
            remaining -= count
        }
        check(stream.read() == -1)
        handle.seek(0)
        checkNotNull(Typeface.Builder(handle.fd).build())
    }
}
