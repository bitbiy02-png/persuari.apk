package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.EditorialTopBar
import com.example.ui.components.UniverseBackdrop
import com.example.ui.theme.*

@Composable
fun PersonalizationSettingsScreen(
    appearance: AppAppearanceSettings,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectAccentStyle: (AppAccentStyle) -> Unit,
    onSelectAtmosphereStyle: (GlassAtmosphereStyle) -> Unit,
    onSelectTypographyScale: (ReaderTypographyScale) -> Unit,
    onTogglePageFlipAnimation: (Boolean) -> Unit,
    onResetDefault: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenProfileEdit: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenThemeStudio: () -> Unit = {},
    onOpenLunariStudio: () -> Unit = {},
    onOpenWidgetsHub: () -> Unit = {},
    onBack: () -> Unit,
    activeThemeId: String = LocalUniverseActiveTheme.current.id,
    onSelectAppTheme: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("personalization_settings_screen")
        ) {
            EditorialTopBar(
                title = "Personalisasi Tampilan",
                subtitle = "Pengaturan Semesta",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = onResetDefault,
                        modifier = Modifier.testTag("reset_appearance_button")
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelLarge,
                            color = uColors.primary
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Live Visual Theme Preview Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (appearance.atmosphereStyle == GlassAtmosphereStyle.REFLECT_MIST) {
                                    Brush.verticalGradient(
                                        listOf(
                                            uColors.reflectMistTop,
                                            uColors.reflectMistMid,
                                            uColors.reflectMistBottom
                                        )
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        listOf(uColors.reflectJournalPaper, uColors.bg)
                                    )
                                }
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PRATINJAU TAMPILAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (appearance.atmosphereStyle == GlassAtmosphereStyle.REFLECT_MIST && !uColors.isDark) {
                                        uColors.reflectHeroInk
                                    } else {
                                        uColors.primary
                                    }
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = uColors.primary
                                ) {
                                    Text(
                                        text = if (uColors.isDark) "Gelap Aktif" else "Terang Aktif",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = uColors.reflectGlassStrong,
                                border = BorderStroke(1.dp, uColors.reflectGlassBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Ketenangan dalam kabut pagi",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = (19f * appearance.typographyScale.scaleFactor).sp
                                        ),
                                        color = uColors.inkPrimary
                                    )
                                    Text(
                                        text = "“Alam tidak pernah tergesa-gesa, namun segala sesuatu selesai pada waktunya.”",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontStyle = FontStyle.Italic,
                                            fontSize = (14f * appearance.typographyScale.scaleFactor).sp
                                        ),
                                        color = uColors.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // 0. Pilihan Cepat Tema Aplikasi (Default Biru Lama, Cloud Blue, Blush Pink, Cloud Pink & Blue)
                PersonalizationSectionHeader(
                    title = "Tema Warna Aplikasi",
                    subtitle = "Terapkan tema ke seluruh menu aplikasi, atau gunakan biru default"
                )
                val quickThemes = listOf(
                    Triple(DefaultThemes.AquaDream, "Biru Default", listOf(Color(0xFF0E4B63), Color(0xFF63D7F5))),
                    Triple(DefaultThemes.CloudBlue, "Cloud Blue", listOf(Color(0xFFB8CFF0), Color(0xFFFFFFFF))),
                    Triple(DefaultThemes.BlushPink, "Blush Pink", listOf(Color(0xFFE5A4BF), Color(0xFFF8F4EE))),
                    Triple(DefaultThemes.CloudPinkBlue, "Pink & Blue", listOf(Color(0xFFF3BBD6), Color(0xFFF5F4FB), Color(0xFF9BC8FA))),
                    Triple(DefaultThemes.YellowCloudBlue, "Yellow Cloud Blue", listOf(Color(0xFFFFEE9E), Color(0xFFFFFFFF), Color(0xFFB5DAFF)))
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_quick_theme_row"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    quickThemes.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { (themeDef, shortLabel, swatchColors) ->
                                val selected = activeThemeId == themeDef.id
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("quick_theme_${themeDef.id}")
                                        .clickable { onSelectAppTheme(themeDef.id) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) uColors.primarySoft else uColors.cardSurface,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) uColors.primary else uColors.hairlineBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    Brush.horizontalGradient(swatchColors)
                                                )
                                                .border(
                                                    width = 0.8.dp,
                                                    color = themeDef.borderColor,
                                                    shape = RoundedCornerShape(12.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = themeDef.primaryColor
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Check,
                                                        contentDescription = "Tema aktif",
                                                        tint = Color.White,
                                                        modifier = Modifier
                                                            .padding(4.dp)
                                                            .size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = shortLabel,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.sp
                                            ),
                                            color = uColors.inkPrimary,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // 1. Mode Gelap / Terang
                PersonalizationSectionHeader(
                    title = "Mode Gelap & Terang",
                    subtitle = "Pilih tampilan terang, gelap, atau ikuti sistem perangkat"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = appearance.themeMode == mode
                        val icon = when (mode) {
                            AppThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                            AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                            AppThemeMode.DARK -> Icons.Outlined.DarkMode
                        }
                        val tag = when (mode) {
                            AppThemeMode.SYSTEM -> "theme_mode_system"
                            AppThemeMode.LIGHT -> "theme_mode_light"
                            AppThemeMode.DARK -> "theme_mode_dark"
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .testTag(tag)
                                .clickable { onSelectThemeMode(mode) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) uColors.primarySoft else uColors.cardSurface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) uColors.primary else uColors.hairlineBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) uColors.primary else uColors.sandSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = mode.label,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else uColors.inkPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = uColors.inkPrimary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 2. Gaya Atmosfer Latar
                PersonalizationSectionHeader(
                    title = "Gaya Atmosfer",
                    subtitle = "Atur nuansa latar di Explore, Create, dan Ruang Jurnal"
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassAtmosphereStyle.entries.forEach { style ->
                        val selected = appearance.atmosphereStyle == style
                        val tag = if (style == GlassAtmosphereStyle.REFLECT_MIST) {
                            "atmosphere_reflect_mist"
                        } else {
                            "atmosphere_editorial_paper"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(tag)
                                .clickable { onSelectAtmosphereStyle(style) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) uColors.primarySoft else uColors.cardSurface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) uColors.primary else uColors.hairlineBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (style == GlassAtmosphereStyle.REFLECT_MIST) {
                                        Icons.Outlined.BlurOn
                                    } else {
                                        Icons.Outlined.Description
                                    },
                                    contentDescription = style.label,
                                    tint = if (selected) uColors.primary else uColors.inkMuted
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = uColors.inkPrimary
                                    )
                                    Text(
                                        text = style.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = uColors.inkSecondary
                                    )
                                }
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSelectAtmosphereStyle(style) },
                                    colors = RadioButtonDefaults.colors(selectedColor = uColors.primary)
                                )
                            }
                        }
                    }
                }

                // 3. Palet Aksen Warna
                PersonalizationSectionHeader(
                    title = "Warna Aksen",
                    subtitle = "Warna penekanan tombol, sorotan, dan penanda aktif"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppAccentStyle.entries.forEach { accent ->
                        val selected = appearance.accentStyle == accent
                        val swatchColor = if (uColors.isDark) accent.darkPrimary else accent.lightPrimary
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accent_${accent.name.lowercase()}")
                                .clickable { onSelectAccentStyle(accent) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) uColors.primarySoft else uColors.cardSurface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) swatchColor else uColors.hairlineBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(2.dp, uColors.cardSurface, CircleShape)
                                )
                                Text(
                                    text = accent.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = uColors.inkPrimary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 4. Skala Tipografi Bacaan
                PersonalizationSectionHeader(
                    title = "Ukuran Tipografi Bacaan",
                    subtitle = "Menyesuaikan ukuran huruf saat membaca jurnal & esai"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReaderTypographyScale.entries.forEach { scale ->
                        val selected = appearance.typographyScale == scale
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectTypographyScale(scale) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) uColors.primary else uColors.cardSurface,
                            border = BorderStroke(1.dp, if (selected) uColors.primary else uColors.hairlineBorder)
                        ) {
                            Text(
                                text = scale.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else uColors.inkPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }

                // 5. Animasi Flipbook Arsip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTogglePageFlipAnimation(!appearance.enablePageFlipAnimation) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoStories,
                            contentDescription = "Animasi Balik Halaman",
                            tint = uColors.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Animasi Balik Halaman 3D",
                                style = MaterialTheme.typography.titleMedium,
                                color = uColors.inkPrimary
                            )
                            Text(
                                text = "Efek tumpukan & flip 3D saat menggeser arsip foto/video",
                                style = MaterialTheme.typography.bodySmall,
                                color = uColors.inkSecondary
                            )
                        }
                        Switch(
                            checked = appearance.enablePageFlipAnimation,
                            onCheckedChange = onTogglePageFlipAnimation,
                            modifier = Modifier.testTag("toggle_page_flip_animation")
                        )
                    }
                }

                // 6. Pengaturan Terkait Lainnya
                PersonalizationSectionHeader(
                    title = "Pengaturan Lainnya",
                    subtitle = "Suara Lunari, profil, dan cadangan arsip"
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Column {
                        SettingsShortcutRow(
                            icon = Icons.Outlined.Palette,
                            title = "Theme Studio (Tema & Mesin Visual)",
                            subtitle = "Pilih 9 tema bawaan, buat tema kustom & latar",
                            modifier = Modifier.testTag("open_theme_studio_row"),
                            onClick = onOpenThemeStudio
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = uColors.hairlineBorder
                        )
                        SettingsShortcutRow(
                            icon = Icons.Outlined.AutoAwesome,
                            title = "Lunari Studio (Kostum & Akuarium)",
                            subtitle = "Kostum, topi, ornamen & dekorasi akuarium Lunari",
                            modifier = Modifier.testTag("open_lunari_studio_row"),
                            onClick = onOpenLunariStudio
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = uColors.hairlineBorder
                        )
                        SettingsShortcutRow(
                            icon = Icons.Outlined.Widgets,
                            title = "Persuari Widgets (Layar Utama)",
                            subtitle = "Kalender, To-Do, Galeri, Jurnal, Lunari & Insight Harian",
                            modifier = Modifier.testTag("open_widgets_hub_row"),
                            onClick = onOpenWidgetsHub
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = uColors.hairlineBorder
                        )
                        SettingsShortcutRow(
                            icon = Icons.Outlined.RecordVoiceOver,
                            title = "Suara & Identitas Lunari",
                            subtitle = "Atur karakter vokal, kecepatan & volume",
                            onClick = onOpenVoiceSettings
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = uColors.hairlineBorder
                        )
                        SettingsShortcutRow(
                            icon = Icons.Outlined.PersonOutline,
                            title = "Sunting Profil & Fokus Intelektual",
                            subtitle = "Ubah nama, bio, foto & kutipan pribadi",
                            onClick = onOpenProfileEdit
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = uColors.hairlineBorder
                        )
                        SettingsShortcutRow(
                            icon = Icons.Outlined.Backup,
                            title = "Cadangan & Pemulihan (.zip)",
                            subtitle = "Ekspor atau pulihkan seluruh arsip lokal",
                            onClick = onOpenBackup
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun PersonalizationSectionHeader(
    title: String,
    subtitle: String
) {
    val uColors = LocalUniverseColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = uColors.inkPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = uColors.inkSecondary
        )
    }
}

@Composable
private fun SettingsShortcutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = uColors.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = uColors.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = uColors.inkSecondary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = uColors.inkMuted
        )
    }
}
