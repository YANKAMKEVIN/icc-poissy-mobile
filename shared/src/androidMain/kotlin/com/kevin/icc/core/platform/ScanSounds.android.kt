package com.kevin.icc.core.platform

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * System tones, no audio file: one short beep when recorded, a double beep for a warning and a
 * low "nack" when refused. Played on the notification stream, so the phone's silent mode wins.
 */
private class AndroidScanSounds : ScanSounds {
    private val tones: ToneGenerator? by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()
    }

    private fun play(tone: Int, durationMs: Int) {
        runCatching { tones?.startTone(tone, durationMs) }
    }

    override fun recorded() = play(ToneGenerator.TONE_PROP_BEEP, 150)
    override fun warning() = play(ToneGenerator.TONE_PROP_BEEP2, 300)
    override fun refused() = play(ToneGenerator.TONE_PROP_NACK, 400)
}

actual fun createScanSounds(): ScanSounds = AndroidScanSounds()
