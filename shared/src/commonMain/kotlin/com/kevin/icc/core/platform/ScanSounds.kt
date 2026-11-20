package com.kevin.icc.core.platform

/**
 * Short, distinct sounds for check-in results, so the usher hears the outcome in a noisy hall
 * without looking at the screen.
 */
interface ScanSounds {
    /** The presence was recorded. */
    fun recorded()
    /** Nothing new was recorded: already present, or kept offline for later. */
    fun warning()
    /** The badge was refused. */
    fun refused()

    companion object {
        /** No sound at all (tests, previews). */
        val Silent: ScanSounds = object : ScanSounds {
            override fun recorded() = Unit
            override fun warning() = Unit
            override fun refused() = Unit
        }
    }
}

/** Plays [sounds] only while [enabled] says so (the "Son au pointage" switch of the profile). */
class SwitchableScanSounds(
    private val sounds: ScanSounds,
    private val enabled: () -> Boolean
) : ScanSounds {
    override fun recorded() { if (enabled()) sounds.recorded() }
    override fun warning() { if (enabled()) sounds.warning() }
    override fun refused() { if (enabled()) sounds.refused() }
}

expect fun createScanSounds(): ScanSounds
