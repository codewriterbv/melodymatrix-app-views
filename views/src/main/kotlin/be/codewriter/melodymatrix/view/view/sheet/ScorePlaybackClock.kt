package be.codewriter.melodymatrix.view.view.sheet

import be.codewriter.melodymatrix.view.event.PlaybackPositionEvent
import be.codewriter.melodymatrix.view.event.ScoreTimePoint

/**
 * Works out where in a score (in quarter notes) the playback is at any wall-clock moment.
 *
 * For a loaded score with [PlaybackPositionEvent]s the song position is used, so the result
 * stays in sync when the user jumps to another part of the recording, pauses or changes the
 * tempo. Hosts that send no position events (and live captures) get the position from the
 * timing of the PLAY events or of the first captured note instead.
 *
 * Plain state, no JavaFX: call it from one thread (the FX thread in the views).
 */
class ScorePlaybackClock {

    /** True once a PLAY event of the current session has been seen. */
    var playbackSeen: Boolean = false
        private set

    /** Where the running playback is, `null` when the host sends no position events or after a reset. */
    var position: PlaybackPositionEvent? = null
        private set

    /** True while a score has been loaded with [loadScore]. */
    var hasScore: Boolean = false
        private set

    /** Wall-clock ms of the first note of the current session. */
    private var timelineStartMs: Long = 0L

    /** Latest end (wall-clock ms) of the PLAY events of the current session. */
    private var timelineEndMs: Long = 0L

    /** Milliseconds per quarter note when following the PLAY timeline. */
    var msPerQuarter: Double = 60_000.0 / SheetMusicAdapter.DEFAULT_BPM

    /** Song position (ms) of the first beat of the loaded score. */
    private var songOffsetMs: Long = 0L

    /** Milliseconds per quarter of the loaded score at the recording's own tempo. */
    private var songMsPerQuarter: Double = 60_000.0 / SheetMusicAdapter.DEFAULT_BPM

    /**
     * When the written onsets of a score derived from the notes were played, in ms since the first note
     * (see [ScoreTimePoint]); empty: one constant tempo. Replaces the constant tempo of [msPerQuarter] and
     * [songMsPerQuarter], which is up to tens of ms off from the real note times because of the quantization.
     */
    private var timeMap: List<ScoreTimePoint> = emptyList()

    /**
     * Same map for a score engraved from the PLAY events of the playback itself, in wall-clock ms since the
     * first note: used while no [loadScore] was done.
     */
    var playbackTimeMap: List<ScoreTimePoint> = emptyList()

    /** Onset (quarters) of the first and end of the last sounding note of the loaded score. */
    private var firstOnset: Double = 0.0
    private var lastEnd: Double = 0.0

    /** True when there is something to follow: a PLAY timeline or a playback position. */
    val following: Boolean
        get() = playbackSeen || position != null

    /**
     * A score was loaded: [firstOnset] and [lastEnd] (quarters) bound its sounding notes,
     * [bpm] is its tempo when known and [songOffsetMs] the song position of its first beat.
     */
    fun loadScore(
        firstOnset: Double,
        lastEnd: Double,
        bpm: Int?,
        songOffsetMs: Long,
        timeMap: List<ScoreTimePoint> = emptyList()
    ) {
        hasScore = true
        this.timeMap = timeMap
        this.firstOnset = firstOnset
        this.lastEnd = lastEnd
        bpm?.let { msPerQuarter = 60_000.0 / it.coerceAtLeast(1) }
        songMsPerQuarter = 60_000.0 / (bpm ?: SheetMusicAdapter.DEFAULT_BPM).coerceAtLeast(1)
        this.songOffsetMs = songOffsetMs
        if (playbackSeen) updateTempo()
    }

    /** Forget the loaded score (the timeline and position stay). */
    fun clearScore() {
        hasScore = false
        timeMap = emptyList()
    }

    /**
     * A PLAY event of [durationMs] at wall-clock [startMs]. The first one of a session
     * anchors the timeline.
     *
     * @return true when this was the first PLAY event of the session
     */
    fun onPlay(startMs: Long, durationMs: Long): Boolean {
        val first = !playbackSeen
        if (first) {
            playbackSeen = true
            timelineStartMs = startMs
        } else if (startMs < timelineStartMs) {
            timelineStartMs = startMs
        }
        timelineEndMs = maxOf(timelineEndMs, startMs + durationMs)
        if (hasScore) updateTempo()
        return first
    }

    /** Live capture: the session starts with the note played at wall-clock [startMs]. */
    fun startLive(startMs: Long) {
        timelineStartMs = startMs
    }

    /** Playback (re)started, paused or moved: from now on follow [event]. */
    fun onPosition(event: PlaybackPositionEvent) {
        position = event
    }

    /** Playback stopped: forget the session (a loaded score stays). */
    fun reset() {
        playbackSeen = false
        timelineStartMs = 0L
        timelineEndMs = 0L
        position = null
        playbackTimeMap = emptyList()
    }

    /** Position in the score, in quarter notes, at wall-clock time [nowMs]; never negative. */
    fun quartersAt(nowMs: Long): Double {
        val current = position
        if (hasScore && current != null) {
            return scoreQuarters(current, nowMs, songOffsetMs, songMsPerQuarter, timeMap).coerceAtLeast(0.0)
        }
        val elapsedMs = nowMs - timelineStartMs
        if (elapsedMs <= 0) return 0.0
        if (!hasScore && playbackTimeMap.isNotEmpty()) {
            return quartersAtMs(playbackTimeMap, elapsedMs.toDouble(), msPerQuarter).coerceAtLeast(0.0)
        }
        return (if (hasScore) firstOnset else 0.0) + elapsedMs / msPerQuarter
    }

    /** Derives ms per quarter from the PLAY timeline, so a changed playback tempo is respected. */
    private fun updateTempo() {
        val quarters = lastEnd - firstOnset
        val spanMs = timelineEndMs - timelineStartMs
        if (quarters > 0 && spanMs > 0) {
            msPerQuarter = spanMs / quarters
        }
    }

    companion object {
        /**
         * Position (quarters into the score) at wall-clock time [nowMs] of a playback at
         * [position], for a score whose first beat is at [songOffsetMs] in the recording and
         * whose quarter lasts [songMsPerQuarter] at the recording's own tempo.
         */
        fun scoreQuarters(
            position: PlaybackPositionEvent,
            nowMs: Long,
            songOffsetMs: Long,
            songMsPerQuarter: Double,
            timeMap: List<ScoreTimePoint> = emptyList()
        ): Double {
            val songMs = position.songPositionAt(nowMs) - songOffsetMs
            return if (timeMap.isEmpty()) songMs / songMsPerQuarter else quartersAtMs(timeMap, songMs, songMsPerQuarter)
        }

        /**
         * Position in quarters at [ms] since the first note, interpolated between the played onsets of
         * [timeMap] so every note is reached exactly when it sounds; before the first and after the last
         * onset the constant tempo [msPerQuarter] continues.
         */
        fun quartersAtMs(timeMap: List<ScoreTimePoint>, ms: Double, msPerQuarter: Double): Double {
            val first = timeMap.first()
            if (ms <= first.songMs) return first.quarters + (ms - first.songMs) / msPerQuarter
            val last = timeMap.last()
            if (ms >= last.songMs) return last.quarters + (ms - last.songMs) / msPerQuarter
            var low = 0
            var high = timeMap.lastIndex
            while (high - low > 1) {
                val mid = (low + high) ushr 1
                if (timeMap[mid].songMs <= ms) low = mid else high = mid
            }
            val a = timeMap[low]
            val b = timeMap[high]
            val span = b.songMs - a.songMs
            return if (span <= 0) b.quarters else a.quarters + (ms - a.songMs) / span * (b.quarters - a.quarters)
        }
    }
}
