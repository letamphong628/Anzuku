package com.anzuku.toolkit.ui.screens.terminal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anzuku.toolkit.R
import com.anzuku.toolkit.data.terminal.TerminalPreferencesRepository
import com.anzuku.toolkit.domain.model.TerminalColorTheme
import com.anzuku.toolkit.domain.model.TerminalFontOption
import com.anzuku.toolkit.domain.model.TerminalSettings
import kotlin.math.roundToInt

/**
 * In-tab customization sheet for Terminal color theme, font size, monospace font family, and Extra Keys.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TerminalCustomizationSheet(
    settings: TerminalSettings,
    onSelectTheme: (TerminalColorTheme) -> Unit,
    onChangeFontSize: (Int) -> Unit,
    onSelectFont: (TerminalFontOption) -> Unit,
    onToggleExtraKeys: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.term_custom_title),
                style = MaterialTheme.typography.titleLarge
            )

            // 5 Color Themes
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.term_custom_theme_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                val themeOptions = listOf(
                    Triple(
                        TerminalColorTheme.MATERIAL_YOU,
                        R.string.term_theme_material_you,
                        MaterialTheme.colorScheme.primary
                    ),
                    Triple(TerminalColorTheme.DRACULA, R.string.term_theme_dracula, Color(0xFFBD93F9)),
                    Triple(TerminalColorTheme.ONE_DARK, R.string.term_theme_one_dark, Color(0xFF61AFEF)),
                    Triple(TerminalColorTheme.SOLARIZED, R.string.term_theme_solarized, Color(0xFF2AA198)),
                    Triple(TerminalColorTheme.AMOLED_BLACK, R.string.term_theme_amoled, Color(0xFF121212))
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    themeOptions.forEach { (theme, labelRes, swatchColor) ->
                        val selected = settings.colorTheme == theme
                        Surface(
                            onClick = { onSelectTheme(theme) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = if (selected) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                )
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Font Size Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.term_custom_font_size, settings.fontSizeSp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = settings.fontSizeSp.toFloat(),
                    onValueChange = { onChangeFontSize(it.roundToInt()) },
                    valueRange = TerminalPreferencesRepository.MIN_FONT_SP.toFloat()..
                        TerminalPreferencesRepository.MAX_FONT_SP.toFloat()
                )
            }

            // Monospace Fonts
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.term_custom_font_family),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fontItems = listOf(
                        TerminalFontOption.JETBRAINS_MONO to R.string.term_font_jetbrains,
                        TerminalFontOption.CASCADIA_CODE to R.string.term_font_cascadia,
                        TerminalFontOption.ROBOTO_MONO to R.string.term_font_roboto
                    )
                    fontItems.forEach { (option, labelRes) ->
                        FilterChip(
                            selected = settings.fontOption == option,
                            onClick = { onSelectFont(option) },
                            label = { Text(text = stringResource(labelRes)) }
                        )
                    }
                }
            }

            // Extra Keys Toggle
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.term_custom_extra_keys_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.term_custom_extra_keys_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.showExtraKeys,
                        onCheckedChange = onToggleExtraKeys
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.action_close))
                }
            }
        }
    }
}
