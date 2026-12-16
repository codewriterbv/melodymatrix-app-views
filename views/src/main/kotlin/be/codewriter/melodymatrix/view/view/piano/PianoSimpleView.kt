package be.codewriter.melodymatrix.view.view.piano

import be.codewriter.melodymatrix.view.component.ZoomableNode
import be.codewriter.melodymatrix.view.i18n.I18n
import be.codewriter.melodymatrix.view.component.toolbarHeight
import be.codewriter.melodymatrix.view.component.MmxToolbar
import be.codewriter.melodymatrix.view.definition.MidiEvent
import be.codewriter.melodymatrix.view.definition.Note
import be.codewriter.melodymatrix.view.event.MidiDataEvent
import be.codewriter.melodymatrix.view.event.MmxEvent
import be.codewriter.melodymatrix.view.event.MmxEventType
import be.codewriter.melodymatrix.view.event.NoteEventListener
import be.codewriter.melodymatrix.view.helper.SettingHelper
import be.codewriter.melodymatrix.view.view.MmxNoteDispatcher
import be.codewriter.melodymatrix.view.view.MmxView
import be.codewriter.melodymatrix.view.view.MmxViewMetadata
import be.codewriter.melodymatrix.view.view.piano.configurator.KeyConfigurator
import be.codewriter.melodymatrix.view.view.piano.data.PianoConfiguration
import be.codewriter.melodymatrix.view.view.piano.keyboard.KeyboardView
import javafx.application.Platform
import javafx.scene.Node
import javafx.scene.control.ComboBox
import javafx.scene.control.Label
import javafx.scene.layout.HBox
import javafx.util.StringConverter
import javafx.scene.layout.StackPane
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import org.kordamp.ikonli.Ikon
import org.kordamp.ikonli.materialdesign.MaterialDesign

/**
 * Compact visualizer that displays a single piano keyboard covering the centre octaves.
 *
 * Unlike [PianoWithEffectsView], this view contains no animation canvas or effect layers —
 * only the interactive [KeyboardView] scaled to fill the available space.
 * The keyboard spans from [DEFAULT_START_NOTE] to [DEFAULT_END_NOTE] (C3 – C6 by default,
 * 37 keys), mirroring the range of a typical small/portable keyboard. The user picks another
 * lowest and highest key in the top bar. A learn-series configuration can override that with the
 * `view.piano.simple.startNote` / `view.piano.simple.endNote` setting keys, for example to
 * shrink the keyboard to a single octave; the host does not store those.
 *
 * The view is wrapped in a [ZoomableNode] so it scales correctly inside host containers.
 *
 * @see MmxView
 * @see KeyboardView
 * @see PianoWithEffectsView
 */
class PianoSimpleView(
    private val settings: SettingHelper? = null
) : MmxView(), MmxNoteDispatcher {

    override val fitToViewport: Boolean = true

    private val config = PianoConfiguration("simple", settings)

    private var startNote: Note =
        resolveNote(settings, DEFAULT_START_NOTE, SETTING_KEY_START_NOTE, SETTING_KEY_LOWEST_KEY)
    private var endNote: Note = resolveEndNote(settings, startNote)

    private var keyboardView: KeyboardView = createKeyboard()

    private val keyboardPane = StackPane()

    private fun createKeyboard() = KeyboardView(config, KEYBOARD_WIDTH, KEYBOARD_HEIGHT, startNote, endNote)

    /**
     * Optional listener that receives note events when the user clicks a key with the mouse.
     *
     * Assign an implementation from the host application to route keyboard interactions
     * to the engine (e.g., [sendNote]).
     * The listener is wired to [keyboardView] so all user interactions propagate.
     */
    override var noteEventListener: NoteEventListener
        get() = keyboardView.noteEventListener
        set(value) {
            keyboardView.noteEventListener = value
        }

    init {
        // Note names are on until the user switches them off in the Piano Keys settings
        config.pianoKeyNameVisible.set(true)
        config.restoreSettings()

        keyboardPane.apply {
            children.setAll(keyboardView)
            prefWidth = KEYBOARD_WIDTH
            prefHeight = KEYBOARD_HEIGHT
            minWidth = KEYBOARD_WIDTH
            maxWidth = KEYBOARD_WIDTH
            minHeight = KEYBOARD_HEIGHT
            maxHeight = KEYBOARD_HEIGHT
        }

        val zoomableKeyboard = ZoomableNode(
            content = keyboardPane,
            naturalWidth = KEYBOARD_WIDTH,
            naturalHeight = KEYBOARD_HEIGHT,
            minWidthValue = 100.0,
            minHeightValue = 40.0,
            fitMode = ZoomableNode.FitMode.CONTAIN
        )

        setupSurface(
            rootNode = MmxToolbar.frame(createToolbar(), zoomableKeyboard),
            naturalWidth = KEYBOARD_WIDTH + 2 * MmxToolbar.FRAME_PADDING,
            naturalHeight = KEYBOARD_HEIGHT + TOOLBAR_HEIGHT,
            captureNode = keyboardPane,
            captureWidth = KEYBOARD_WIDTH.toInt(),
            captureHeight = KEYBOARD_HEIGHT.toInt()
        )
    }

    private fun createToolbar(): HBox {
        val whiteKeys = Note.pianoKeys().filter { !it.mainNote.isSharp }
        val lowest = keyChoice(startNote)
        val highest = keyChoice(endNote)

        // Both lists only offer keys that leave at least an octave on the keyboard
        fun updateChoices() {
            lowest.items.setAll(whiteKeys.filter { it.byteValue <= endNote.byteValue - OCTAVE })
            highest.items.setAll(whiteKeys.filter { it.byteValue >= startNote.byteValue + OCTAVE })
            // Cleared first: after new items a ComboBox keeps showing the old position in the list
            lowest.value = null
            lowest.value = startNote
            highest.value = null
            highest.value = endNote
        }
        updateChoices()

        var updating = false
        fun onPick(key: String, note: Note?, apply: (Note) -> Unit) {
            if (note == null || updating) return
            updating = true
            apply(note)
            settings?.put(key, note.name)
            showRange()
            updateChoices()
            updating = false
        }
        lowest.setOnAction { onPick(SETTING_KEY_LOWEST_KEY, lowest.value) { startNote = it } }
        highest.setOnAction { onPick(SETTING_KEY_HIGHEST_KEY, highest.value) { endNote = it } }

        return MmxToolbar.create(
            MmxToolbar.settingsButton(
                "effects.toolbar.piano_keys",
                I18n.registerBundle(bundleBaseName),
                { rootNode.scene?.window }
            ) { KeyConfigurator(config) },
            toolbarLabel("simple.toolbar.lowest_key"), lowest,
            toolbarLabel("simple.toolbar.highest_key"), highest
        )
    }

    override fun demoSettingsPanel(name: String): Node? = if (name == "keys") KeyConfigurator(config) else null

    private fun toolbarLabel(key: String) = Label().apply {
        textProperty().bind(I18n.binding(I18n.registerBundle(bundleBaseName), key))
    }

    private fun keyChoice(selected: Note) = ComboBox<Note>().apply {
        converter = object : StringConverter<Note>() {
            override fun toString(note: Note?) = note?.let {
                    val name = "${it.mainNote.label}${it.octave.octave}"
                    // black keys have no solfège name
                    if (it.mainNote.solfege.isEmpty()) name else "$name (${it.mainNote.solfege})"
                }.orEmpty()
            override fun fromString(text: String?): Note? = null
        }
        value = selected
        toolbarHeight()
    }

    /** Replaces the keyboard with one for the current range. */
    private fun showRange() {
        val listener = keyboardView.noteEventListener
        keyboardView = createKeyboard().also { it.noteEventListener = listener }
        keyboardPane.children.setAll(keyboardView)
    }

    private var firstNoteLogged = false

    /**
     * Handles incoming MelodyMatrix events.
     *
     * Reacts to MIDI note-on/off events by updating the keyboard key visuals.
     * All other event types are ignored.
     *
     * @param event The MelodyMatrix event to process
     */
    override fun onEvent(event: MmxEvent) {
        when (event.type) {
            MmxEventType.MIDI -> {
                val midiDataEvent = event as? MidiDataEvent ?: return
                Platform.runLater {
                    val note = midiDataEvent.note
                    val inRange = note.byteValue in startNote.byteValue..endNote.byteValue
                    // Log the first note at INFO so range-mismatch problems are visible
                    // without changing log configuration; subsequent notes stay at DEBUG.
                    if (!firstNoteLogged) {
                        firstNoteLogged = true
                        logger.info(
                            "First MIDI event received: note={} event={} inRange={} range={}..{}",
                            note,
                            midiDataEvent.event,
                            inRange,
                            startNote,
                            endNote
                        )
                    } else {
                        logger.debug(
                            "Received note {} {} (inRange={} range={}..{})",
                            note,
                            if (midiDataEvent.event == MidiEvent.NOTE_ON) "ON" else "OFF",
                            inRange,
                            startNote,
                            endNote
                        )
                    }
                    keyboardView.playNote(midiDataEvent)
                }
            }

            else -> { /* not needed */
            }
        }
    }

    companion object : MmxViewMetadata {
        override val bundleBaseName = "i18n/view/piano"
        override val bundleKeyPrefix = "simple."
        override fun getViewImagePath(): String = "/view/piano.png"
        override fun getViewIcon(): Ikon = MaterialDesign.MDI_PIANO

        private val logger: Logger = LogManager.getLogger(PianoSimpleView::class.java.name)

        /** Setting key of the lowest key the user picked. */
        const val SETTING_KEY_LOWEST_KEY: String = "view.piano.simple.lowestKey"

        /** Setting key of the highest key the user picked. */
        const val SETTING_KEY_HIGHEST_KEY: String = "view.piano.simple.highestKey"

        private const val OCTAVE = 12

        /** Height of the top bar and the frame around the view. */
        private const val TOOLBAR_HEIGHT = MmxToolbar.CONTROL_HEIGHT + 8.0 + 2 * MmxToolbar.FRAME_PADDING

        /** Setting key that overrides the lowest displayed note. */
        const val SETTING_KEY_START_NOTE: String = "view.piano.simple.startNote"

        /** Setting key that overrides the highest displayed note. */
        const val SETTING_KEY_END_NOTE: String = "view.piano.simple.endNote"

        /** Default lowest note displayed on the keyboard when no setting override exists. */
        val DEFAULT_START_NOTE: Note = Note.C3

        /** Default highest note displayed on the keyboard when no setting override exists. */
        val DEFAULT_END_NOTE: Note = Note.C6

        /** Natural pixel width of the keyboard view. */
        const val KEYBOARD_WIDTH = 900.0

        /** Natural pixel height of the keyboard view (= white key height). */
        const val KEYBOARD_HEIGHT = 160.0

        /** The note of the first of [keys] that holds a valid one. */
        private fun resolveNote(settings: SettingHelper?, fallback: Note, vararg keys: String): Note =
            keys.firstNotNullOfOrNull { key ->
                val raw = settings?.get(key)?.trim().orEmpty()
                if (raw.isEmpty()) null
                else runCatching { Note.valueOf(raw) }
                    .onFailure { logger.warn("Ignoring invalid note '{}' for setting {}", raw, key) }
                    .getOrNull()
            } ?: fallback

        private fun resolveEndNote(settings: SettingHelper?, startNote: Note): Note {
            val resolved = resolveNote(settings, DEFAULT_END_NOTE, SETTING_KEY_END_NOTE, SETTING_KEY_HIGHEST_KEY)
            if (resolved.byteValue < startNote.byteValue) {
                logger.warn(
                    "endNote {} is below startNote {}; falling back to default range",
                    resolved,
                    startNote
                )
                return DEFAULT_END_NOTE
            }
            return resolved
        }
    }
}
