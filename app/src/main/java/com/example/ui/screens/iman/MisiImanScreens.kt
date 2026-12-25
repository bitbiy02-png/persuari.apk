package com.example.ui.screens.iman

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.iman.QuranSurahCatalog
import com.example.data.iman.RuangImanStreakState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
internal fun MisiImanDetailScreen(
    streakState: RuangImanStreakState,
    palette: ImanPalette,
    onBack: () -> Unit,
    onOpenQuranMission: () -> Unit,
    onOpenStreakHistory: () -> Unit,
    onConfirmDailyBatch: () -> Unit,
    onConfirmBonusBatch: () -> Unit = {},
    onStartNewKhatam: () -> Unit = {}
) {
    val batchPlan = streakState.currentBatchPlan
    val khatamPercent = (streakState.khatamProgressFraction * 100f).toInt().coerceIn(0, 100)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("misi_iman_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ImanSubScreenHeader(
                title = "Misi Iman",
                subtitle = "20 ayat setiap hari, berurutan hingga Khatam.",
                palette = palette,
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = onOpenStreakHistory,
                        modifier = Modifier.testTag("misi_open_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "Riwayat streak",
                            tint = palette.inkPrimary
                        )
                    }
                }
            )
        }

        // Gentle Lunari reminder note (non-judgmental)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.lavenderCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Catatan dari Lunari",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.accentLavender
                    )
                    Text(
                        text = when {
                            streakState.isKhatamReached ->
                                "MasyaAllah, seluruh 6.236 ayat dari Al-Fatihah hingga An-Nas sudah selesai dibaca. Semoga membawa keberkahan yang terus mengalir."
                            streakState.isRecoveryAvailable ->
                                "Tidak apa-apa sempat terlewat. Baca ${streakState.recoveryTargetPages} sesi (${streakState.dailyAyatTarget} ayat per sesi) untuk menghidupkan kembali streak ${streakState.previousStreakBeforeBreak} harimu."
                            streakState.todayCompleted ->
                                "Terima kasih sudah meluangkan waktu membaca ${streakState.todayAyatRead} ayat hari ini. Besok kita lanjutkan dari ${batchPlan.rangeLabel}."
                            else ->
                                "Target hari ini ${batchPlan.verseCount} ayat berurutan (${batchPlan.rangeLabel}). Mulai pelan-pelan dari Al-Fatihah hingga Khatam."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }
        }

        // Khatam Target Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.blueCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("misi_khatam_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = null,
                                tint = palette.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (streakState.isKhatamReached) {
                                    "Alhamdulillah, Khatam!"
                                } else {
                                    "Target Khatam Al-Qur'an"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.inkPrimary
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = palette.ivoryCard
                        ) {
                            Text(
                                text = if (streakState.khatamCount > 0) {
                                    "${streakState.khatamCount}x Khatam • $khatamPercent%"
                                } else {
                                    "$khatamPercent%"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accentBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { streakState.khatamProgressFraction },
                        color = palette.accentBlue,
                        trackColor = palette.cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${streakState.sequentialVersesRead} / ${QuranSurahCatalog.TOTAL_VERSES} ayat",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = if (streakState.isKhatamReached) {
                                "114 surah tuntas"
                            } else {
                                "Sisa ${streakState.remainingVersesToKhatam} ayat (${streakState.remainingDaysToKhatam} hari)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }

                    if (streakState.isKhatamReached) {
                        Button(
                            onClick = onStartNewKhatam,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentBlue,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("misi_start_new_khatam_button")
                        ) {
                            Text("Mulai Putaran Khatam Baru (Al-Fatihah 1:1)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Active Flame / Recovery / Daily 20-Ayat Mission Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.ivoryCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                (if (streakState.isFlameActive) palette.flameActive else palette.flameInactive)
                                    .copy(alpha = 0.14f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (streakState.isFlameActive) {
                                Icons.Rounded.LocalFireDepartment
                            } else {
                                Icons.Outlined.LocalFireDepartment
                            },
                            contentDescription = "Status api streak",
                            tint = if (streakState.isFlameActive) palette.flameActive else palette.flameInactive,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Text(
                        text = when {
                            streakState.isRecoveryAvailable -> "Api streak sedang padam"
                            streakState.currentStreak > 0 -> "${streakState.currentStreak} hari berturut-turut"
                            else -> "Siap memulai hari pertama"
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (!streakState.isKhatamReached) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.blueCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Target Bacaan: Hari ke-${batchPlan.dayNumber} dari ${batchPlan.totalDays}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accentBlue
                                )
                                Text(
                                    text = "${batchPlan.rangeLabel} (${batchPlan.verseCount} ayat)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.inkPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (streakState.isRecoveryAvailable) {
                        val remaining = (streakState.recoveryTargetPages - streakState.recoveryPagesCompleted).coerceAtLeast(0)
                        LinearProgressIndicator(
                            progress = {
                                (streakState.recoveryPagesCompleted.toFloat() / streakState.recoveryTargetPages.toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            color = palette.accentBlue,
                            trackColor = palette.cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Text(
                            text = "Pemulihan: ${streakState.recoveryPagesCompleted} dari ${streakState.recoveryTargetPages} sesi 20 ayat selesai ($remaining lagi)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("misi_recovery_progress_text")
                        )
                    } else {
                        Text(
                            text = when {
                                streakState.isKhatamReached -> "Semua 6.236 ayat dalam putaran ini telah selesai dibaca."
                                streakState.todayCompleted -> "Misi ${streakState.todayAyatRead} ayat hari ini sudah tercatat."
                                else -> "Target harian: baca ${batchPlan.verseCount} ayat Al-Qur'an secara berurutan."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = onOpenQuranMission,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("misi_open_quran_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (streakState.isKhatamReached) {
                                "Buka Mushaf Al-Qur'an"
                            } else {
                                "Baca ${batchPlan.verseCount} Ayat Sekarang"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (!streakState.isKhatamReached) {
                        if (!streakState.todayCompleted) {
                            OutlinedButton(
                                onClick = onConfirmDailyBatch,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, palette.accentBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("misi_confirm_complete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        streakState.isRecoveryAvailable ->
                                            "Tandai Sesi Pemulihan 20 Ayat (${streakState.recoveryPagesCompleted}/${streakState.recoveryTargetPages})"
                                        batchPlan.isFinalKhatamBatch ->
                                            "Tandai ${batchPlan.verseCount} Ayat Terakhir & Khatam"
                                        else ->
                                            "Tandai ${batchPlan.verseCount} Ayat Selesai"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = onConfirmBonusBatch,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, palette.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("misi_confirm_bonus_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Lanjut ${batchPlan.verseCount} Ayat Berikutnya (Kejar Khatam)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = "Streak membantu menjaga kebiasaan baik, bukan ukuran keimanan seseorang.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
internal fun StreakHistoryScreen(
    streakState: RuangImanStreakState,
    palette: ImanPalette,
    onBack: () -> Unit,
    onOpenMisiIman: () -> Unit
) {
    val calendarDays = remember(streakState.completedDates) {
        buildCurrentMonthCalendar()
    }
    val monthLabel = remember {
        SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Calendar.getInstance().time)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("streak_history_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ImanSubScreenHeader(
                title = "Riwayat Streak",
                subtitle = "Catatan konsistensi 20 ayat setiap hari.",
                palette = palette,
                onBack = onBack
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "Streak saat ini",
                    value = "${streakState.currentStreak} hari",
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Progres Khatam",
                    value = "${streakState.sequentialVersesRead}/${QuranSurahCatalog.TOTAL_VERSES}",
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (streakState.isRecoveryAvailable) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.ivoryCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Pemulihan Streak Tersedia",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Baca ${streakState.recoveryTargetPages} sesi 20 ayat (${streakState.recoveryPagesCompleted}/${streakState.recoveryTargetPages} selesai) untuk memulihkan streak ${streakState.previousStreakBeforeBreak} hari sebelumnya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                        TextButton(onClick = onOpenMisiIman) {
                            Text("Buka Misi Iman", color = palette.accentBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Monthly Reading Activity Calendar
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.blueCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = monthLabel.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary
                    )
                    val dayHeaders = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
                    Row(modifier = Modifier.fillMaxWidth()) {
                        dayHeaders.forEach { d ->
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    calendarDays.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            week.forEach { cell ->
                                val completed = cell != null && streakState.completedDates.contains(cell.iso)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                cell == null -> Color.Transparent
                                                completed -> palette.accentBlue
                                                else -> palette.ivoryCard.copy(alpha = 0.65f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cell != null) {
                                        Text(
                                            text = cell.day.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (completed) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (completed) Color.White else palette.inkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (streakState.recoveryHistory.isNotEmpty()) {
            item {
                Text(
                    text = "Riwayat Pemulihan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.inkPrimary
                )
            }
            items(streakState.recoveryHistory, key = { "rec_${it.dateIso}_${it.completedAtMs}" }) { rec ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.lavenderCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dipulihkan ke ${rec.restoredStreak} hari",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "${rec.pagesRead} sesi x 20 ayat selesai",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                        Text(
                            text = rec.dateIso,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentLavender
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Riwayat Misi Selesai",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.inkPrimary
            )
        }

        if (streakState.missionHistory.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.ivoryCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada catatan misi selesai. Mulai 20 ayat pertama dari Al-Fatihah kapan pun kamu siap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(streakState.missionHistory, key = { "mis_${it.dateIso}_${it.completedAtMs}" }) { rec ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.ivoryCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.note.ifBlank { "Misi harian (${rec.ayatRead} ayat)" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = palette.inkPrimary
                            )
                            Text(
                                text = rec.dateIso,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Selesai",
                            tint = palette.accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Streak hanya pencatat konsistensi, bukan ukuran keimanan. Istirahat saat perlu, lalu lanjutkan lagi perlahan.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    palette: ImanPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.ivoryCard,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                color = palette.inkPrimary
            )
        }
    }
}

@Composable
internal fun ImanSubScreenHeader(
    title: String,
    subtitle: String,
    palette: ImanPalette,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("iman_back_button")
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.ivoryCard),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp),
                color = palette.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
        if (trailing != null) trailing()
    }
}

private data class CalendarDayCell(val day: Int, val iso: String)

private fun buildCurrentMonthCalendar(): List<CalendarDayCell?> {
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
    val leadingBlanks = if (firstDayOfWeek == Calendar.SUNDAY) 6 else firstDayOfWeek - Calendar.MONDAY
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    val cells = mutableListOf<CalendarDayCell?>()
    repeat(leadingBlanks) { cells += null }
    for (d in 1..maxDay) {
        cal.set(Calendar.DAY_OF_MONTH, d)
        cells += CalendarDayCell(day = d, iso = fmt.format(cal.time))
    }
    while (cells.size % 7 != 0) {
        cells += null
    }
    return cells
}
