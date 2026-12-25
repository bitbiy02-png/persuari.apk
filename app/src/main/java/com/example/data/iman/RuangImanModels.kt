package com.example.data.iman

import kotlinx.serialization.Serializable

const val REFLEKSI_JOURNAL_TAG = "refleksi_ruang_iman"
const val REFLEKSI_JOURNAL_LEGACY_LABEL = "Refleksi"
const val DAILY_AYAT_TARGET = 20
const val TOTAL_KHATAM_DAYS = (QuranSurahCatalog.TOTAL_VERSES + DAILY_AYAT_TARGET - 1) / DAILY_AYAT_TARGET

@Serializable
data class RecoveryRecord(
    val dateIso: String,
    val restoredStreak: Int,
    val pagesRead: Int = 3,
    val completedAtMs: Long = 0L
)

@Serializable
data class RuangImanMissionRecord(
    val dateIso: String,
    val pagesRead: Int,
    val targetPages: Int,
    val completedAtMs: Long,
    val isRecovery: Boolean = false,
    val note: String = "",
    val ayatRead: Int = DAILY_AYAT_TARGET
)

data class QuranBatchSegment(
    val surah: QuranSurahMeta,
    val startAyah: Int,
    val endAyah: Int
) {
    val verseCount: Int get() = (endAyah - startAyah + 1).coerceAtLeast(0)
}

data class QuranBatchPlan(
    val dayNumber: Int,
    val totalDays: Int,
    val startOffset: Int,
    val endOffsetExclusive: Int,
    val verseCount: Int,
    val segments: List<QuranBatchSegment>,
    val rangeLabel: String,
    val isFinalKhatamBatch: Boolean,
    val isAlreadyKhatam: Boolean,
    val remainingVersesAfterThis: Int,
    val remainingDaysAfterThis: Int,
    val progressPercent: Int
) {
    val startSurahNumber: Int get() = segments.firstOrNull()?.surah?.number ?: 1
    val startAyahNumber: Int get() = segments.firstOrNull()?.startAyah ?: 1
}

object QuranSequentialPlanner {
    fun clampOffset(offset: Int): Int = offset.coerceIn(0, QuranSurahCatalog.TOTAL_VERSES)

    fun surahAndAyahAtOffset(offset: Int): Pair<Int, Int> {
        val clamped = clampOffset(offset)
        if (clamped >= QuranSurahCatalog.TOTAL_VERSES) {
            val last = QuranSurahCatalog.surahs.last()
            return last.number to last.ayahCount
        }
        var cursor = clamped
        for (meta in QuranSurahCatalog.surahs) {
            if (cursor < meta.ayahCount) {
                return meta.number to (cursor + 1)
            }
            cursor -= meta.ayahCount
        }
        return 1 to 1
    }

    fun offsetFor(surah: Int, ayah: Int): Int {
        val safeSurah = surah.coerceIn(1, QuranSurahCatalog.TOTAL_SURAHS)
        var offset = 0
        for (meta in QuranSurahCatalog.surahs) {
            if (meta.number < safeSurah) {
                offset += meta.ayahCount
            } else {
                val safeAyah = ayah.coerceIn(1, meta.ayahCount)
                offset += (safeAyah - 1)
                break
            }
        }
        return offset.coerceIn(0, QuranSurahCatalog.TOTAL_VERSES)
    }

    fun planBatch(
        offset: Int,
        batchSize: Int = DAILY_AYAT_TARGET
    ): QuranBatchPlan {
        val safeBatch = batchSize.coerceAtLeast(1)
        val totalVerses = QuranSurahCatalog.TOTAL_VERSES
        val totalDays = (totalVerses + safeBatch - 1) / safeBatch
        val safeOffset = clampOffset(offset)

        if (safeOffset >= totalVerses) {
            return QuranBatchPlan(
                dayNumber = totalDays,
                totalDays = totalDays,
                startOffset = totalVerses,
                endOffsetExclusive = totalVerses,
                verseCount = 0,
                segments = emptyList(),
                rangeLabel = "Khatam Al-Qur'an (6.236 ayat)",
                isFinalKhatamBatch = false,
                isAlreadyKhatam = true,
                remainingVersesAfterThis = 0,
                remainingDaysAfterThis = 0,
                progressPercent = 100
            )
        }

        val endExclusive = (safeOffset + safeBatch).coerceAtMost(totalVerses)
        var remainingToTake = endExclusive - safeOffset
        var skip = safeOffset
        val segments = mutableListOf<QuranBatchSegment>()

        for (meta in QuranSurahCatalog.surahs) {
            if (skip >= meta.ayahCount) {
                skip -= meta.ayahCount
                continue
            }
            val startAyah = skip + 1
            val availableHere = meta.ayahCount - skip
            val takeHere = minOf(availableHere, remainingToTake)
            val endAyah = startAyah + takeHere - 1
            segments += QuranBatchSegment(
                surah = meta,
                startAyah = startAyah,
                endAyah = endAyah
            )
            skip = 0
            remainingToTake -= takeHere
            if (remainingToTake <= 0) break
        }

        val label = when {
            segments.isEmpty() -> "Al-Fatihah 1–7"
            segments.size == 1 -> {
                val seg = segments.first()
                if (seg.startAyah == seg.endAyah) {
                    "${seg.surah.latinName} ${seg.startAyah}"
                } else {
                    "${seg.surah.latinName} ${seg.startAyah}–${seg.endAyah}"
                }
            }
            segments.size == 2 -> {
                val first = segments.first()
                val second = segments.last()
                "${first.surah.latinName} ${first.startAyah}–${first.endAyah} • ${second.surah.latinName} ${second.startAyah}–${second.endAyah}"
            }
            else -> {
                val first = segments.first()
                val last = segments.last()
                "${first.surah.latinName} ${first.startAyah} – ${last.surah.latinName} ${last.endAyah} (${segments.size} surah)"
            }
        }

        val remainingAfter = (totalVerses - endExclusive).coerceAtLeast(0)
        val remainingDaysAfter = (remainingAfter + safeBatch - 1) / safeBatch
        val dayNumber = ((safeOffset / safeBatch) + 1).coerceIn(1, totalDays)
        val pct = ((safeOffset * 100f) / totalVerses.toFloat()).toInt().coerceIn(0, 99)

        return QuranBatchPlan(
            dayNumber = dayNumber,
            totalDays = totalDays,
            startOffset = safeOffset,
            endOffsetExclusive = endExclusive,
            verseCount = endExclusive - safeOffset,
            segments = segments,
            rangeLabel = label,
            isFinalKhatamBatch = endExclusive >= totalVerses,
            isAlreadyKhatam = false,
            remainingVersesAfterThis = remainingAfter,
            remainingDaysAfterThis = remainingDaysAfter,
            progressPercent = pct
        )
    }

    fun sliceVerses(
        ready: QuranDatasetState.Ready,
        plan: QuranBatchPlan
    ): List<QuranAyah> {
        if (plan.segments.isEmpty()) return emptyList()
        val result = ArrayList<QuranAyah>(plan.verseCount)
        for (segment in plan.segments) {
            val surahVerses = ready.versesBySurah[segment.surah.number].orEmpty()
            val fromIdx = (segment.startAyah - 1).coerceAtLeast(0)
            val toIdx = segment.endAyah.coerceAtMost(surahVerses.size)
            if (fromIdx < toIdx) {
                result.addAll(surahVerses.subList(fromIdx, toIdx))
            }
        }
        return result
    }
}

data class RuangImanStreakState(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val isFlameActive: Boolean = false,
    val isRecoveryAvailable: Boolean = false,
    val previousStreakBeforeBreak: Int = 0,
    val recoveryPagesCompleted: Int = 0,
    val recoveryTargetPages: Int = 3,
    val lastCompletedDate: String = "",
    val todayCompleted: Boolean = false,
    val todayPagesRead: Int = 0,
    val completedDates: Set<String> = emptySet(),
    val missionHistory: List<RuangImanMissionRecord> = emptyList(),
    val recoveryHistory: List<RecoveryRecord> = emptyList(),
    val lastSurahRead: Int = 1,
    val lastAyahRead: Int = 1,
    val lastOffsetInSurah: Int = 0,
    val sequentialVersesRead: Int = 0,
    val khatamCount: Int = 0,
    val lastKhatamDate: String = "",
    val todayAyatRead: Int = 0,
    val dailyAyatTarget: Int = DAILY_AYAT_TARGET
) {
    val isKhatamReached: Boolean
        get() = sequentialVersesRead >= QuranSurahCatalog.TOTAL_VERSES

    val remainingVersesToKhatam: Int
        get() = (QuranSurahCatalog.TOTAL_VERSES - sequentialVersesRead).coerceAtLeast(0)

    val remainingDaysToKhatam: Int
        get() = (remainingVersesToKhatam + dailyAyatTarget - 1) / dailyAyatTarget.coerceAtLeast(1)

    val khatamProgressFraction: Float
        get() = (sequentialVersesRead.toFloat() / QuranSurahCatalog.TOTAL_VERSES.toFloat()).coerceIn(0f, 1f)

    val currentBatchPlan: QuranBatchPlan
        get() = QuranSequentialPlanner.planBatch(sequentialVersesRead, dailyAyatTarget)
}

enum class IslamicLearningCategory(val label: String) {
    HADIS("Hadis"),
    QURAN_TADABBUR("Al-Qur'an"),
    AKIDAH("Akidah"),
    AKHLAK("Akhlak"),
    FIKIH("Fikih"),
    SEJARAH_ISLAM("Sejarah Islam"),
    KISAH_NABI("Kisah Para Nabi"),
    PENGETAHUAN_DASAR("Pengetahuan Dasar")
}

data class IslamicLearningTopic(
    val id: String,
    val category: IslamicLearningCategory,
    val title: String,
    val summary: String,
    val content: String,
    val reference: String,
    val sourceNote: String = "",
    val linkedSurah: Int = 0,
    val estimatedMinutes: Int = 3,
    val badgeHint: String = "",
    val artPaletteIndex: Int = 0
)

data class QuranSurahMeta(
    val number: Int,
    val arabicName: String,
    val latinName: String,
    val indonesianMeaning: String,
    val ayahCount: Int,
    val revelationType: String
)

data class QuranAyah(
    val surah: Int,
    val ayah: Int,
    val text: String
)

sealed class QuranDatasetState {
    data object Loading : QuranDatasetState()
    data class Ready(
        val versesBySurah: Map<Int, List<QuranAyah>>,
        val translationsBySurah: Map<Int, Map<Int, String>>,
        val totalVerses: Int,
        val sourceLabel: String,
        val sha256Short: String,
        val hasTranslation: Boolean,
        val copyrightNotice: String
    ) : QuranDatasetState()

    data class NotAvailable(val reason: String) : QuranDatasetState()
    data class IntegrityError(val reason: String) : QuranDatasetState()
}

object QuranSurahCatalog {
    const val TOTAL_SURAHS = 114
    const val TOTAL_VERSES = 6236

    val surahs: List<QuranSurahMeta> = listOf(
        QuranSurahMeta(1, "الفاتحة", "Al-Fatihah", "Pembukaan", 7, "Makkiyah"),
        QuranSurahMeta(2, "البقرة", "Al-Baqarah", "Sapi Betina", 286, "Madaniyah"),
        QuranSurahMeta(3, "آل عمران", "Ali 'Imran", "Keluarga Imran", 200, "Madaniyah"),
        QuranSurahMeta(4, "النساء", "An-Nisa'", "Wanita", 176, "Madaniyah"),
        QuranSurahMeta(5, "المائدة", "Al-Ma'idah", "Jamuan", 120, "Madaniyah"),
        QuranSurahMeta(6, "الأنعام", "Al-An'am", "Binatang Ternak", 165, "Makkiyah"),
        QuranSurahMeta(7, "الأعراف", "Al-A'raf", "Tempat Tertinggi", 206, "Makkiyah"),
        QuranSurahMeta(8, "الأنفال", "Al-Anfal", "Rampasan Perang", 75, "Madaniyah"),
        QuranSurahMeta(9, "التوبة", "At-Taubah", "Pengampunan", 129, "Madaniyah"),
        QuranSurahMeta(10, "يونس", "Yunus", "Nabi Yunus", 109, "Makkiyah"),
        QuranSurahMeta(11, "هود", "Hud", "Nabi Hud", 123, "Makkiyah"),
        QuranSurahMeta(12, "يوسف", "Yusuf", "Nabi Yusuf", 111, "Makkiyah"),
        QuranSurahMeta(13, "الرعد", "Ar-Ra'd", "Guruh", 43, "Madaniyah"),
        QuranSurahMeta(14, "ابراهيم", "Ibrahim", "Nabi Ibrahim", 52, "Makkiyah"),
        QuranSurahMeta(15, "الحجر", "Al-Hijr", "Al-Hijr", 99, "Makkiyah"),
        QuranSurahMeta(16, "النحل", "An-Nahl", "Lebah", 128, "Makkiyah"),
        QuranSurahMeta(17, "الإسراء", "Al-Isra'", "Perjalanan Malam", 111, "Makkiyah"),
        QuranSurahMeta(18, "الكهف", "Al-Kahf", "Gua", 110, "Makkiyah"),
        QuranSurahMeta(19, "مريم", "Maryam", "Maryam", 98, "Makkiyah"),
        QuranSurahMeta(20, "طه", "Taha", "Taha", 135, "Makkiyah"),
        QuranSurahMeta(21, "الأنبياء", "Al-Anbiya'", "Para Nabi", 112, "Makkiyah"),
        QuranSurahMeta(22, "الحج", "Al-Hajj", "Haji", 78, "Madaniyah"),
        QuranSurahMeta(23, "المؤمنون", "Al-Mu'minun", "Orang-Orang Beriman", 118, "Makkiyah"),
        QuranSurahMeta(24, "النور", "An-Nur", "Cahaya", 64, "Madaniyah"),
        QuranSurahMeta(25, "الفرقان", "Al-Furqan", "Pembeda", 77, "Makkiyah"),
        QuranSurahMeta(26, "الشعراء", "Asy-Syu'ara'", "Penyair", 227, "Makkiyah"),
        QuranSurahMeta(27, "النمل", "An-Naml", "Semut", 93, "Makkiyah"),
        QuranSurahMeta(28, "القصص", "Al-Qasas", "Kisah-Kisah", 88, "Makkiyah"),
        QuranSurahMeta(29, "العنكبوت", "Al-'Ankabut", "Laba-Laba", 69, "Makkiyah"),
        QuranSurahMeta(30, "الروم", "Ar-Rum", "Bangsa Romawi", 60, "Makkiyah"),
        QuranSurahMeta(31, "لقمان", "Luqman", "Luqman", 34, "Makkiyah"),
        QuranSurahMeta(32, "السجدة", "As-Sajdah", "Sujud", 30, "Makkiyah"),
        QuranSurahMeta(33, "الأحزاب", "Al-Ahzab", "Golongan Bersekutu", 73, "Madaniyah"),
        QuranSurahMeta(34, "سبإ", "Saba'", "Kaum Saba'", 54, "Makkiyah"),
        QuranSurahMeta(35, "فاطر", "Fatir", "Pencipta", 45, "Makkiyah"),
        QuranSurahMeta(36, "يس", "Yasin", "Yasin", 83, "Makkiyah"),
        QuranSurahMeta(37, "الصافات", "As-Saffat", "Barisan-Barisan", 182, "Makkiyah"),
        QuranSurahMeta(38, "ص", "Sad", "Sad", 88, "Makkiyah"),
        QuranSurahMeta(39, "الزمر", "Az-Zumar", "Rombongan", 75, "Makkiyah"),
        QuranSurahMeta(40, "غافر", "Gafir", "Yang Mengampuni", 85, "Makkiyah"),
        QuranSurahMeta(41, "فصلت", "Fussilat", "Yang Dijelaskan", 54, "Makkiyah"),
        QuranSurahMeta(42, "الشورى", "Asy-Syura", "Musyawarah", 53, "Makkiyah"),
        QuranSurahMeta(43, "الزخرف", "Az-Zukhruf", "Perhiasan", 89, "Makkiyah"),
        QuranSurahMeta(44, "الدخان", "Ad-Dukhan", "Kabut", 59, "Makkiyah"),
        QuranSurahMeta(45, "الجاثية", "Al-Jasiyah", "Yang Berlutut", 37, "Makkiyah"),
        QuranSurahMeta(46, "الأحقاف", "Al-Ahqaf", "Bukit Pasir", 35, "Makkiyah"),
        QuranSurahMeta(47, "محمد", "Muhammad", "Nabi Muhammad", 38, "Madaniyah"),
        QuranSurahMeta(48, "الفتح", "Al-Fath", "Kemenangan", 29, "Madaniyah"),
        QuranSurahMeta(49, "الحجرات", "Al-Hujurat", "Kamar-Kamar", 18, "Madaniyah"),
        QuranSurahMeta(50, "ق", "Qaf", "Qaf", 45, "Makkiyah"),
        QuranSurahMeta(51, "الذاريات", "Az-Zariyat", "Angin yang Menerbangkan", 60, "Makkiyah"),
        QuranSurahMeta(52, "الطور", "At-Tur", "Bukit Tur", 49, "Makkiyah"),
        QuranSurahMeta(53, "النجم", "An-Najm", "Bintang", 62, "Makkiyah"),
        QuranSurahMeta(54, "القمر", "Al-Qamar", "Bulan", 55, "Makkiyah"),
        QuranSurahMeta(55, "الرحمن", "Ar-Rahman", "Yang Maha Pemurah", 78, "Madaniyah"),
        QuranSurahMeta(56, "الواقعة", "Al-Waqi'ah", "Hari Kiamat", 96, "Makkiyah"),
        QuranSurahMeta(57, "الحديد", "Al-Hadid", "Besi", 29, "Madaniyah"),
        QuranSurahMeta(58, "المجادلة", "Al-Mujadalah", "Wanita yang Mengajukan Gugatan", 22, "Madaniyah"),
        QuranSurahMeta(59, "الحشر", "Al-Hasyr", "Pengusiran", 24, "Madaniyah"),
        QuranSurahMeta(60, "الممتحنة", "Al-Mumtahanah", "Wanita yang Diuji", 13, "Madaniyah"),
        QuranSurahMeta(61, "الصف", "As-Saff", "Barisan", 14, "Madaniyah"),
        QuranSurahMeta(62, "الجمعة", "Al-Jumu'ah", "Jumat", 11, "Madaniyah"),
        QuranSurahMeta(63, "المنافقون", "Al-Munafiqun", "Orang-Orang Munafik", 11, "Madaniyah"),
        QuranSurahMeta(64, "التغابن", "At-Tagabun", "Hari Dinampakkan Kesalahan", 18, "Madaniyah"),
        QuranSurahMeta(65, "الطلاق", "At-Talaq", "Talak", 12, "Madaniyah"),
        QuranSurahMeta(66, "التحريم", "At-Tahrim", "Mengharamkan", 12, "Madaniyah"),
        QuranSurahMeta(67, "الملك", "Al-Mulk", "Kerajaan", 30, "Makkiyah"),
        QuranSurahMeta(68, "القلم", "Al-Qalam", "Pena", 52, "Makkiyah"),
        QuranSurahMeta(69, "الحاقة", "Al-Haqqah", "Hari Kiamat", 52, "Makkiyah"),
        QuranSurahMeta(70, "المعارج", "Al-Ma'arij", "Tempat Naik", 44, "Makkiyah"),
        QuranSurahMeta(71, "نوح", "Nuh", "Nabi Nuh", 28, "Makkiyah"),
        QuranSurahMeta(72, "الجن", "Al-Jinn", "Jin", 28, "Makkiyah"),
        QuranSurahMeta(73, "المزمل", "Al-Muzzammil", "Orang yang Berselimut", 20, "Makkiyah"),
        QuranSurahMeta(74, "المدثر", "Al-Muddassir", "Orang yang Berkemul", 56, "Makkiyah"),
        QuranSurahMeta(75, "القيامة", "Al-Qiyamah", "Hari Kiamat", 40, "Makkiyah"),
        QuranSurahMeta(76, "الانسان", "Al-Insan", "Manusia", 31, "Madaniyah"),
        QuranSurahMeta(77, "المرسلات", "Al-Mursalat", "Malaikat yang Diutus", 50, "Makkiyah"),
        QuranSurahMeta(78, "النبإ", "An-Naba'", "Berita Besar", 40, "Makkiyah"),
        QuranSurahMeta(79, "النازعات", "An-Nazi'at", "Malaikat yang Mencabut", 46, "Makkiyah"),
        QuranSurahMeta(80, "عبس", "'Abasa", "Bermuka Masam", 42, "Makkiyah"),
        QuranSurahMeta(81, "التكوير", "At-Takwir", "Menggulung", 29, "Makkiyah"),
        QuranSurahMeta(82, "الإنفطار", "Al-Infitar", "Terbelah", 19, "Makkiyah"),
        QuranSurahMeta(83, "المطففين", "Al-Mutaffifin", "Orang yang Curang", 36, "Makkiyah"),
        QuranSurahMeta(84, "الإنشقاق", "Al-Insyiqaq", "Terbelah", 25, "Makkiyah"),
        QuranSurahMeta(85, "البروج", "Al-Buruj", "Gugusan Bintang", 22, "Makkiyah"),
        QuranSurahMeta(86, "الطارق", "At-Tariq", "Yang Datang di Malam Hari", 17, "Makkiyah"),
        QuranSurahMeta(87, "الأعلى", "Al-A'la", "Yang Paling Tinggi", 19, "Makkiyah"),
        QuranSurahMeta(88, "الغاشية", "Al-Gasyiyah", "Hari Pembalasan", 26, "Makkiyah"),
        QuranSurahMeta(89, "الفجر", "Al-Fajr", "Fajar", 30, "Makkiyah"),
        QuranSurahMeta(90, "البلد", "Al-Balad", "Negeri", 20, "Makkiyah"),
        QuranSurahMeta(91, "الشمس", "Asy-Syams", "Matahari", 15, "Makkiyah"),
        QuranSurahMeta(92, "الليل", "Al-Lail", "Malam", 21, "Makkiyah"),
        QuranSurahMeta(93, "الضحى", "Ad-Duha", "Waktu Duha", 11, "Makkiyah"),
        QuranSurahMeta(94, "الشرح", "Asy-Syarh", "Kelapangan", 8, "Makkiyah"),
        QuranSurahMeta(95, "التين", "At-Tin", "Buah Tin", 8, "Makkiyah"),
        QuranSurahMeta(96, "العلق", "Al-'Alaq", "Segumpal Darah", 19, "Makkiyah"),
        QuranSurahMeta(97, "القدر", "Al-Qadr", "Kemuliaan", 5, "Makkiyah"),
        QuranSurahMeta(98, "البينة", "Al-Bayyinah", "Pembuktian", 8, "Madaniyah"),
        QuranSurahMeta(99, "الزلزلة", "Az-Zalzalah", "Kegoncangan", 8, "Madaniyah"),
        QuranSurahMeta(100, "العاديات", "Al-'Adiyat", "Kuda Perang yang Berlari", 11, "Makkiyah"),
        QuranSurahMeta(101, "القارعة", "Al-Qari'ah", "Hari Kiamat", 11, "Makkiyah"),
        QuranSurahMeta(102, "التكاثر", "At-Takasur", "Bermegah-Megahan", 8, "Makkiyah"),
        QuranSurahMeta(103, "العصر", "Al-'Asr", "Masa", 3, "Makkiyah"),
        QuranSurahMeta(104, "الهمزة", "Al-Humazah", "Pengumpat", 9, "Makkiyah"),
        QuranSurahMeta(105, "الفيل", "Al-Fil", "Gajah", 5, "Makkiyah"),
        QuranSurahMeta(106, "قريش", "Quraisy", "Suku Quraisy", 4, "Makkiyah"),
        QuranSurahMeta(107, "الماعون", "Al-Ma'un", "Barang yang Berguna", 7, "Makkiyah"),
        QuranSurahMeta(108, "الكوثر", "Al-Kausar", "Nikmat yang Banyak", 3, "Makkiyah"),
        QuranSurahMeta(109, "الكافرون", "Al-Kafirun", "Orang-Orang Kafir", 6, "Makkiyah"),
        QuranSurahMeta(110, "النصر", "An-Nasr", "Pertolongan", 3, "Madaniyah"),
        QuranSurahMeta(111, "المسد", "Al-Masad", "Sabut", 5, "Makkiyah"),
        QuranSurahMeta(112, "الإخلاص", "Al-Ikhlas", "Kemurnian Keesaan Allah", 4, "Makkiyah"),
        QuranSurahMeta(113, "الفلق", "Al-Falaq", "Waktu Subuh", 5, "Makkiyah"),
        QuranSurahMeta(114, "الناس", "An-Nas", "Manusia", 6, "Makkiyah")
    )

    fun byNumber(number: Int): QuranSurahMeta =
        surahs.firstOrNull { it.number == number } ?: surahs.first()

    fun search(query: String): List<QuranSurahMeta> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return surahs
        val normalized = trimmed.replace("-", "").replace("'", "").replace(" ", "")
        return surahs.filter { meta ->
            val latinNorm = meta.latinName.lowercase().replace("-", "").replace("'", "").replace(" ", "")
            meta.number.toString() == trimmed ||
                meta.latinName.lowercase().contains(trimmed) ||
                latinNorm.contains(normalized) ||
                meta.indonesianMeaning.lowercase().contains(trimmed) ||
                meta.arabicName.contains(trimmed) ||
                meta.revelationType.lowercase().contains(trimmed)
        }
    }
}
