package org.leafnote.mobile.data

import android.content.ContentResolver
import android.net.Uri
import java.io.ByteArrayOutputStream

fun ContentResolver.readTextFile(uri: Uri, limit: Int): String {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    val data = ByteArrayOutputStream()
    requireNotNull(openInputStream(uri)).use { stream ->
        val buffer = ByteArray(8192)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(data.size() + n <= limit)
            data.write(buffer, 0, n)
        }
    }
    return data.toByteArray().decodeToString(throwOnInvalidSequence = true)
}
