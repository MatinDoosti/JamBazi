package com.example.game.sheryadetnare.audio

import kotlin.math.max

/**
 * منبع پخش آهنگ در حالت حدس آهنگ «شعر یادت نره».
 * Audio source for the Sher Yadet Nare song guessing game.
 */
enum class SongSourceType(
    val wireCode: String,
    val labelFa: String,
    val labelEn: String
) {
    LOCAL_DEVICE(
        wireCode = "local_device",
        labelFa = "حافظه گوشی (آفلاین)",
        labelEn = "Device Storage (Offline)"
    )
}

/**
 * ۴ حالت چالشی حدس آهنگ به‌همراه حالت ترکیبی.
 * 4 selectable challenge modes plus Mixed mode.
 */
enum class SongChallengeMode(
    val wireCode: String,
    val labelFa: String,
    val labelEn: String,
    val shortDescriptionFa: String,
    val shortDescriptionEn: String
) {
    GUESS_SINGER(
        wireCode = "guess_singer",
        labelFa = "حدس خواننده",
        labelEn = "Guess Singer",
        shortDescriptionFa = "تکه‌ای از آهنگ پخش می‌شود؛ خواننده را حدس بزنید!",
        shortDescriptionEn = "Listen to a 12s highlight and guess the artist!"
    ),
    GUESS_TITLE(
        wireCode = "guess_title",
        labelFa = "حدس نام آهنگ",
        labelEn = "Guess Song Title",
        shortDescriptionFa = "بخشی از ملودی یا آهنگ پخش می‌شود؛ نام اثر را بگویید!",
        shortDescriptionEn = "Listen to the clip and name the song!"
    ),
    INTRO_FIRST_LINE(
        wireCode = "intro_first_line",
        labelFa = "مقدمه بی‌کلام ← متن اول",
        labelEn = "Intro -> First Line",
        shortDescriptionFa = "فقط مقدمه پخش می‌شود و درست قبل از ورود خواننده متوقف می‌شود!",
        shortDescriptionEn = "Plays only the intro and pauses right before the singer enters!"
    ),
    PRE_CHORUS_HOOK(
        wireCode = "pre_chorus_hook",
        labelFa = "قبل از اوج ← حدس ادامه",
        labelEn = "Pre-Chorus -> Hook",
        shortDescriptionFa = "۸ تا ۱۰ ثانیه قبل از قسمت معروف پخش و درست قبل از اوج قطع می‌شود!",
        shortDescriptionEn = "Plays 9s leading up to the chorus and cuts right before the hook!"
    ),
    MIXED(
        wireCode = "mixed",
        labelFa = "ترکیبی",
        labelEn = "Mixed",
        shortDescriptionFa = "ترکیبی هیجان‌انگیز از تمام ۴ چالش در هر دور!",
        shortDescriptionEn = "A thrilling mix of all 4 challenge modes!"
    )
}

/**
 * شیوه پاسخ‌دهی در دورهای حدس آهنگ.
 */
enum class SongPlayStyle(
    val labelFa: String,
    val labelEn: String
) {
    MULTIPLE_CHOICE(
        labelFa = "۴گزینه‌ای",
        labelEn = "4-Option Quiz"
    ),
    PARTY_JUDGE(
        labelFa = "دورهمی و داوری میزبان",
        labelEn = "Party Buzz / Judge"
    )
}

/**
 * یک خط زمان‌بندی‌شده از فایل متن `.lrc`.
 */
data class LrcLyricLine(
    val timeMs: Long,
    val text: String
)

/**
 * نتیجه تحلیل فایل متن همگام `.lrc`.
 */
data class ParsedLrcLyrics(
    val lines: List<LrcLyricLine>,
    val firstLyricTimeMs: Long,
    val firstLyricText: String,
    val chorusStartTimeMs: Long?,
    val chorusLyricText: String?
)

/**
 * نتیجه تحلیل ساختار صوتی روی دستگاه (آفلاین).
 */
data class SongStructureAnalysis(
    val introEndMs: Long,
    val chorusStartMs: Long,
    val preChorusClipStartMs: Long,
    val durationMs: Long,
    val waveformPeaks: List<Float>,
    val usedLrcTiming: Boolean = false,
    val confidence: Float = 0.7f
) {
    companion object {
        const val WAVEFORM_BAR_COUNT = 48

        fun fallback(
            durationMs: Long,
            lrc: ParsedLrcLyrics? = null
        ): SongStructureAnalysis {
            val safeDuration = max(durationMs, 15_000L)
            val isShortPreview = safeDuration <= 40_000L
            val defaultIntroEnd = if (lrc != null && lrc.firstLyricTimeMs in 1_000L until safeDuration) {
                lrc.firstLyricTimeMs
            } else if (isShortPreview) {
                (safeDuration * 0.25f).toLong().coerceIn(4_000L, 12_000L)
            } else {
                (safeDuration * 0.14f).toLong().coerceIn(8_000L, 28_000L)
            }
            val defaultChorusStart = if (lrc?.chorusStartTimeMs != null && lrc.chorusStartTimeMs in 3_000L until safeDuration) {
                lrc.chorusStartTimeMs
            } else if (isShortPreview) {
                (safeDuration * 0.58f).toLong().coerceIn(defaultIntroEnd + 3_000L, safeDuration - 3_000L)
            } else {
                (safeDuration * 0.36f).toLong().coerceIn(22_000L, (safeDuration * 0.75f).toLong())
            }
            val preChorus = max(0L, defaultChorusStart - 10_000L)
            val peaks = List(WAVEFORM_BAR_COUNT) { idx ->
                val t = idx.toFloat() / (WAVEFORM_BAR_COUNT - 1).coerceAtLeast(1)
                val envelope = when {
                    t < 0.18f -> 0.28f + t * 1.4f
                    t < 0.45f -> 0.55f + 0.32f * kotlin.math.sin(idx * 0.9f).let { kotlin.math.abs(it) }
                    t < 0.75f -> 0.65f + 0.3f * kotlin.math.cos(idx * 0.7f).let { kotlin.math.abs(it) }
                    else -> 0.55f - (t - 0.75f) * 1.2f
                }
                envelope.coerceIn(0.14f, 0.96f)
            }
            return SongStructureAnalysis(
                introEndMs = defaultIntroEnd,
                chorusStartMs = defaultChorusStart,
                preChorusClipStartMs = preChorus,
                durationMs = safeDuration,
                waveformPeaks = peaks,
                usedLrcTiming = lrc != null,
                confidence = if (lrc != null) 0.9f else 0.42f
            )
        }
    }
}

/**
 * اطلاعات یک قطعه موسیقی محلی (آفلاین).
 */
data class SongTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sourceType: SongSourceType,
    val audioUriOrUrl: String,
    val albumArtUriOrUrl: String? = null,
    val artworkBytes: ByteArray? = null,
    val lrcUriString: String? = null,
    val parsedLrc: ParsedLrcLyrics? = null,
    val analysis: SongStructureAnalysis? = null,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SongTrackItem) return false
        val sameArtwork = when {
            artworkBytes === other.artworkBytes -> true
            artworkBytes == null || other.artworkBytes == null -> false
            else -> artworkBytes.contentEquals(other.artworkBytes)
        }
        return id == other.id &&
            title == other.title &&
            artist == other.artist &&
            durationMs == other.durationMs &&
            sourceType == other.sourceType &&
            audioUriOrUrl == other.audioUriOrUrl &&
            albumArtUriOrUrl == other.albumArtUriOrUrl &&
            sameArtwork &&
            lrcUriString == other.lrcUriString &&
            parsedLrc == other.parsedLrc &&
            analysis == other.analysis &&
            sizeBytes == other.sizeBytes &&
            lastModifiedMs == other.lastModifiedMs
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + artist.hashCode()
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + sourceType.hashCode()
        result = 31 * result + audioUriOrUrl.hashCode()
        result = 31 * result + (albumArtUriOrUrl?.hashCode() ?: 0)
        result = 31 * result + (artworkBytes?.contentHashCode() ?: 0)
        result = 31 * result + (lrcUriString?.hashCode() ?: 0)
        result = 31 * result + (parsedLrc?.hashCode() ?: 0)
        result = 31 * result + (analysis?.hashCode() ?: 0)
        result = 31 * result + sizeBytes.hashCode()
        result = 31 * result + lastModifiedMs.hashCode()
        return result
    }
}
