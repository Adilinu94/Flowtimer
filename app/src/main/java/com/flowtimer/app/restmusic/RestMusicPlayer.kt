package com.flowtimer.app.restmusic

import java.io.File
import kotlinx.coroutines.flow.Flow

/**
 * Was der Orchestrator von der Wiedergabe braucht — ohne ExoPlayer- oder
 * Android-Audio-Typen, damit die Ausrichtung gegen einen Fake belegbar bleibt (N6).
 *
 * Alle Methoden duerfen von jedem Thread kommen; die Implementierung stellt die
 * Thread-Bindung selbst her.
 */
interface RestMusicPlayer {
    /** Unterbrechungen von aussen. Der Orchestrator entscheidet, ob neu ausgerichtet wird. */
    val interruptions: Flow<PlayerInterruption>

    val currentTrackId: Long?
    val isPlaying: Boolean
    val positionMs: Long

    /** Setzt das Medium und bereitet es vor (ohne zu starten), inklusive Lautheits-Gain. */
    fun load(trackId: Long, file: File, gain: Float)

    fun seekTo(positionMs: Long)
    fun play()
    fun pause()
    fun stop()
    fun release()
}

/**
 * Warum die Wiedergabe unterbrochen wurde. Der Player pausiert in jedem Fall und
 * startet nie von selbst wieder — sonst wuerde der naechste Timer-Tick einen
 * Fokusverlust oder abgezogene Kopfhoerer ueberschreiben.
 */
enum class PlayerInterruption {
    /** Transienter Fokusverlust (Ansage, Anruf); die Rueckgabe kommt als [FocusRegained]. */
    FocusLostTransient,

    /** Fokus endgueltig weg — ohne neue Nutzeraktion wird nicht weitergespielt. */
    FocusLostPermanent,

    /** Fokus zurueck nach transientem Verlust. */
    FocusRegained,

    /** Kopfhoerer abgezogen — bleibt pausiert, kein Auto-Resume. */
    HeadphonesUnplugged,

    /** Datei fehlt, ist beschaedigt oder der Dekoder scheitert — bleibt pausiert. */
    PlaybackFailed,
}
