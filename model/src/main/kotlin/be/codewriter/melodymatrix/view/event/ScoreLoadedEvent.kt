package be.codewriter.melodymatrix.view.event

import com.sheetmusic4j.core.model.Score

/**
 * Signals that a full [Score] has been loaded (for example after opening a MIDI, `.mmxr`
 * or MusicXML file) and is ready to be rendered by notation-oriented viewers such as
 * [be.codewriter.melodymatrix.view.view.sheetmusic.SheetMusicView].
 *
 * @property score The sheetmusic4j score to display
 * @property recordingName Optional display name of the source recording, used for logs/UX
 * @property bpm Optional source bpm associated with the score (falls back to viewer default when null)
 * @property songOffsetMs Position in the recording (ms from its first event, see
 *                        [PlaybackPositionEvent.songPositionMs]) of the first beat of the score:
 *                        0 for a written score, the first note for a score derived from the notes
 * @property timeMap For a score derived from the notes: when each written position was actually played,
 *                   in ms since the first note (see [ScoreTimePoint]); empty for a written score, which is
 *                   followed at the constant tempo [bpm]
 * @see MmxEventType.SCORE_LOADED
 */
class ScoreLoadedEvent(
    val score: Score,
    val recordingName: String? = null,
    val bpm: Int? = null,
    val songOffsetMs: Long = 0L,
    val timeMap: List<ScoreTimePoint> = emptyList(),
    override val timestamp: Long = System.currentTimeMillis()
) : MmxEvent {
    override val type: MmxEventType = MmxEventType.SCORE_LOADED
}
