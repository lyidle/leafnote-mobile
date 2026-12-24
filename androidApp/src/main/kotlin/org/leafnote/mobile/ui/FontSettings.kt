package org.leafnote.mobile.ui

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

internal enum class FontTarget(val key: String, val title: String) {
    App("appFont", "应用字体"),
}

internal enum class BundledFont(val title: String, val asset: String, val bytes: Int) {
    WenKai("霞鹜文楷", "LXGWWenKai-Regular.br", 25_928_940),
    Mochi("Mochi Mono", "MochiMono-Regular.br", 8_811_632),
}

internal val LocalFonts = staticCompositionLocalOf<FontSettings> { error("Missing font settings") }

internal class FontSettings(app: Application) : AndroidViewModel(app) {
    private val preferences = app.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val families = mutableMapOf<BundledFont, FontFamily>()
    private val selected = mutableStateMapOf<FontTarget, BundledFont>()
    private val pending = mutableStateMapOf<FontTarget, BundledFont>()
    private val failed = mutableStateMapOf<FontTarget, BundledFont>()

    init {
        restore(FontTarget.App)
    }

    fun font(target: FontTarget) = selected[target]?.let { families.getValue(it) }
    fun index(target: FontTarget) = selected[target]?.ordinal ?: -1
    fun loading(target: FontTarget) = target in pending
    fun failure(target: FontTarget) = failed[target]

    fun restore(target: FontTarget) {
        if (target in selected || target in pending || target in failed) return
        val saved = preferences.getString(target.key, null)
        choose(target, BundledFont.entries.firstOrNull { it.name == saved } ?: BundledFont.WenKai)
    }

    fun choose(target: FontTarget, face: BundledFont) {
        if (target in pending) return
        failed.remove(target)
        if (face in families) {
            select(target, face)
            return
        }
        // Two independent choices can wait for one decompression of the same asset.
        val inFlight = face in pending.values
        pending[target] = face
        if (inFlight) return
        viewModelScope.launch {
            try {
                val typeface = withContext(Dispatchers.IO) {
                    face.load(getApplication<Application>())
                }
                families[face] = FontFamily(typeface)
                pending.filterValues { it == face }.keys.forEach { select(it, face) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                pending.filterValues { it == face }.keys.forEach { failed[it] = face }
            } finally {
                pending.filterValues { it == face }.keys.forEach { pending.remove(it) }
            }
        }
    }

    private fun select(target: FontTarget, face: BundledFont) {
        selected[target] = face
        if (preferences.getString(target.key, null) != face.name) {
            preferences.edit { putString(target.key, face.name) }
        }
    }
}

@Composable
internal fun FontChoice(target: FontTarget) {
    val fonts = LocalFonts.current
    LaunchedEffect(fonts, target) { fonts.restore(target) }
    Text(target.title, fontWeight = FontWeight.SemiBold)
    Segments(
        BundledFont.entries.map { it.title },
        fonts.index(target),
        enabled = !fonts.loading(target),
    ) { fonts.choose(target, BundledFont.entries[it]) }
    if (fonts.loading(target)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Secondary("正在加载内置字体…")
    }
    fonts.failure(target)?.let { face ->
        Text(face.title + " 加载失败，请重试。", color = MaterialTheme.colorScheme.error)
    }
}

internal fun Typography.withFont(family: FontFamily?) =
    if (family == null) this
    else copy(
        displayLarge = displayLarge.copy(fontFamily = family),
        displayMedium = displayMedium.copy(fontFamily = family),
        displaySmall = displaySmall.copy(fontFamily = family),
        headlineLarge = headlineLarge.copy(fontFamily = family),
        headlineMedium = headlineMedium.copy(fontFamily = family),
        headlineSmall = headlineSmall.copy(fontFamily = family),
        titleLarge = titleLarge.copy(fontFamily = family),
        titleMedium = titleMedium.copy(fontFamily = family),
        titleSmall = titleSmall.copy(fontFamily = family),
        bodyLarge = bodyLarge.copy(fontFamily = family),
        bodyMedium = bodyMedium.copy(fontFamily = family),
        bodySmall = bodySmall.copy(fontFamily = family),
        labelLarge = labelLarge.copy(fontFamily = family),
        labelMedium = labelMedium.copy(fontFamily = family),
        labelSmall = labelSmall.copy(fontFamily = family),
    )
