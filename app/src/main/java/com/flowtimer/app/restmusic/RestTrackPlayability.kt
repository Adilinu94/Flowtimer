package com.flowtimer.app.restmusic

import com.flowtimer.app.entity.RestTrackEntity

/**
 * "Spielbar" heisst: die Analyse ist aktuell und es gibt mindestens einen
 * Drop. Die Bedingung stand bisher nur in [RestMusicOrchestrator.chooseTrack].
 * Die Rest-Karte braucht dieselbe Antwort, um "Fester Song" nur dann waehlbar
 * zu machen, wenn der Song auch wirklich spielen kann. Zwei Kopien derselben
 * Regel driften auseinander.
 */
internal fun RestTrackEntity.isPlayable(): Boolean =
    analysisVersion == RestTrackEntity.ANALYSIS_CURRENT &&
        DropTimes.parse(dropsMsCsv).isNotEmpty()
