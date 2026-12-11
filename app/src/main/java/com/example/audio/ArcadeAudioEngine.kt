package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

enum class MusicTrack {
    NONE,
    MENU,
    GAMEPLAY,
}

interface AudioController {
    fun updateAudioConfig(musicVolume: Float, sfxVolume: Float, isMuted: Boolean)
    fun setMusicTrack(track: MusicTrack, paused: Boolean = false)
    fun playFlap()
    fun playScore()
    fun playCrash()
    fun playGameOver()
    fun playClick()
    fun playCountdownTick(isGo: Boolean)
    fun playSkinUnlock()
    fun pauseAll()
    fun resumeMusicIfNeeded()
    fun release()
}

class ArcadeAudioEngine(context: Context) : AudioController {

    private val appContext = context.applicationContext

    @Volatile
    private var musicVolume: Float = 0.7f

    @Volatile
    private var sfxVolume: Float = 0.85f

    @Volatile
    private var isMuted: Boolean = false

    private val currentTrack = AtomicReference(MusicTrack.NONE)
    private val isMusicPaused = AtomicBoolean(false)
    private val isAppPaused = AtomicBoolean(false)
    private val isReleased = AtomicBoolean(false)

    private val menuPcm: ShortArray by lazy { ChiptuneSynthesizer.generateMenuMusicPcm() }
    private val gameplayPcm: ShortArray by lazy { ChiptuneSynthesizer.generateGameplayMusicPcm() }

    private var soundPool: SoundPool? = null
    private var flapSoundId: Int = 0
    private var scoreSoundId: Int = 0
    private var crashSoundId: Int = 0
    private var gameOverSoundId: Int = 0
    private var clickSoundId: Int = 0
    private var tickSoundId: Int = 0
    private var goSoundId: Int = 0
    private var skinUnlockSoundId: Int = 0

    @Volatile
    private var lastFlapStreamId: Int = 0

    @Volatile
    private var lastFlapTimeMs: Long = 0L

    private var musicThread: Thread? = null

    init {
        initSoundPool()
        startMusicLoopThread()
    }

    private fun initSoundPool() {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build()
            soundPool = pool

            fun loadSfx(name: String, bytes: ByteArray): Int {
                val file = File(appContext.cacheDir, "skyhopper_$name.wav")
                file.writeBytes(bytes)
                return pool.load(file.absolutePath, 1)
            }

            flapSoundId = loadSfx("flap", ChiptuneSynthesizer.generateFlapWav())
            scoreSoundId = loadSfx("score", ChiptuneSynthesizer.generateScoreWav())
            crashSoundId = loadSfx("crash", ChiptuneSynthesizer.generateCrashWav())
            gameOverSoundId = loadSfx("gameover", ChiptuneSynthesizer.generateGameOverWav())
            clickSoundId = loadSfx("click", ChiptuneSynthesizer.generateClickWav())
            tickSoundId = loadSfx("tick", ChiptuneSynthesizer.generateCountdownTickWav(isGo = false))
            goSoundId = loadSfx("go", ChiptuneSynthesizer.generateCountdownTickWav(isGo = true))
            skinUnlockSoundId = loadSfx("skin_unlock", ChiptuneSynthesizer.generateSkinUnlockWav())
        }
    }

    private fun startMusicLoopThread() {
        musicThread = thread(start = true, isDaemon = true, name = "SkyHopperMusic") {
            val minBufBytes = AudioTrack.getMinBufferSize(
                ChiptuneSynthesizer.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(ChiptuneSynthesizer.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBufBytes * 2)
                    .build()
            }.getOrNull() ?: return@thread

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track.release() }
                return@thread
            }

            val chunkSize = 1024
            val scaledChunk = ShortArray(chunkSize)
            var activeMode = MusicTrack.NONE
            var cursor = 0
            var playing = false

            try {
                while (!isReleased.get()) {
                    val desiredTrack = currentTrack.get()
                    val shouldPause = isMusicPaused.get() || isAppPaused.get() || desiredTrack == MusicTrack.NONE

                    if (shouldPause) {
                        if (playing) {
                            track.pause()
                            track.flush()
                            playing = false
                        }
                        if (desiredTrack != activeMode) {
                            activeMode = desiredTrack
                            cursor = 0
                        }
                        Thread.sleep(40)
                        continue
                    }

                    if (desiredTrack != activeMode) {
                        activeMode = desiredTrack
                        cursor = 0
                        if (playing) {
                            track.pause()
                            track.flush()
                            playing = false
                        }
                    }

                    if (!playing) {
                        track.play()
                        playing = true
                    }

                    val source = when (activeMode) {
                        MusicTrack.MENU -> menuPcm
                        MusicTrack.GAMEPLAY -> gameplayPcm
                        MusicTrack.NONE -> null
                    } ?: continue

                    val gain = if (isMuted) 0f else musicVolume
                    for (i in 0 until chunkSize) {
                        val s = source[cursor]
                        scaledChunk[i] = (s * gain).toInt().toShort()
                        cursor++
                        if (cursor >= source.size) {
                            cursor = 0
                        }
                    }
                    track.write(scaledChunk, 0, chunkSize)
                }
            } catch (_: InterruptedException) {
                // Clean exit
            } catch (_: Throwable) {
                // Prevent background audio failures from crashing game
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
            }
        }
    }

    override fun updateAudioConfig(musicVolume: Float, sfxVolume: Float, isMuted: Boolean) {
        this.musicVolume = musicVolume.coerceIn(0f, 1f)
        this.sfxVolume = sfxVolume.coerceIn(0f, 1f)
        this.isMuted = isMuted
    }

    override fun setMusicTrack(track: MusicTrack, paused: Boolean) {
        currentTrack.set(track)
        isMusicPaused.set(paused)
    }

    private fun effectiveSfxGain(): Float = if (isMuted) 0f else sfxVolume

    private fun playSimpleSfx(soundId: Int, priority: Int = 1) {
        val gain = effectiveSfxGain()
        if (gain <= 0.001f || soundId == 0) return
        runCatching {
            soundPool?.play(soundId, gain, gain, priority, 0, 1.0f)
        }
    }

    override fun playFlap() {
        val gain = effectiveSfxGain()
        if (gain <= 0.001f || flapSoundId == 0) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastFlapTimeMs < 75L) return
        lastFlapTimeMs = now
        runCatching {
            val pool = soundPool ?: return
            if (lastFlapStreamId != 0) {
                pool.stop(lastFlapStreamId)
            }
            lastFlapStreamId = pool.play(flapSoundId, gain, gain, 2, 0, 1.0f)
        }
    }

    override fun playScore() = playSimpleSfx(scoreSoundId, priority = 2)

    override fun playCrash() = playSimpleSfx(crashSoundId, priority = 3)

    override fun playGameOver() = playSimpleSfx(gameOverSoundId, priority = 3)

    override fun playClick() = playSimpleSfx(clickSoundId, priority = 1)

    override fun playCountdownTick(isGo: Boolean) {
        playSimpleSfx(if (isGo) goSoundId else tickSoundId, priority = 2)
    }

    override fun playSkinUnlock() = playSimpleSfx(skinUnlockSoundId, priority = 3)

    override fun pauseAll() {
        isAppPaused.set(true)
    }

    override fun resumeMusicIfNeeded() {
        isAppPaused.set(false)
    }

    override fun release() {
        if (isReleased.compareAndSet(false, true)) {
            musicThread?.interrupt()
            runCatching { soundPool?.release() }
            soundPool = null
        }
    }
}
