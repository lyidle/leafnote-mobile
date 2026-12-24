package org.leafnote.mobile.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.leafnote.mobile.R

@Composable
fun TitleBar(
    title: String,
    back: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = if (back == null) 18.dp else 4.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) Action(Symbol.Back, "返回", onClick = back)
        else {
            Image(painterResource(R.drawable.ic_app), null, Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            title,
            Modifier.weight(1f),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge,
        )
        actions()
    }
}

@Composable
fun FilterField(query: String, hint: String, changed: (String) -> Unit) {
    OutlinedTextField(
        query,
        changed,
        Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(hint) },
        shape = RoundedCornerShape(16.dp),
        leadingIcon = { Mark(Symbol.Search) },
        trailingIcon = { if (query.isNotEmpty()) Action(Symbol.Close, "清空") { changed("") } },
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
    )
}

@Composable
fun Secondary(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
