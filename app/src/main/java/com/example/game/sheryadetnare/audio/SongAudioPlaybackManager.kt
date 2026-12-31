package com.example.game.sheryadetnare.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.net.toUri
import java.io.IOException
import java.net.MalformedURLException
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * مدیر پخش صوتی کاملاً آفلاین و غیرمسدودکننده برای فایل‌های موسیقی محلی انتخاب‌شده از طریق SAF:
 * - اجرای تمام عملیات `MediaPlayer` روی دیسپچر سریالی تک‌رشته‌ای `Dispatchers.IO.limitedParallelism(1)`.
 * - استفاده انحصاری از `prepareAsync()` + `OnPreparedListener` + `seekTo(SEEK_CLOSEST)`.
 * - همگام‌سازی کامل چرخه عمر `Job`های هم‌پوشان با قفل صریح و بدون بلعیدن `CancellationException` یا `Error`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SongAudioPlaybackManager(
    private val context: Context,
    private val onProgress: (positionMs: Long, durationMs: Long, isPlaying: Boolean) -> Unit,
    private val onCutoffReached: () -> Unit,
    private val onError: (messageFa: String) -> Unit,
    private val onBufferingChanged: (isBuffering: Boolean, messageFa: String) -> Unit = { _, _ -> }
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mediaDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val mediaScope = CoroutineScope(SupervisorJob() + mediaDispatcher)

    private val generation = AtomicLong(0L)
    private val isReleased = AtomicBoolean(false)
    private val jobLock = Any()

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var preparedSourceKey: String? = null

    @Volatile
    private var isPrepared: Boolean = false

    @Volatile
    private var activeCutoffMs: Long? = null

    @Volatile
    private var notifyCutoffEnabled: Boolean = false

    private var activePrepJob: Job? = null
    private var cutoffWatcherJob: Job? = null
    private var seekFallbackJob: Job? = null

    fun playClip(
        track: SongTrackItem,
        startMs: Long,
        cutoffMs: Long?,
        stopAtCutoff: Boolean = true
    ) {
        if (isReleased.get()) return
        val sourceKey = track.audioUriOrUrl.trim()
        if (sourceKey.startsWith("http://", ignoreCase = true) ||
            sourceKey.startsWith("https://", ignoreCase = true)
        ) {
            notifyBuffering(false, "")
            notifyError("پخش آنلاین پشتیبانی نمی‌شود. لطفاً فایل صوتی را از حافظه گوشی انتخاب کنید.")
            return
        }

        val gen = generation.incrementAndGet()
        cancelJobsLocked()

        val clampedStartMs = startMs.coerceAtLeast(0L)
        activeCutoffMs = cutoffMs
        notifyCutoffEnabled = stopAtCutoff && cutoffMs != null

        if (mediaPlayer != null && preparedSourceKey == sourceKey && isPrepared) {
            val job = mediaScope.launch {
                if (gen != generation.get()) return@launch
                val player = mediaPlayer
                if (player != null && preparedSourceKey == sourceKey && isPrepared) {
                    seekAndStartLocked(
                        player = player,
                        gen = gen,
                        targetMs = clampedStartMs,
                        freshlyPrepared = false
                    )
                    return@launch
                }
                prepareAndPlayLocked(sourceKey, gen, clampedStartMs)
            }
            synchronized(jobLock) { activePrepJob = job }
            return
        }

        notifyBuffering(true, "در حال آماده‌سازی آهنگ...")
        val job = mediaScope.launch {
            if (gen != generation.get()) return@launch
            prepareAndPlayLocked(sourceKey, gen, clampedStartMs)
        }
        synchronized(jobLock) { activePrepJob = job }
    }

    /**
     * ادامه پخش از لحظه توقف هوشمند (برای بررسی پاسخ در حالت مقدمه بی‌کلام و قبل از اوج).
     */
    fun continueFromPosition(positionMs: Long, track: SongTrackItem) {
        playClip(
            track = track,
            startMs = positionMs.coerceAtLeast(0L),
            cutoffMs = null,
            stopAtCutoff = false
        )
    }

    fun pause() {
        if (isReleased.get()) return
        val gen = generation.incrementAndGet()
        cancelJobsLocked()
        notifyBuffering(false, "")

        mediaScope.launch {
            val mp = mediaPlayer ?: return@launch
            if (!isPrepared) {
                if (gen == generation.get()) {
                    releaseCurrentLocked()
                }
                return@launch
            }
            try {
                if (mp.isPlaying) {
                    mp.pause()
                }
                val pos = safePositionMs(mp)
                val dur = safeDurationMs(mp)
                notifyProgress(pos, dur, false)
            } catch (_: IllegalStateException) {
                notifyProgress(0L, 1L, false)
            } catch (_: RuntimeException) {
                notifyProgress(0L, 1L, false)
            }
        }
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        generation.incrementAndGet()
        cancelJobsLocked()
        activeCutoffMs = null
        notifyCutoffEnabled = false
        mainHandler.removeCallbacksAndMessages(null)

        mediaScope.launch {
            releaseCurrentLocked()
        }.invokeOnCompletion {
            mediaScope.cancel()
        }
    }

    private fun cancelJobsLocked() {
        synchronized(jobLock) {
            activePrepJob?.cancel()
            cutoffWatcherJob?.cancel()
            seekFallbackJob?.cancel()
            activePrepJob = null
            cutoffWatcherJob = null
            seekFallbackJob = null
        }
    }

    private fun prepareAndPlayLocked(
        sourceKey: String,
        gen: Long,
        targetStartMs: Long
    ) {
        if (gen != generation.get()) return
        releaseCurrentLocked()
        if (gen != generation.get()) return

        val mp = createConfiguredPlayer(sourceKey, gen, targetStartMs)
        mediaPlayer = mp
        preparedSourceKey = sourceKey
        isPrepared = false

        try {
            mp.setDataSource(context, sourceKey.toUri())
            mp.prepareAsync()
        } catch (_: IOException) {
            handlePrepareFailure(gen)
        } catch (_: SecurityException) {
            handlePrepareFailure(gen)
        } catch (_: IllegalArgumentException) {
            handlePrepareFailure(gen)
        } catch (_: IllegalStateException) {
            handlePrepareFailure(gen)
        }
    }

    private fun handlePrepareFailure(gen: Long) {
        if (gen == generation.get()) {
            releaseCurrentLocked()
            notifyBuffering(false, "")
            notifyError("فایل صوتی قابل خواندن نیست.")
        }
    }

    private fun createConfiguredPlayer(
        sourceKey: String,
        gen: Long,
        targetStartMs: Long
    ): MediaPlayer {
        return MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { player ->
                mediaScope.launch {
                    if (gen != generation.get() || player !== mediaPlayer || preparedSourceKey != sourceKey) {
                        return@launch
                    }
                    isPrepared = true
                    seekAndStartLocked(
                        player = player,
                        gen = gen,
                        targetMs = targetStartMs,
                        freshlyPrepared = true
                    )
                }
            }
            setOnCompletionListener { player ->
                mediaScope.launch {
                    if (gen != generation.get() || player !== mediaPlayer) return@launch
                    synchronized(jobLock) {
                        cutoffWatcherJob?.cancel()
                        cutoffWatcherJob = null
                    }
                    val dur = safeDurationMs(player)
                    notifyBuffering(false, "")
                    notifyProgress(dur, dur, false)
                    if (notifyCutoffEnabled) {
                        notifyCutoffEnabled = false
                        notifyCutoffReached()
                    }
                }
            }
            setOnErrorListener { player, _, _ ->
                mediaScope.launch {
                    if (gen != generation.get() || player !== mediaPlayer) return@launch
                    synchronized(jobLock) {
                        cutoffWatcherJob?.cancel()
                        seekFallbackJob?.cancel()
                        cutoffWatcherJob = null
                        seekFallbackJob = null
                    }
                    releaseCurrentLocked()
                    notifyBuffering(false, "")
                    notifyError("پخش این فایل صوتی با خطا مواجه شد.")
                }
                true
            }
        }
    }

    private fun seekAndStartLocked(
        player: MediaPlayer,
        gen: Long,
        targetMs: Long,
        freshlyPrepared: Boolean
    ) {
        if (gen != generation.get() || player !== mediaPlayer) return
        val dur = safeDurationMs(player)
        val safePos = targetMs.coerceIn(0L, (dur - 250L).coerceAtLeast(0L))
        val startInvoked = AtomicBoolean(false)

        val invokeStartOnce: () -> Unit = {
            mediaScope.launch {
                if (gen != generation.get() || player !== mediaPlayer) return@launch
                if (!startInvoked.compareAndSet(false, true)) return@launch
                synchronized(jobLock) {
                    seekFallbackJob?.cancel()
                    seekFallbackJob = null
                }
                try {
                    player.start()
                    val startWallMs = SystemClock.elapsedRealtime()
                    notifyBuffering(false, "")
                    notifyProgress(safePos, dur, true)
                    startCutoffWatcher(
                        player = player,
                        gen = gen,
                        expectedStartMs = safePos,
                        durationMs = dur,
                        startWallMs = startWallMs
                    )
                } catch (_: IllegalStateException) {
                    notifyBuffering(false, "")
                    notifyError("خطا در شروع پخش صدا.")
                } catch (_: RuntimeException) {
                    notifyBuffering(false, "")
                    notifyError("خطا در شروع پخش صدا.")
                }
            }
        }

        if (freshlyPrepared && safePos <= 50L) {
            invokeStartOnce()
            return
        }

        player.setOnSeekCompleteListener { seekPlayer ->
            if (gen == generation.get() && seekPlayer === player) {
                invokeStartOnce()
            }
        }

        try {
            seekCompat(player, safePos)
            val fallbackJob = mediaScope.launch {
                delay(SEEK_COMPLETE_FALLBACK_MS)
                if (gen == generation.get() && player === mediaPlayer && !startInvoked.get()) {
                    invokeStartOnce()
                }
            }
            synchronized(jobLock) {
                seekFallbackJob?.cancel()
                seekFallbackJob = fallbackJob
            }
        } catch (_: IllegalStateException) {
            invokeStartOnce()
        } catch (_: RuntimeException) {
            invokeStartOnce()
        }
    }

    private fun startCutoffWatcher(
        player: MediaPlayer,
        gen: Long,
        expectedStartMs: Long,
        durationMs: Long,
        startWallMs: Long
    ) {
        val watcher = mediaScope.launch {
            var settledNearStart = expectedStartMs <= 500L
            while (isActive && gen == generation.get() && player === mediaPlayer && isPrepared) {
                val playing = try {
                    player.isPlaying
                } catch (_: IllegalStateException) {
                    false
                } catch (_: RuntimeException) {
                    false
                }
                val pos = safePositionMs(player)
                val dur = safeDurationMs(player).coerceAtLeast(durationMs)
                val elapsedWall = SystemClock.elapsedRealtime() - startWallMs

                if (!settledNearStart && (pos >= expectedStartMs - 1_500L || elapsedWall >= 250L)) {
                    settledNearStart = true
                }

                notifyProgress(pos, dur, playing)

                val cutoff = activeCutoffMs
                if (playing && notifyCutoffEnabled && cutoff != null && settledNearStart && pos >= cutoff) {
                    try {
                        player.pause()
                    } catch (_: IllegalStateException) {
                    } catch (_: RuntimeException) {
                    }
                    notifyCutoffEnabled = false
                    notifyProgress(cutoff, dur, false)
                    notifyCutoffReached()
                    return@launch
                }

                if (!playing && elapsedWall >= 350L) {
                    return@launch
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
        synchronized(jobLock) {
            cutoffWatcherJob?.cancel()
            cutoffWatcherJob = watcher
        }
    }

    private fun releaseCurrentLocked() {
        isPrepared = false
        preparedSourceKey = null
        val old = mediaPlayer
        mediaPlayer = null
        if (old != null) {
            try {
                old.setOnPreparedListener(null)
                old.setOnSeekCompleteListener(null)
                old.setOnCompletionListener(null)
                old.setOnErrorListener(null)
            } catch (_: IllegalStateException) {
            } catch (_: RuntimeException) {
            }
            try {
                old.stop()
            } catch (_: IllegalStateException) {
            } catch (_: RuntimeException) {
            }
            try {
                old.reset()
            } catch (_: IllegalStateException) {
            } catch (_: RuntimeException) {
            }
            try {
                old.release()
            } catch (_: IllegalStateException) {
            } catch (_: RuntimeException) {
            }
        }
    }

    private fun seekCompat(player: MediaPlayer, targetMs: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            player.seekTo(targetMs, MediaPlayer.SEEK_CLOSEST)
        } else {
            player.seekTo(targetMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        }
    }

    private fun safePositionMs(player: MediaPlayer): Long = try {
        player.currentPosition.toLong().coerceAtLeast(0L)
    } catch (_: IllegalStateException) {
        0L
    } catch (_: RuntimeException) {
        0L
    }

    private fun safeDurationMs(player: MediaPlayer): Long = try {
        player.duration.toLong().coerceAtLeast(1L)
    } catch (_: IllegalStateException) {
        1L
    } catch (_: RuntimeException) {
        1L
    }

    private fun notifyProgress(positionMs: Long, durationMs: Long, isPlaying: Boolean) {
        if (isReleased.get()) return
        mainHandler.post { if (!isReleased.get()) onProgress(positionMs, durationMs, isPlaying) }
    }

    private fun notifyCutoffReached() {
        if (isReleased.get()) return
        mainHandler.post { if (!isReleased.get()) onCutoffReached() }
    }

    private fun notifyError(messageFa: String) {
        if (isReleased.get()) return
        mainHandler.post { if (!isReleased.get()) onError(messageFa) }
    }

    private fun notifyBuffering(isBuffering: Boolean, messageFa: String) {
        if (isReleased.get()) return
        mainHandler.post { if (!isReleased.get()) onBufferingChanged(isBuffering, messageFa) }
    }

    companion object {
        private const val PROGRESS_POLL_INTERVAL_MS = 150L
        private const val SEEK_COMPLETE_FALLBACK_MS = 650L

        /**
         * فقط آدرس‌های رمزنگاری‌شده HTTPS مجاز هستند؛ `http://` و طرح‌های خطرناک مسدود می‌شوند.
         */
        internal fun isAllowedDownloadUrl(url: String): Boolean {
            return try {
                val parsed = URL(url.trim())
                val protocol = parsed.protocol.lowercase(Locale.US)
                protocol == "https" && !parsed.host.isNullOrBlank()
            } catch (_: MalformedURLException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        }
    }
}
