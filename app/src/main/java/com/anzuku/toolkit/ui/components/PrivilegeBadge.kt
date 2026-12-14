package com.anzuku.toolkit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anzuku.toolkit.R
import com.anzuku.toolkit.domain.model.PrivilegeMode
import com.anzuku.toolkit.ui.theme.AnzukuStatusColors

/**
 * Compact pill badge shown in the Top App Bar indicating the current shell privilege level.
 */
@Composable
fun PrivilegeBadge(
    privilegeMode: PrivilegeMode,
    isChecking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f || isSystemInDarkTheme()

    val (dotColor, labelText) = when {
        isChecking -> {
            MaterialTheme.colorScheme.primary to stringResource(R.string.privilege_checking)
        }
        privilegeMode == PrivilegeMode.ROOT -> {
            val color = if (isDarkSurface) AnzukuStatusColors.RootDark else AnzukuStatusColors.RootLight
            color to stringResource(R.string.privilege_root)
        }
        privilegeMode == PrivilegeMode.TEMP_ROOT -> {
            val color = if (isDarkSurface) AnzukuStatusColors.TempRootDark else AnzukuStatusColors.TempRootLight
            color to stringResource(R.string.privilege_temp_root)
        }
        privilegeMode == PrivilegeMode.SHIZUKU -> {
            val color = if (isDarkSurface) AnzukuStatusColors.ShizukuDark else AnzukuStatusColors.ShizukuLight
            color to stringResource(R.string.privilege_shizuku)
        }
        else -> {
            val color = if (isDarkSurface) AnzukuStatusColors.NoneDark else AnzukuStatusColors.NoneLight
            color to stringResource(R.string.privilege_none)
        }
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = dotColor.copy(alpha = if (isDarkSurface) 0.16f else 0.11f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = dotColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
