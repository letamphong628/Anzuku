package com.anzuku.toolkit.ui.screens.terminal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anzuku.toolkit.R

/**
 * Compact Termux-style Extra Keys toolbar rendered directly above the soft keyboard.
 */
@Composable
fun TerminalExtraKeysBar(
    ctrlArmed: Boolean,
    altArmed: Boolean,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onSendSequence: (String) -> Unit,
    onClearTerminal: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExtraKeyButton(
                label = stringResource(R.string.term_extra_esc),
                active = false,
                onClick = { onSendSequence("\u001b") }
            )
            ExtraKeyButton(
                label = stringResource(R.string.term_extra_tab),
                active = false,
                onClick = { onSendSequence("\t") }
            )
            ExtraKeyButton(
                label = stringResource(R.string.term_extra_ctrl),
                active = ctrlArmed,
                onClick = onToggleCtrl
            )
            ExtraKeyButton(
                label = stringResource(R.string.term_extra_alt),
                active = altArmed,
                onClick = onToggleAlt
            )
            ExtraKeyButton(label = "-", active = false, onClick = { onSendSequence("-") })
            ExtraKeyButton(label = "/", active = false, onClick = { onSendSequence("/") })
            ExtraKeyButton(label = "|", active = false, onClick = { onSendSequence("|") })
            ExtraKeyButton(label = "←", active = false, onClick = { onSendSequence("\u001b[D") })
            ExtraKeyButton(label = "↓", active = false, onClick = { onSendSequence("\u001b[B") })
            ExtraKeyButton(label = "↑", active = false, onClick = { onSendSequence("\u001b[A") })
            ExtraKeyButton(label = "→", active = false, onClick = { onSendSequence("\u001b[C") })
            ExtraKeyButton(
                label = stringResource(R.string.term_extra_clear),
                active = false,
                onClick = onClearTerminal
            )
        }
    }
}

@Composable
private fun ExtraKeyButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (active) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}
