package com.devwithzachary.completelinuxinstaller.ui.screens.settings.cards

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devwithzachary.completelinuxinstaller.BuildConfig
import com.devwithzachary.completelinuxinstaller.billing.DonationTier
import com.devwithzachary.completelinuxinstaller.theme.CyberGlyphs
import com.devwithzachary.completelinuxinstaller.theme.TerminalTheme
import com.devwithzachary.completelinuxinstaller.theme.TerminalThemeCodec
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaBottomSheet
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaMonospaceChip
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaSectionHeader
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaSegmentedGroup
import com.devwithzachary.completelinuxinstaller.ui.screens.donate.AppTierIconPreview
import com.devwithzachary.completelinuxinstaller.ui.screens.terminal.TerminalFonts
import com.devwithzachary.completelinuxinstaller.ui.theme.AppColorTheme
import com.devwithzachary.completelinuxinstaller.ui.theme.AppThemeMode
import com.devwithzachary.completelinuxinstaller.ui.theme.LoaMonoTextStyle
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalAppearanceCard(
    appThemeMode: AppThemeMode,
    onSetAppThemeMode: (AppThemeMode) -> Unit,
    useDynamicColor: Boolean,
    onSetUseDynamicColor: (Boolean) -> Unit,
    appColorTheme: AppColorTheme = AppColorTheme.CLASSIC,
    unlockedDonationTiers: Set<DonationTier> = emptySet(),
    onSetAppColorTheme: (AppColorTheme) -> Unit = {},
    terminalTheme: TerminalTheme,
    customThemes: List<TerminalTheme> = emptyList(),
    terminalFontSize: Int,
    terminalFontFamily: String,
    nerdFontFallbackEnabled: Boolean = true,
    customFonts: List<TerminalFonts.CustomFontEntry> = emptyList(),
    onSelectTheme: (String) -> Unit,
    onSaveCustomTheme: (String?, String, Color, Color, Color, Color, List<Color>) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteCustomTheme: (String) -> Unit = {},
    onImportCustomTheme: (String) -> Result<TerminalTheme> = { Result.failure(UnsupportedOperationException()) },
    onSetTerminalFontSize: (Int) -> Unit,
    onSetTerminalFontFamily: (String) -> Unit,
    onSetNerdFontFallbackEnabled: (Boolean) -> Unit = {},
    onImportCustomFont: (String, InputStream) -> Result<TerminalFonts.CustomFontEntry> = { _, _ -> Result.failure(UnsupportedOperationException()) },
    onDeleteCustomFont: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val supportsDynamicColor = isInspection || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var showCustomThemeSheet by remember { mutableStateOf(false) }
    var showImportThemeSheet by remember { mutableStateOf(false) }
    var editingColorTarget by remember { mutableStateOf<String?>(null) }
    var colorHexInput by remember { mutableStateOf("") }

    var editingThemeId by remember(terminalTheme) {
        mutableStateOf(if (terminalTheme.isCustom) terminalTheme.id else null)
    }
    var customThemeName by remember(terminalTheme) {
        mutableStateOf(if (terminalTheme.isCustom) terminalTheme.name else "${terminalTheme.name} Custom")
    }
    var customFg by remember(terminalTheme) { mutableStateOf(terminalTheme.defaultFg) }
    var customBg by remember(terminalTheme) { mutableStateOf(terminalTheme.defaultBg) }
    var customCursor by remember(terminalTheme) { mutableStateOf(terminalTheme.cursorColor) }
    var customSelection by remember(terminalTheme) { mutableStateOf(terminalTheme.selectionColor) }
    var customAnsiColors by remember(terminalTheme) { mutableStateOf(terminalTheme.ansiColors) }

    var importThemeText by remember { mutableStateOf("") }
    var importThemeError by remember { mutableStateOf<String?>(null) }
    var themeFeedbackMsg by remember { mutableStateOf<String?>(null) }
    var fontFeedbackMsg by remember { mutableStateOf<String?>(null) }

    val allThemes = remember(customThemes) {
        TerminalTheme.PRESETS + customThemes
    }

    val openEditorForTheme: (TerminalTheme) -> Unit = { seed ->
        editingThemeId = if (seed.isCustom) seed.id else null
        customThemeName = if (seed.isCustom) seed.name else "${seed.name} Custom"
        customFg = seed.defaultFg
        customBg = seed.defaultBg
        customCursor = seed.cursorColor
        customSelection = seed.selectionColor
        customAnsiColors = seed.ansiColors
        themeFeedbackMsg = null
        showCustomThemeSheet = true
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fileName = resolveDocumentName(context, uri) ?: "custom_font.ttf"
        val result = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                onImportCustomFont(fileName, stream)
            } ?: Result.failure(IllegalStateException("Unable to open selected font file"))
        } catch (e: Exception) {
            Result.failure(e)
        }
        fontFeedbackMsg = result.fold(
            onSuccess = { entry -> "Imported ${entry.displayName}" },
            onFailure = { err -> err.message ?: "Failed to import font" }
        )
    }

    val themeFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalStateException("Unable to read selected file")
            importThemeText = content
            importThemeError = null
        } catch (e: Exception) {
            importThemeError = e.message ?: "Failed to read theme file"
        }
    }

    val previewFontFamily = remember(terminalFontFamily, context) {
        TerminalFonts.getComposeFontFamily(context, terminalFontFamily)
    }
    val nerdFontFamily = TerminalFonts.NerdSymbolsFontFamily
    fun toPreviewText(text: String): String {
        return if (terminalFontFamily == TerminalFonts.CYBER_GLYPHS) CyberGlyphs.transformText(text) else text
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LoaSectionHeader(title = "Appearance")

        LoaSegmentedGroup {
            // 1. App Theme Mode (System / Light / Dark)
            item { shape ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "App Theme",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "Choose system, light, or dark appearance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AppThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = appThemeMode == mode,
                                    onClick = { onSetAppThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = AppThemeMode.entries.size
                                    ),
                                    label = {
                                        Text(
                                            text = mode.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Supporter Color Theme & App Icon (Play Store unlocked tiers)
            if (BuildConfig.IS_PLAY_STORE && unlockedDonationTiers.isNotEmpty()) {
                item { shape ->
                    val availableThemes = listOf(AppColorTheme.CLASSIC) +
                        DonationTier.entries.filter { it in unlockedDonationTiers }.map { it.colorTheme }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = shape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "App Color Theme & Icon",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                LoaMonospaceChip(text = appColorTheme.label)
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(availableThemes) { theme ->
                                    val isSelected = appColorTheme == theme
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSetAppColorTheme(theme) },
                                        leadingIcon = {
                                            AppTierIconPreview(theme = theme, size = 20.dp)
                                        },
                                        label = {
                                            Text(
                                                text = theme.label,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Dynamic Color Toggle
            row(
                title = "Dynamic Color",
                subtitle = if (supportsDynamicColor) {
                    if (useDynamicColor) "Material You wallpaper palette" else "LinuxOnAndroid Classic palette"
                } else {
                    "Requires Android 12 or higher"
                },
                leadingIcon = Icons.Rounded.ColorLens,
                enabled = supportsDynamicColor,
                trailingContent = {
                    Switch(
                        checked = useDynamicColor && supportsDynamicColor,
                        onCheckedChange = onSetUseDynamicColor,
                        enabled = supportsDynamicColor
                    )
                },
                onClick = {
                    if (supportsDynamicColor) {
                        onSetUseDynamicColor(!useDynamicColor)
                    }
                }
            )

            // 3. Terminal Theme Presets & Live Preview
            item { shape ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Terminal Theme",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            LoaMonospaceChip(text = terminalTheme.name)
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(allThemes, key = { it.id }) { theme ->
                                val isSelected = terminalTheme.id == theme.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (theme.isCustom && isSelected) {
                                            openEditorForTheme(theme)
                                        } else {
                                            onSelectTheme(theme.id)
                                        }
                                    },
                                    label = { Text(theme.name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(theme.defaultBg)
                                                .border(1.dp, theme.defaultFg, CircleShape)
                                        )
                                    },
                                    trailingIcon = if (theme.isCustom) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit custom theme",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = terminalTheme.defaultBg,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val promptLine = buildAnnotatedString {
                                    if (nerdFontFallbackEnabled) {
                                        withStyle(SpanStyle(color = terminalTheme.ansiColors[4], fontFamily = nerdFontFamily)) {
                                            append("\uf17c ")
                                        }
                                    }
                                    withStyle(SpanStyle(color = terminalTheme.ansiColors[4], fontFamily = previewFontFamily)) {
                                        append(toPreviewText("ubuntu "))
                                    }
                                    if (nerdFontFallbackEnabled) {
                                        withStyle(SpanStyle(color = terminalTheme.ansiColors[6], fontFamily = nerdFontFamily)) {
                                            append("\uf07b ")
                                        }
                                    }
                                    withStyle(SpanStyle(color = terminalTheme.ansiColors[6], fontFamily = previewFontFamily)) {
                                        append(toPreviewText("~/code "))
                                    }
                                    if (nerdFontFallbackEnabled) {
                                        withStyle(SpanStyle(color = terminalTheme.ansiColors[2], fontFamily = nerdFontFamily)) {
                                            append("\ue0a0 ")
                                        }
                                    }
                                    withStyle(SpanStyle(color = terminalTheme.ansiColors[2], fontFamily = previewFontFamily)) {
                                        append(toPreviewText("main"))
                                    }
                                }
                                Text(
                                    text = promptLine,
                                    fontSize = terminalFontSize.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = toPreviewText("$ ls -la --icons"),
                                    color = terminalTheme.defaultFg,
                                    fontFamily = previewFontFamily,
                                    fontSize = terminalFontSize.sp
                                )
                                val filesLine = buildAnnotatedString {
                                    if (nerdFontFallbackEnabled) {
                                        withStyle(SpanStyle(color = terminalTheme.ansiColors[3], fontFamily = nerdFontFamily)) {
                                            append("\uf121 ")
                                        }
                                    }
                                    withStyle(SpanStyle(color = terminalTheme.ansiColors[3], fontFamily = previewFontFamily)) {
                                        append(toPreviewText("main.rs  "))
                                    }
                                    if (nerdFontFallbackEnabled) {
                                        withStyle(SpanStyle(color = terminalTheme.defaultFg, fontFamily = nerdFontFamily)) {
                                            append("\uf15c ")
                                        }
                                    }
                                    withStyle(SpanStyle(color = terminalTheme.defaultFg, fontFamily = previewFontFamily)) {
                                        append(toPreviewText("README.md  "))
                                    }
                                    if (nerdFontFallbackEnabled) {
                                        withStyle(SpanStyle(color = terminalTheme.ansiColors[4], fontFamily = nerdFontFamily)) {
                                            append("\uf07b ")
                                        }
                                    }
                                    withStyle(SpanStyle(color = terminalTheme.ansiColors[4], fontFamily = previewFontFamily)) {
                                        append(toPreviewText("src/"))
                                    }
                                }
                                Text(
                                    text = filesLine,
                                    fontSize = terminalFontSize.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Compact 16-color ANSI palette swatch strip
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    for (rowStart in listOf(0, 8)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            for (idx in rowStart until rowStart + 8) {
                                                val swatch = terminalTheme.ansiColors.getOrElse(idx) { terminalTheme.defaultFg }
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(swatch)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Terminal Font Size Slider
            item { shape ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Terminal Font Size",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            LoaMonospaceChip(text = "${terminalFontSize}sp")
                        }

                        Slider(
                            value = terminalFontSize.toFloat(),
                            onValueChange = { onSetTerminalFontSize(it.toInt()) },
                            valueRange = 10f..24f,
                            steps = 13,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "10sp",
                                style = LoaMonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "14sp",
                                style = LoaMonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "24sp",
                                style = LoaMonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 5. Terminal Font Family
            item { shape ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Terminal Font Family",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(TerminalFonts.AVAILABLE_FONTS) { family ->
                                val isSelected = terminalFontFamily == family
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSetTerminalFontFamily(family) },
                                    label = { Text(family) },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null
                                )
                            }
                            items(customFonts, key = { it.id }) { customEntry ->
                                val isSelected = terminalFontFamily == customEntry.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSetTerminalFontFamily(customEntry.id) },
                                    label = { Text(customEntry.displayName) },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Delete ${customEntry.displayName}",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    onDeleteCustomFont(customEntry.id)
                                                    fontFeedbackMsg = "Removed ${customEntry.displayName}"
                                                }
                                        )
                                    }
                                )
                            }
                            item(key = "import_custom_font") {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        fontPickerLauncher.launch(
                                            arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*")
                                        )
                                    },
                                    label = { Text("Import .ttf/.otf") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }

                        if (!fontFeedbackMsg.isNullOrBlank()) {
                            Text(
                                text = fontFeedbackMsg!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 6. Nerd Font Icons Fallback Toggle
            row(
                title = "Nerd Font Icons",
                subtitle = "Render Powerline, Devicon, and Nerd Font symbols in the terminal",
                trailingContent = {
                    Switch(
                        checked = nerdFontFallbackEnabled,
                        onCheckedChange = onSetNerdFontFallbackEnabled
                    )
                },
                onClick = { onSetNerdFontFallbackEnabled(!nerdFontFallbackEnabled) }
            )

            // 7. Customize, Import & Export Terminal Palette
            row(
                title = "Customize & Import Palette",
                subtitle = "Create named themes, edit ANSI 16 colors, or import/export",
                leadingIcon = Icons.Rounded.Tune,
                trailingContent = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                onClick = { openEditorForTheme(terminalTheme) }
            )
        }
    }

    if (showCustomThemeSheet) {
        val ansiLabels = remember {
            listOf(
                "0: Black", "1: Red", "2: Green", "3: Yellow",
                "4: Blue", "5: Magenta", "6: Cyan", "7: White",
                "8: Bright Black", "9: Bright Red", "10: Bright Green", "11: Bright Yellow",
                "12: Bright Blue", "13: Bright Magenta", "14: Bright Cyan", "15: Bright White"
            )
        }

        val draftTheme = remember(
            editingThemeId, customThemeName, customFg, customBg, customCursor, customSelection, customAnsiColors
        ) {
            TerminalTheme(
                id = editingThemeId ?: "custom_draft",
                name = customThemeName.trim().ifEmpty { "Custom Theme" },
                defaultFg = customFg,
                defaultBg = customBg,
                cursorColor = customCursor,
                selectionColor = customSelection,
                ansiColors = customAnsiColors,
                isCustom = true
            )
        }

        LoaBottomSheet(
            onDismissRequest = { showCustomThemeSheet = false },
            title = if (editingThemeId != null) "Edit Custom Theme" else "Create Custom Theme",
            subtitle = "Customize colors, fork a preset, or import/export"
        ) {
            OutlinedTextField(
                value = customThemeName,
                onValueChange = { customThemeName = it },
                label = { Text("Theme Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Start from preset",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(allThemes, key = { "seed_${it.id}" }) { seed ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            customFg = seed.defaultFg
                            customBg = seed.defaultBg
                            customCursor = seed.cursorColor
                            customSelection = seed.selectionColor
                            customAnsiColors = seed.ansiColors
                            if (editingThemeId == null) {
                                customThemeName = "${seed.name} Custom"
                            }
                        },
                        label = { Text(seed.name) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(seed.defaultBg)
                                    .border(1.dp, seed.defaultFg, CircleShape)
                            )
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        importThemeText = ""
                        importThemeError = null
                        showImportThemeSheet = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Import", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        copyTextToClipboard(context, "Terminal Theme JSON", TerminalThemeCodec.exportToJson(draftTheme))
                        themeFeedbackMsg = "Copied JSON to clipboard"
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        copyTextToClipboard(context, "Termux colors.properties", TerminalThemeCodec.exportToProperties(draftTheme))
                        themeFeedbackMsg = "Copied Termux properties"
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Termux", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (!themeFeedbackMsg.isNullOrBlank()) {
                Text(
                    text = themeFeedbackMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item {
                    Text(
                        text = "Base Colors",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                item {
                    ColorSwatchPickerRow(title = "Default Foreground", color = customFg) {
                        editingColorTarget = "fg"
                        colorHexInput = TerminalTheme.colorToHex(customFg)
                    }
                }
                item {
                    ColorSwatchPickerRow(title = "Default Background", color = customBg) {
                        editingColorTarget = "bg"
                        colorHexInput = TerminalTheme.colorToHex(customBg)
                    }
                }
                item {
                    ColorSwatchPickerRow(title = "Cursor Color", color = customCursor) {
                        editingColorTarget = "cursor"
                        colorHexInput = TerminalTheme.colorToHex(customCursor)
                    }
                }
                item {
                    ColorSwatchPickerRow(title = "Selection Highlight", color = customSelection) {
                        editingColorTarget = "selection"
                        colorHexInput = TerminalTheme.colorToHex(customSelection)
                    }
                }
                item {
                    Text(
                        text = "ANSI 16 Palette",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(ansiLabels.indices.toList()) { idx ->
                    val color = customAnsiColors.getOrElse(idx) { MaterialTheme.colorScheme.onSurface }
                    ColorSwatchPickerRow(title = ansiLabels[idx], color = color) {
                        editingColorTarget = "ansi_$idx"
                        colorHexInput = TerminalTheme.colorToHex(color)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (editingThemeId != null) {
                    TextButton(
                        onClick = {
                            onDeleteCustomTheme(editingThemeId!!)
                            showCustomThemeSheet = false
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { showCustomThemeSheet = false }) {
                    Text("Cancel")
                }
                if (editingThemeId != null) {
                    OutlinedButton(
                        onClick = {
                            onSaveCustomTheme(
                                null,
                                customThemeName,
                                customFg,
                                customBg,
                                customCursor,
                                customSelection,
                                customAnsiColors
                            )
                            showCustomThemeSheet = false
                        }
                    ) {
                        Text("Save Copy")
                    }
                }
                Button(
                    onClick = {
                        onSaveCustomTheme(
                            editingThemeId,
                            customThemeName,
                            customFg,
                            customBg,
                            customCursor,
                            customSelection,
                            customAnsiColors
                        )
                        showCustomThemeSheet = false
                    }
                ) {
                    Text("Save")
                }
            }
        }
    }

    if (showImportThemeSheet) {
        LoaBottomSheet(
            onDismissRequest = { showImportThemeSheet = false },
            title = "Import Terminal Theme",
            subtitle = "Paste LinuxOnAndroid JSON, Windows Terminal JSON, or Termux colors.properties"
        ) {
            OutlinedTextField(
                value = importThemeText,
                onValueChange = {
                    importThemeText = it
                    importThemeError = null
                },
                label = { Text("Theme JSON or colors.properties") },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth()
            )

            if (!importThemeError.isNullOrBlank()) {
                Text(
                    text = importThemeError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        themeFilePickerLauncher.launch(
                            arrayOf("application/json", "text/plain", "*/*")
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Pick File")
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { showImportThemeSheet = false }) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val result = onImportCustomTheme(importThemeText)
                        result.fold(
                            onSuccess = {
                                showImportThemeSheet = false
                                showCustomThemeSheet = false
                            },
                            onFailure = { err ->
                                importThemeError = err.message ?: "Unable to parse theme"
                            }
                        )
                    }
                ) {
                    Text("Import")
                }
            }
        }
    }

    if (editingColorTarget != null) {
        val swatches = remember {
            listOf(
                Color(0xFF000000), Color(0xFF1E1E1E), Color(0xFF282A36), Color(0xFF002B36),
                Color(0xFFFFFFFF), Color(0xFFF8F8F2), Color(0xFF839496), Color(0xFF50FA7B),
                Color(0xFFFF5555), Color(0xFFBD93F9), Color(0xFF8BE9FD), Color(0xFFFFB86C),
                Color(0xFFF1FA8C), Color(0xFF6272A4), Color(0xFF2AA198), Color(0xFF268BD2)
            )
        }

        LoaBottomSheet(
            onDismissRequest = { editingColorTarget = null },
            title = "Edit Hex Color"
        ) {
            OutlinedTextField(
                value = colorHexInput,
                onValueChange = { colorHexInput = it },
                label = { Text("Hex Code (e.g. #FF0055)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            val previewColor = TerminalTheme.hexToColor(colorHexInput, Color.Transparent)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Preview", style = MaterialTheme.typography.bodyMedium)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(previewColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(swatches) { swatch ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable { colorHexInput = TerminalTheme.colorToHex(swatch) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { editingColorTarget = null }) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val parsed = TerminalTheme.hexToColor(colorHexInput, customFg)
                        when (val target = editingColorTarget) {
                            "fg" -> customFg = parsed
                            "bg" -> customBg = parsed
                            "cursor" -> customCursor = parsed
                            "selection" -> customSelection = parsed
                            else -> {
                                if (target != null && target.startsWith("ansi_")) {
                                    val idx = target.removePrefix("ansi_").toIntOrNull() ?: 0
                                    if (idx in customAnsiColors.indices) {
                                        customAnsiColors = customAnsiColors.toMutableList().also { it[idx] = parsed }
                                    }
                                }
                            }
                        }
                        editingColorTarget = null
                    }
                ) {
                    Text("Apply Color")
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchPickerRow(
    title: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = TerminalTheme.colorToHex(color),
                style = LoaMonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
            )
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun resolveDocumentName(context: Context, uri: Uri): String? {
    if (uri.scheme == "content") {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
        } catch (_: Exception) {
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
}
