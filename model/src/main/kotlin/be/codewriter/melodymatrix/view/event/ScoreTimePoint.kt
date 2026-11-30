package be.codewriter.melodymatrix.view.event

/**
 * One known moment of a score that was engraved from a performance: the note that was played
 * [songMs] milliseconds after the first note sits at [quarters] (quarter notes from the start of
 * the score).
 *
 * Engraving snaps the notes to a grid (sixteenths), so the written position of a note can differ
 * up to tens of milliseconds from the moment it sounded. A list of these points, sorted by both
 * values, lets a cursor interpolate between the real note times instead of assuming one fixed
 * tempo, so it reaches every note exactly when it sounds.
 */
data class ScoreTimePoint(val songMs: Double, val quarters: Double)
