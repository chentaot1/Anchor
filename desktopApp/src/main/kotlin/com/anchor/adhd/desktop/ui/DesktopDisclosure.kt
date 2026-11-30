package com.anchor.adhd.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.anchor.adhd.ui.components.AnchorListRow
import com.anchor.adhd.ui.theme.LocalAnchorTokens

@Composable
internal fun DesktopDisclosure(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val tokens = LocalAnchorTokens.current

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AnchorListRow(
            title = title,
            subtitle = subtitle,
            modifier = Modifier.semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" },
            onClick = { expanded = !expanded },
            showDivider = true,
            trailing = {
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = tokens.primary,
                )
            },
        )
        if (expanded) content()
    }
}
