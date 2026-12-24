package org.leafnote.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class Symbol(val path: String) {
    Grid("M4,4H10V10H4ZM14,4H20V10H14ZM4,14H10V20H4ZM14,14H20V20H14Z"),
    ListView("M8,5H21M8,12H21M8,19H21M3,5H3.5M3,12H3.5M3,19H3.5"),
    Folder("M3,6Q3,4 5,4H10L13,7H20Q21,7 21,9V18Q21,20 19,20H5Q3,20 3,18Z"),
    Rename("M4,16L16,4Q18,2 20,4Q22,6 20,8L8,20L3,21ZM14,6L18,10M13,20H21"),
    Sort("M4,6H15M4,11H12M4,16H9M17,11V21M13,17L17,21L21,17"),
    Copy("M8,8H20V21H8ZM15,5V3H4V16H5"),
    Clock("M21,12A9,9 0 1,1 3,12A9,9 0 1,1 21,12M12,7V12L15,14"),
    Back("M14.5,4.5L7,12L14.5,19.5"),
    Add("M5,12H19M12,5V19"),
    Search("M17,10.5A6.5,6.5 0 1,1 4,10.5A6.5,6.5 0 0,1 17,10.5M15,15L21,21"),
    Import("M4,14V19Q4,20 5,20H19Q20,20 20,19V14M12,3V15M7,10L12,15L17,10"),
    Export("M4,13V19Q4,20 5,20H19Q20,20 20,19V13M12,15V3M7,8L12,3L17,8"),
    Settings(
        "M3,7H7M11,7H21M3,17H14M18,17H21M11,7A2,2 0 1,1 7,7A2,2 0 1,1 11,7M18,17A2,2 0 1,1 14,17A2,2 0 1,1 18,17"
    ),
    More("M5,11H5.1V12H5Z M12,11H12.1V12H12Z M19,11H19.1V12H19Z"),
    Close("M6,6L18,18M18,6L6,18"),
    Check("M4,12L10,18L20,6"),
    Down("M5,9L12,16L19,9"),
    Refresh("M20,4V10H14M4,20V14H10M20,10A8,8 0 0,0 5,8M4,14A8,8 0 0,0 19,16"),
    Plugins(
        "M4,5H10V4A2.5,2.5 0 1,1 15,4V5H20V10H19A2.5,2.5 0 1,0 19,15H20V20H14V19A2.5,2.5 0 1,0 9,19V20H4Z"
    ),
    Info("M21,12A9,9 0 1,1 3,12A9,9 0 1,1 21,12M12,11V16M12,7.5V7.7"),
    Forward("M9,5L16,12L9,19"),
    Note(
        "M6,3H18Q20,3 20,5V11M15,21H6Q4,21 4,19V5Q4,3 6,3M8,8H15M8,12H11M13,18L19,12L21,14L15,20L12,21Z"
    ),
    Pin("M8,3H16M9,3V9L5,14H19L15,9V3M12,14V21"),
    Trash("M4,6H20M9,6V3H15V6M6,6L7,20H17L18,6M10,10V16M14,10V16"),
    Undo("M4,10L9,5M4,10L9,15M4,10H14Q20,10 20,16V18"),
    Redo("M20,10L15,5M20,10L15,15M20,10H10Q4,10 4,16V18"),
}

@Composable
fun Mark(
    symbol: Symbol,
    color: Color = LocalContentColor.current,
    size: Int = 22,
    filled: Boolean = false,
) {
    val path = remember(symbol) { PathParser().parsePathString(symbol.path).toPath() }
    Canvas(Modifier.size(size.dp)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            if (filled) drawPath(path, color)
            else
                drawPath(
                    path,
                    color,
                    style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
        }
    }
}

@Composable
fun Action(icon: Symbol, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = label }, enabled = enabled) {
        Mark(icon)
    }
}
