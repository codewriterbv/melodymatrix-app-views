package be.codewriter.melodymatrix.view.view.piano.keyboard

import be.codewriter.melodymatrix.view.definition.MidiEvent
import be.codewriter.melodymatrix.view.definition.Note
import be.codewriter.melodymatrix.view.event.MidiDataEvent
import be.codewriter.melodymatrix.view.event.NoteEventListener
import be.codewriter.melodymatrix.view.view.piano.data.PianoConfiguration
import javafx.geometry.Point2D
import javafx.geometry.Rectangle2D
import javafx.scene.Node
import javafx.scene.input.MouseButton
import javafx.scene.input.MouseEvent
import javafx.scene.layout.Pane

/**
 * JavaFX pane that renders a piano keyboard for a configurable range of notes.
 *
 * Key dimensions are calculated from the supplied [width] and [height] so the keyboard
 * always fills exactly the requested area. Two constructors are provided:
 *
 * - `KeyboardView(config, width, height)` — renders all 88 standard piano keys.
 * - `KeyboardView(config, width, height, startNote, endNote)` — renders only the keys
 *   between [startNote] and [endNote] (inclusive), scaled to fill the same area.
 *
 * White keys are placed consecutively; black keys are overlaid at the correct horizontal
 * offset. Each key is stored in a map so it can be updated when a MIDI event arrives.
 *
 * @param config Observable configuration for key colours and note-name visibility
 * @see Key
 * @see KeyWhite
 * @see KeyBlack
 * @see KeyDimensions
 */
class KeyboardView private constructor(
    config: PianoConfiguration,
    notes: List<Note>,
    private val dims: KeyDimensions
) : Pane() {

    private val keys: MutableMap<Note, Key> = mutableMapOf()

    /**
     * Optional listener that receives note events when the user clicks a key with the mouse.
     *
     * Assign this from the host view to route key-click interactions to the engine without creating
     * a compile-time dependency on engine types inside the viewer module.
     *
     * The property can be set or cleared at any time.
     */
    var noteEventListener: NoteEventListener = NoteEventListener { _, _ -> }

    /**
     * Creates a keyboard displaying all 88 standard piano keys scaled to [width] × [height].
     *
     * @param config Observable configuration for key colours and note-name visibility
     * @param width  Total pixel width of the keyboard
     * @param height Total pixel height of the keyboard (white key height)
     */
    constructor(config: PianoConfiguration, width: Double, height: Double) :
            this(config, Note.pianoKeys(), buildDims(width, height, Note.pianoKeys()))

    /**
     * Creates a keyboard displaying only the keys from [startNote] to [endNote] (inclusive),
     * scaled to fill [width] × [height].
     *
     * @param config    Observable configuration for key colours and note-name visibility
     * @param width     Total pixel width of the keyboard
     * @param height    Total pixel height of the keyboard (white key height)
     * @param startNote First note to display (lowest pitch)
     * @param endNote   Last note to display (highest pitch)
     */
    constructor(config: PianoConfiguration, width: Double, height: Double, startNote: Note, endNote: Note) :
            this(
                config,
                notesInRange(startNote, endNote),
                buildDims(width, height, notesInRange(startNote, endNote))
            )

    init {
        var counterWhiteKeys = 0
        var previousWhiteKeyX = 0.0

        // Collect white and black keys separately so black keys can be added last,
        // ensuring they are always rendered on top and receive mouse events first.
        val blackKeyNodes = mutableListOf<Pair<KeyBlack, Double>>()

        notes.forEach { note ->
            if (note.mainNote.isSharp) {
                val x = previousWhiteKeyX + dims.whiteKeyWidth - (dims.blackKeyWidth / 2)
                val key = KeyBlack(config, note, x, dims)
                keys[note] = key
                blackKeyNodes.add(key to x)
            } else {
                val x = counterWhiteKeys * dims.whiteKeyWidth
                val key = KeyWhite(config, note, x, dims, first = note == notes.first(), last = note == notes.last())
                keys[note] = key
                addUINode(key, x)
                counterWhiteKeys++
                previousWhiteKeyX = x
            }
        }

        // Add black keys after all white keys so they sit on top in z-order.
        blackKeyNodes.forEach { (key, x) -> addUINode(key, x) }

        // The mouse is handled here and not per key: while the button is held down, JavaFX sends all events to the
        // node where it was pressed, and sliding over the keys has to play each of them.
        addEventHandler(MouseEvent.MOUSE_PRESSED) { slideTo(it) }
        addEventHandler(MouseEvent.MOUSE_DRAGGED) { slideTo(it) }
        addEventHandler(MouseEvent.MOUSE_RELEASED) { press(null) }
    }

    /** The key held down with the mouse. */
    private var mouseKey: Key? = null

    private fun slideTo(event: MouseEvent) {
        if (event.button != MouseButton.PRIMARY) return
        press(generateSequence(event.pickResult.intersectedNode) { it.parent }
            .filterIsInstance<Key>()
            // not a key of another keyboard the pointer was dragged to
            .firstOrNull { keys[it.note()] === it })
    }

    /** Releases the key held with the mouse, if it is another one than [key], and presses [key]. */
    private fun press(key: Key?) {
        if (key === mouseKey) return
        mouseKey?.let {
            it.update(false)
            noteEventListener.onNote(it.note(), false)
        }
        mouseKey = key
        key?.let {
            it.update(true)
            noteEventListener.onNote(it.note(), true)
        }
    }

    /**
     * Adds a key node to the [StackPane] at a fixed horizontal translation.
     *
     * @param key The key node to add
     * @param x   The desired X translation in pixels
     */
    private fun addUINode(key: Node, x: Double) {
        key.translateX = x
        children.add(key)
    }

    /**
     * Updates the visual state of the key corresponding to the event's note.
     *
     * @param midiDataEvent The MIDI event containing the note and on/off state
     */
    fun playNote(midiDataEvent: MidiDataEvent) {
        val key = keys[midiDataEvent.note] ?: return
        key.update(midiDataEvent.event == MidiEvent.NOTE_ON)
    }

    /**
     * Returns the on-screen X/Y origin for visual effects triggered by pressing [note].
     *
     * The origin is centred horizontally on the key and positioned at the top of the keyboard.
     *
     * @param note The note whose effect origin is requested
     * @return A [Point2D] representing the effect spawn point, or null if the note has no key
     */
    fun getEffectOrigin(note: Note): Point2D? {
        val key = keys[note] ?: return null
        val centerX = key.keyX() + if (note.mainNote.isSharp) {
            dims.blackKeyWidth / 2
        } else {
            dims.whiteKeyWidth / 2
        }
        return Point2D(centerX, 0.0)
    }

    /**
     * Returns the horizontal bounds of the key associated with [note], for aligning
     * Synthesia-style note blocks pixel-perfectly with the keyboard.
     *
     * The returned rectangle uses `x` and `width` of the key column; `y` and `height`
     * are unused by callers (they position blocks vertically themselves) but included
     * for future flexibility.
     *
     * @param note The note whose key rectangle is requested
     * @return A [Rectangle2D] with the key's X and width, or `null` if the note has no key
     */
    fun getKeyBlockRect(note: Note): Rectangle2D? {
        val key = keys[note] ?: return null
        val width = if (note.mainNote.isSharp) dims.blackKeyWidth else dims.whiteKeyWidth
        return Rectangle2D(key.keyX(), 0.0, width, 0.0)
    }

    companion object {
        /** Ratio of black-key width to white-key width (based on standard piano proportions). */
        private const val BLACK_WHITE_WIDTH_RATIO = 18.0 / 24.66

        /** Ratio of black-key height to white-key height (based on standard piano proportions). */
        private const val BLACK_WHITE_HEIGHT_RATIO = 80.0 / 120.0

        private fun notesInRange(startNote: Note, endNote: Note): List<Note> =
            Note.pianoKeys().filter { it.byteValue in startNote.byteValue..endNote.byteValue }

        private fun buildDims(width: Double, height: Double, notes: List<Note>): KeyDimensions {
            val numberOfWhiteKeys = notes.count { !it.mainNote.isSharp }
            val whiteKeyWidth = if (numberOfWhiteKeys > 0) width / numberOfWhiteKeys else width
            return KeyDimensions(
                whiteKeyWidth = whiteKeyWidth,
                whiteKeyHeight = height,
                blackKeyWidth = whiteKeyWidth * BLACK_WHITE_WIDTH_RATIO,
                blackKeyHeight = height * BLACK_WHITE_HEIGHT_RATIO
            )
        }
    }
}