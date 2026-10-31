package com.flowtimer.app.restmusic

/**
 * Was die Rest-Karte (Phase 25) anzeigen kann. Bewusst schmaler als Bauplan
 * §8.3: `Selecting` entfaellt, weil die Auswahl synchron aus dem Cache kommt;
 * `AnalysisRunning` gehoert zur Rest-Karte und braucht den Analyse-Runner.
 */
sealed interface RestMusicUiState {
    data object Off : RestMusicUiState

    data object NoTracks : RestMusicUiState

    data class Playing(
        val title: String,
        val dropMs: Long,
        /** Berechneter Startpunkt in der Datei: drop − remaining − offset. */
        val startMs: Long,
    ) : RestMusicUiState

    /** Kein Drop passt in die Pause; [maxRestSec] ist die laengste noch passende. */
    data class NoFit(
        val title: String,
        val maxRestSec: Int,
    ) : RestMusicUiState

    /** Die Datei liess sich nicht abspielen; [title] ist der betroffene Song. */
    data class PlaybackFailed(val title: String) : RestMusicUiState
}
