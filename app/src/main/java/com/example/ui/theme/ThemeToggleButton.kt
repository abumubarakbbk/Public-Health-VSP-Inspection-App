package com.example.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppThemeMode

@Composable
fun ThemeModeToggleButton(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "theme_toggle_button",
) {
    var expanded by remember { mutableStateOf(false) }

    val icon = when (themeMode) {
        AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
        AppThemeMode.DARK -> Icons.Filled.DarkMode
        AppThemeMode.LIGHT -> Icons.Filled.LightMode
    }

    IconButton(
        onClick = { expanded = true },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.theme_toggle_cd),
            tint = if (themeMode == AppThemeMode.SYSTEM) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            ThemeOptionMenuItem(
                title = stringResource(R.string.theme_mode_system),
                subtitle = stringResource(R.string.theme_mode_system_desc),
                icon = Icons.Filled.BrightnessAuto,
                selected = themeMode == AppThemeMode.SYSTEM,
                onClick = {
                    expanded = false
                    onThemeModeChange(AppThemeMode.SYSTEM)
                },
                testTag = "theme_option_system",
            )
            ThemeOptionMenuItem(
                title = stringResource(R.string.theme_mode_dark),
                subtitle = stringResource(R.string.theme_mode_dark_desc),
                icon = Icons.Filled.DarkMode,
                selected = themeMode == AppThemeMode.DARK,
                onClick = {
                    expanded = false
                    onThemeModeChange(AppThemeMode.DARK)
                },
                testTag = "theme_option_dark",
            )
            ThemeOptionMenuItem(
                title = stringResource(R.string.theme_mode_light),
                subtitle = stringResource(R.string.theme_mode_light_desc),
                icon = Icons.Filled.LightMode,
                selected = themeMode == AppThemeMode.LIGHT,
                onClick = {
                    expanded = false
                    onThemeModeChange(AppThemeMode.LIGHT)
                },
                testTag = "theme_option_light",
            )
        }
    }
}

@Composable
private fun ThemeOptionMenuItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    ),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        },
        trailingIcon = {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    )
}
