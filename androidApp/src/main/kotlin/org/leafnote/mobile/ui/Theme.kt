package org.leafnote.mobile.ui

import android.app.Activity
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel

private val Day =
    lightColorScheme(
        primary = Color(0xff4354c9),
        onPrimary = Color.White,
        primaryContainer = Color(0xffe6e9ff),
        onPrimaryContainer = Color(0xff303fa7),
        secondary = Color(0xff475572),
        secondaryContainer = Color(0xffe6e9ff),
        onSecondaryContainer = Color(0xff303fa7),
        surfaceContainerLow = Color(0xfff7f8fd),
        surfaceContainerHigh = Color(0xffe9ebf4),
        surfaceContainerHighest = Color(0xffdfe2ee),
        surface = Color.White,
        background = Color(0xfff5f6fb),
        surfaceVariant = Color(0xffedf0f6),
        onSurfaceVariant = Color(0xff5c6379),
        onBackground = Color(0xff181c2c),
        onSurface = Color(0xff181c2c),
        outlineVariant = Color(0xffdfe2ee),
    )
private val Night =
    darkColorScheme(
        primary = Color(0xffb6bfff),
        onPrimary = Color(0xff202b77),
        primaryContainer = Color(0xff303861),
        onPrimaryContainer = Color(0xffdce0ff),
        secondary = Color(0xffbdc7df),
        secondaryContainer = Color(0xff303861),
        onSecondaryContainer = Color(0xffdce0ff),
        surfaceContainerLow = Color(0xff191c2b),
        surfaceContainerHigh = Color(0xff2a2d3e),
        surfaceContainerHighest = Color(0xff383e51),
        surface = Color(0xff202333),
        background = Color(0xff141620),
        surfaceVariant = Color(0xff2e3346),
        onSurfaceVariant = Color(0xffb5bacd),
        onBackground = Color(0xfff1f2fa),
        onSurface = Color(0xfff1f2fa),
        outlineVariant = Color(0xff383e51),
    )

val LocalDark = staticCompositionLocalOf { false }

@Composable
fun NativeTheme(mode: Int, content: @Composable () -> Unit) {
    val dark =
        when (mode) {
            1 -> false
            2 -> true
            else -> isSystemInDarkTheme()
        }
    val view = LocalView.current
    LaunchedEffect(view, dark) {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val theme = transitionPalette(dark)
    val fonts = viewModel<FontSettings>()
    val family = fonts.font(FontTarget.App)
    val typography = remember(family) { Typography().withFont(family) }
    CompositionLocalProvider(LocalDark provides dark, LocalFonts provides fonts) {
        MaterialTheme(colorScheme = theme, typography = typography) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(
                    Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .imePadding(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(Modifier.widthIn(max = 860.dp).fillMaxSize()) { content() }
                }
            }
        }
    }
}

@Composable
private fun transitionPalette(dark: Boolean): ColorScheme {
    val target = if (dark) Night else Day
    val amount by animateFloatAsState(if (dark) 1f else 0f, tween(175), label = "外观")
    if (amount == 0f) return Day
    if (amount == 1f) return Night
    fun shade(role: ColorScheme.() -> Color) = lerp(Day.role(), Night.role(), amount)
    return target.copy(
        primary = shade { primary },
        secondary = shade { secondary },
        secondaryContainer = shade { secondaryContainer },
        onSecondaryContainer = shade { onSecondaryContainer },
        onPrimary = shade { onPrimary },
        primaryContainer = shade { primaryContainer },
        onPrimaryContainer = shade { onPrimaryContainer },
        surface = shade { surface },
        background = shade { background },
        surfaceVariant = shade { surfaceVariant },
        onSurfaceVariant = shade { onSurfaceVariant },
        onSurface = shade { onSurface },
        onBackground = shade { onBackground },
        outline = shade { outline },
        outlineVariant = shade { outlineVariant },
        surfaceContainer = shade { surfaceContainer },
        surfaceContainerLow = shade { surfaceContainerLow },
        surfaceContainerHigh = shade { surfaceContainerHigh },
        surfaceContainerHighest = shade { surfaceContainerHighest },
        error = shade { error },
        onError = shade { onError },
    )
}

@Composable
fun <T> Pages(page: T, home: T, body: @Composable (T) -> Unit) {
    // Keep the library position across navigation without restoring a previous document or track.
    val state = rememberSaveableStateHolder()
    AnimatedContent(
        page,
        Modifier.fillMaxSize(),
        transitionSpec = {
            (fadeIn(tween(175, 45)) + slideInHorizontally(tween(220)) { it / 24 })
                .togetherWith(fadeOut(tween(110)))
                .using(SizeTransform(clip = false))
        },
        label = "界面切换",
    ) {
        if (it == home) state.SaveableStateProvider("library") { body(home) } else body(it)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            content = body,
        )
    }
}
