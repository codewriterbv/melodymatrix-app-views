package be.codewriter.melodymatrix.view.view.sheetmusic

import org.kordamp.ikonli.Ikon
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid
import be.codewriter.melodymatrix.view.component.ZoomableNode
import be.codewriter.melodymatrix.view.definition.MidiEvent
import be.codewriter.melodymatrix.view.definition.Note
import be.codewriter.melodymatrix.view.event.MidiDataEvent
import be.codewriter.melodymatrix.view.event.MmxEvent
import be.codewriter.melodymatrix.view.event.MmxEventType
import be.codewriter.melodymatrix.view.event.PlayEvent
import be.codewriter.melodymatrix.view.event.PlaybackPositionEvent
import be.codewriter.melodymatrix.view.event.ScoreLoadedEvent
import be.codewriter.melodymatrix.view.helper.SettingHelper
import be.codewriter.melodymatrix.view.i18n.I18n
import be.codewriter.melodymatrix.view.view.MmxView
import be.codewriter.melodymatrix.view.view.MmxViewMetadata
import be.codewriter.melodymatrix.view.view.sheet.ScoreFollower
import be.codewriter.melodymatrix.view.view.sheet.ScorePlaybackClock
import be.codewriter.melodymatrix.view.view.sheet.SheetMusicAdapter
import be.codewriter.melodymatrix.view.view.sheet.SheetDisplayMode
import be.codewriter.melodymatrix.view.component.MmxToolbar
import be.codewriter.melodymatrix.view.view.sheet.SheetSettingsPane
import com.sheetmusic4j.core.model.MusicElement
import com.sheetmusic4j.core.model.Score
import com.sheetmusic4j.engraving.glyph.MarkingCategory
import com.sheetmusic4j.fxviewer.view.SheetView
import javafx.animation.AnimationTimer
import javafx.application.Platform
import javafx.beans.property.BooleanProperty
import javafx.beans.property.ObjectProperty
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleIntegerProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.collections.FXCollections
import javafx.geometry.Insets
import javafx.geometry.Pos
import javafx.scene.control.Button
import javafx.scene.control.ComboBox
import javafx.scene.control.Label
import javafx.scene.control.Spinner
import javafx.scene.control.SpinnerValueFactory
import javafx.scene.layout.BorderPane
import javafx.scene.layout.HBox
import javafx.scene.paint.Color
import java.time.Duration
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Live "score-as-you-play" viewer. Starts with an empty grand staff (4/4, C major by
 * default); every completed NOTE_ON/NOTE_OFF pair is added to the sheet with a duration
 * proportional to how long the key was held.
 *
 * The time-signature numerator/denominator and the key signature (fifths, -7..7) can be
 * changed at any time via the toolbar; changing them re-engraves the score with the new
 * signature applied to the first measure.
 *
 * A "Clear" button removes all captured notes and returns the sheet to its empty state.
 *
 * When a recording with a score is opened ([ScoreLoadedEvent]), that score is shown instead and
 * followed during playback: a cursor marks the playing position and the sounding notes are
 * highlighted. In the "note by note" display mode the staves start empty and every note appears
 * when it is played. Colours and the cursor can be changed in the settings panel and are stored
 * in [settings].
 */
class SheetMusicView(settings: SettingHelper? = null) : MmxView() {

    override val fitToViewport: Boolean = true

    private val bundle = I18n.registerBundle(BUNDLE_BASE_NAME)

    private val bpm = SimpleIntegerProperty(DEFAULT_BPM)
    private val timeBeats = SimpleIntegerProperty(4)
    private val timeBeatType = SimpleIntegerProperty(4)
    private val keyFifths = SimpleIntegerProperty(0)

    private val displayMode: ObjectProperty<SheetDisplayMode> = SimpleObjectProperty(SheetDisplayMode.FULL_SCORE)
    private val showCursor: BooleanProperty = SimpleBooleanProperty(true)
    private val highlightColor: ObjectProperty<Color> = SimpleObjectProperty(Color.LIMEGREEN)

    /** Follows the playback of a loaded score. */
    private val clock = ScorePlaybackClock()

    /** Elements highlighted because they sound at the cursor, by identity. */
    private val soundingElements: MutableSet<MusicElement> = Collections.newSetFromMap(IdentityHashMap())

    private var disposed = false

    private val cursorAnimation = object : AnimationTimer() {
        override fun handle(now: Long) {
            updatePlayback()
        }
    }

    private val pendingByMidi = HashMap<Int, PendingNote>()
    private val captured = mutableListOf<PlayEvent>()

    /**
     * PLAY events (start time in wall-clock ms) of a recording that is playing without a [loadedScore]
     * (e.g. when this view was opened after the recording was loaded, so it missed the [ScoreLoadedEvent]).
     * They arrive as a burst before the first note sounds, so the whole score is known up front and shown
     * as a full score with a cursor, not built note by note from the MIDI events.
     */
    private val playbackEvents = mutableListOf<PlayEvent>()

    /** True while the score is engraved from [playbackEvents]; live MIDI notes are then not captured. */
    private var playbackDerived = false

    /**
     * When non-null, [refreshScore] renders this pre-built score verbatim instead of
     * engraving one from the live [captured] events. Set when a recording file is
     * opened (MIDI/mmxr/MusicXML) via [ScoreLoadedEvent], cleared by [clear].
     */
    private var loadedScore: Score? = null

    private val sheet = SheetView().apply {
        setSystemWidth(SYSTEM_WIDTH)
        hiddenTextCategoriesProperty().addAll(
            listOf(
                MarkingCategory.TITLE,
                MarkingCategory.SUBTITLE,
                MarkingCategory.CREATOR,
                MarkingCategory.LYRIC,
                MarkingCategory.DIRECTION,
                MarkingCategory.TEMPO,
                MarkingCategory.DYNAMIC,
                MarkingCategory.REHEARSAL,
                MarkingCategory.CHORD_SYMBOL,
                MarkingCategory.PART_LABEL
            )
        )
    }

    /** Title, subtitle and composer of a loaded score: hidden by default (see [applyTextVisibility]). */
    private val showTitle: BooleanProperty = SimpleBooleanProperty(false)

    /** Chord symbols of a loaded score: hidden by default (see [applyTextVisibility]). */
    private val showChordSymbols: BooleanProperty = SimpleBooleanProperty(false)

    private var rebuildPending = false

    private lateinit var toolbar: SheetSettingsPane

    /** Settings dialog `colors`, `camera`... as a panel (video recorder: `panel|<name>`). */
    override fun demoSettingsPanel(name: String): javafx.scene.Node? = toolbar.demoPanel(name)

    init {
        refreshScore()

        toolbar = SheetSettingsPane(settings, REGISTRY_KEY) { getViewTitle() }
            .displayMode(displayMode)
            .toolbar(*buildToolbarItems())
            .section("sheet.section.colors")
            .color("sheet.label.pageColor", sheet.pageColorProperty(), "pageColor")
            .color("sheet.label.inkColor", sheet.inkColorProperty(), "inkColor")
            .color("sheet.label.cursorColor", sheet.cursorColorProperty(), "cursorColor")
            .color("sheet.label.highlightColor", highlightColor, "highlightColor")
            .section("sheet.section.layout")
            .toggle("sheet.label.showCursor", showCursor, "showCursor")
            .toggle("sheet.label.showTitle", showTitle, "showTitle")
            .toggle("sheet.label.showChordSymbols", showChordSymbols, "showChordSymbols")
        showTitle.addListener { _, _, _ -> applyTextVisibility() }
        showChordSymbols.addListener { _, _, _ -> applyTextVisibility() }
        applyTextVisibility()
        displayMode.addListener { _, _, _ -> updatePlayback() }
        showCursor.addListener { _, _, _ -> updatePlayback() }
        highlightColor.addListener { _, _, color -> sheet.noteHighlights().replaceAll { _, _ -> color } }

        val zoomable = ZoomableNode(
            content = sheet,
            naturalWidth = SYSTEM_WIDTH,
            naturalHeight = NATURAL_HEIGHT,
            minWidthValue = 240.0,
            minHeightValue = 120.0,
            fitMode = ZoomableNode.FitMode.CONTAIN
        )

        val root = MmxToolbar.frame(toolbar, zoomable).apply {
            style = "-fx-background-color: transparent;"
        }

        // The capture is the visible viewport (what the user sees), not the 1400x320 natural size of the sheet:
        // the page is taller than that, so a fixed size cut the lower systems off screenshots and videos.
        setupSurface(root, NATURAL_WIDTH, NATURAL_HEIGHT + TOOLBAR_HEIGHT, zoomable, onDispose = {
            disposed = true
            cursorAnimation.stop()
        })

        // Re-engrave whenever a signature changes.
        val rebuildListener = javafx.beans.value.ChangeListener<Any> { _, _, _ -> scheduleRebuild() }
        timeBeats.addListener(rebuildListener)
        timeBeatType.addListener(rebuildListener)
        keyFifths.addListener(rebuildListener)
    }

    /** Shows or hides the title block and the chord symbols of the score according to the settings. */
    private fun applyTextVisibility() {
        val hidden = sheet.hiddenTextCategoriesProperty()
        val titleCategories = listOf(MarkingCategory.TITLE, MarkingCategory.SUBTITLE, MarkingCategory.CREATOR)
        if (showTitle.get()) hidden.removeAll(titleCategories) else titleCategories.forEach { if (it !in hidden) hidden.add(it) }
        if (showChordSymbols.get()) hidden.remove(MarkingCategory.CHORD_SYMBOL)
        else if (MarkingCategory.CHORD_SYMBOL !in hidden) hidden.add(MarkingCategory.CHORD_SYMBOL)
    }

    private fun buildToolbarItems(): Array<HBox> {
        val timeLabel = Label().apply {
            textProperty().bind(I18n.binding(bundle, "sheetmusic.label.timesig"))
        }
        val beatsSpinner = Spinner<Int>().apply {
            valueFactory = SpinnerValueFactory.IntegerSpinnerValueFactory(1, 16, timeBeats.get())
            isEditable = false
            prefWidth = 70.0
            valueProperty().addListener { _, _, v -> timeBeats.set(v) }
        }
        val beatTypeCombo = ComboBox<Int>(FXCollections.observableArrayList(1, 2, 4, 8, 16)).apply {
            value = timeBeatType.get()
            prefWidth = 70.0
            valueProperty().addListener { _, _, v -> if (v != null) timeBeatType.set(v) }
        }
        val keyLabel = Label().apply {
            textProperty().bind(I18n.binding(bundle, "sheetmusic.label.key"))
        }
        val keyCombo = ComboBox<KeyOption>(FXCollections.observableArrayList(KeyOption.all)).apply {
            value = KeyOption.all.first { it.fifths == keyFifths.get() }
            prefWidth = 160.0
            valueProperty().addListener { _, _, v -> if (v != null) keyFifths.set(v.fifths) }
        }
        val bpmLabel = Label().apply {
            textProperty().bind(I18n.binding(bundle, "sheetmusic.label.bpm"))
        }
        val bpmSpinner = Spinner<Int>().apply {
            valueFactory = SpinnerValueFactory.IntegerSpinnerValueFactory(30, 240, bpm.get())
            isEditable = true
            prefWidth = 80.0
            valueProperty().addListener { _, _, v -> bpm.set(v) }
        }
        val clearButton = Button().apply {
            textProperty().bind(I18n.binding(bundle, "sheetmusic.action.clear"))
            setOnAction { clear() }
        }

        val leftGroup = HBox(6.0, timeLabel, beatsSpinner, Label("/"), beatTypeCombo, keyLabel, keyCombo)
            .apply { alignment = Pos.CENTER_LEFT }
        val rightGroup = HBox(6.0, bpmLabel, bpmSpinner, clearButton).apply { alignment = Pos.CENTER_LEFT }

        return arrayOf(leftGroup, rightGroup)
    }

    override fun onEvent(event: MmxEvent) {
        when (event.type) {
            MmxEventType.MIDI -> {
                val midi = event as? MidiDataEvent ?: return
                if (midi.isDrum || midi.note == Note.UNDEFINED) return
                handleMidi(midi)
            }

            MmxEventType.PLAYBACK_STOP -> Platform.runLater {
                pendingByMidi.clear()
                stopFollowing()
            }

            MmxEventType.SCORE_LOADED -> {
                val scoreEvent = event as? ScoreLoadedEvent ?: return
                Platform.runLater { showLoadedScore(scoreEvent) }
            }

            MmxEventType.PLAY -> {
                val play = event as? PlayEvent ?: return
                if (play.note == Note.UNDEFINED) return
                Platform.runLater {
                    val startMs = play.startTime / 1_000_000L
                    val first = clock.onPlay(startMs, play.duration.toMillis())
                    if (loadedScore == null) {
                        if (first) {
                            // Notes captured live before this are from an earlier session; the recording is authoritative
                            playbackEvents.clear()
                            captured.clear()
                            pendingByMidi.clear()
                        }
                        playbackEvents.add(play.copy(startTime = startMs))
                        playbackDerived = true
                        scheduleRebuild()
                    }
                    followIfLoaded()
                }
            }

            MmxEventType.PLAYBACK_POSITION -> {
                val position = event as? PlaybackPositionEvent ?: return
                Platform.runLater {
                    clock.onPosition(position)
                    followIfLoaded()
                }
            }

            MmxEventType.CHORD,
            MmxEventType.AUDIO_SPECTRUM -> {
                // Not used here
            }
        }
    }

    private fun showLoadedScore(event: ScoreLoadedEvent) {
        loadedScore = event.score
        playbackDerived = false
        playbackEvents.clear()
        captured.clear()
        pendingByMidi.clear()
        event.bpm?.let { bpm.set(it) }
        clearSounding()
        sheet.setScore(event.score)
        val anchors = sheet.timeline?.soundingAnchors().orEmpty()
        clock.loadScore(
            firstOnset = anchors.firstOrNull()?.onsetQuarters() ?: 0.0,
            lastEnd = anchors.maxOfOrNull { it.endQuarters() } ?: 0.0,
            bpm = event.bpm,
            songOffsetMs = event.songOffsetMs,
            timeMap = event.timeMap
        )
        followIfLoaded()
        updatePlayback()
    }

    /** Starts the cursor when a loaded score is being played. */
    private fun followIfLoaded() {
        if (!disposed && (loadedScore != null || playbackDerived) && clock.following) {
            cursorAnimation.start()
        }
    }

    private fun stopFollowing() {
        cursorAnimation.stop()
        // The engraved score stays on screen, as a full score without cursor
        playbackDerived = false
        playbackEvents.clear()
        clock.reset()
        updatePlayback()
    }

    /**
     * Moves the cursor, the reveal position and the sounding highlights of a loaded score to
     * the playback position. A live capture shows everything without a cursor.
     */
    private fun updatePlayback() {
        if (loadedScore == null && !playbackDerived) {
            sheet.cursorVisibleProperty().set(false)
            sheet.revealTimeProperty().set(Double.POSITIVE_INFINITY)
            clearSounding()
            return
        }
        val following = clock.following
        val quarters = if (following) clock.quartersAt(System.currentTimeMillis()) else 0.0
        sheet.cursorTimeProperty().set(quarters)
        sheet.cursorVisibleProperty().set(following && showCursor.get())
        sheet.revealTimeProperty().set(
            when {
                displayMode.get() == SheetDisplayMode.FULL_SCORE -> Double.POSITIVE_INFINITY
                following -> quarters + ScoreFollower.REVEAL_LEAD_QUARTERS
                else -> ScoreFollower.NOTHING_REVEALED
            }
        )
        val sounding = if (following) sheet.timeline?.soundingAt(quarters).orEmpty().map { it.elementRef() } else emptyList()
        val now: MutableSet<MusicElement> = Collections.newSetFromMap(IdentityHashMap())
        now.addAll(sounding)
        if (now != soundingElements) {
            soundingElements.filter { it !in now }.forEach { sheet.noteHighlights().remove(it) }
            now.filter { it !in soundingElements }.forEach { sheet.noteHighlights()[it] = highlightColor.get() }
            soundingElements.clear()
            soundingElements.addAll(now)
        }
    }

    private fun clearSounding() {
        soundingElements.forEach { sheet.noteHighlights().remove(it) }
        soundingElements.clear()
    }

    private fun handleMidi(midi: MidiDataEvent) {
        // When a full score has been loaded from a file, live MIDI events during
        // playback must not mutate the displayed sheet — the score is the source of
        // truth until the user clears it.
        if (loadedScore != null || playbackDerived) return
        val midiNumber = midi.note.byteValue
        // `midi.timestamp` is emitted in nanoseconds when the event comes from recorded
        // playback (see DataLine) but in milliseconds for live/test input; using the JVM
        // wall-clock here keeps the two paths consistent for the live-capture view.
        val nowMs = System.currentTimeMillis()
        when (midi.event) {
            MidiEvent.NOTE_ON -> {
                if (midi.velocity == 0) {
                    finalizeNote(midiNumber, nowMs)
                } else {
                    pendingByMidi[midiNumber] = PendingNote(midi.note, nowMs, midi.velocity)
                }
            }

            MidiEvent.NOTE_OFF -> finalizeNote(midiNumber, nowMs)

            else -> { /* ignore */
            }
        }
    }

    private fun finalizeNote(midiNumber: Int, endMs: Long) {
        val pending = pendingByMidi.remove(midiNumber) ?: return
        val durationMs = (endMs - pending.startTimeMs).coerceAtLeast(1L)
        val playEvent = PlayEvent(
            note = pending.note,
            startTime = pending.startTimeMs,
            duration = Duration.ofMillis(durationMs),
            velocity = pending.velocity
        )
        Platform.runLater {
            captured.add(playEvent)
            scheduleRebuild()
        }
    }

    private fun scheduleRebuild() {
        if (rebuildPending) return
        rebuildPending = true
        Platform.runLater {
            rebuildPending = false
            refreshScore()
        }
    }

    private fun refreshScore() {
        val preloaded = loadedScore
        if (preloaded != null) {
            sheet.setScore(preloaded)
            return
        }
        if (playbackDerived && playbackEvents.isNotEmpty()) {
            // Zero-based ms timestamps keep the quantization stable across sessions
            val originMs = playbackEvents.minOf { it.startTime }
            val result = SheetMusicAdapter.playEventsToScore(
                playbackEvents.map { it.copy(startTime = it.startTime - originMs) },
                bpm = SheetMusicAdapter.DEFAULT_BPM
            )
            clearSounding() // the rebuild replaces the elements
            sheet.setScore(result.score)
            clock.msPerQuarter = 60_000.0 / result.bpm.coerceAtLeast(1)
            clock.playbackTimeMap = result.timeMap
            return
        }
        val score = SheetMusicBuilder.buildLiveScore(
            playEvents = captured.toList(),
            bpm = bpm.get(),
            beats = timeBeats.get(),
            beatType = timeBeatType.get(),
            fifths = keyFifths.get()
        )
        sheet.setScore(score)
    }

    private fun clear() {
        captured.clear()
        pendingByMidi.clear()
        loadedScore = null
        playbackDerived = false
        playbackEvents.clear()
        clock.clearScore()
        cursorAnimation.stop()
        refreshScore()
        updatePlayback()
    }

    private data class PendingNote(
        val note: Note,
        val startTimeMs: Long,
        val velocity: Int
    )

    companion object : MmxViewMetadata {
        override val bundleBaseName = "i18n/view/sheetmusic"
        override fun getViewImagePath(): String = "/view/scale.png"
        override fun getViewIcon(): Ikon = FontAwesomeSolid.FILE_ALT

        private const val BUNDLE_BASE_NAME: String = "i18n/view/sheetmusic"
        private const val REGISTRY_KEY: String = "sheetMusic"

        private const val SYSTEM_WIDTH: Double = 1400.0
        private const val NATURAL_WIDTH: Double = 1400.0
        private const val NATURAL_HEIGHT: Double = 320.0
        private const val TOOLBAR_HEIGHT: Double = 50.0
        private const val DEFAULT_BPM: Int = 100
    }
}

/**
 * Selectable key-signature option shown in the SheetMusicView toolbar. Uses the standard
 * "fifths" convention: negative = flats, positive = sharps.
 */
internal data class KeyOption(val fifths: Int, val label: String) {
    override fun toString(): String = label

    companion object {
        val all: List<KeyOption> = listOf(
            KeyOption(-7, "Cb / Ab minor (7♭)"),
            KeyOption(-6, "Gb / Eb minor (6♭)"),
            KeyOption(-5, "Db / Bb minor (5♭)"),
            KeyOption(-4, "Ab / F minor (4♭)"),
            KeyOption(-3, "Eb / C minor (3♭)"),
            KeyOption(-2, "Bb / G minor (2♭)"),
            KeyOption(-1, "F / D minor (1♭)"),
            KeyOption(0, "C / A minor"),
            KeyOption(1, "G / E minor (1♯)"),
            KeyOption(2, "D / B minor (2♯)"),
            KeyOption(3, "A / F♯ minor (3♯)"),
            KeyOption(4, "E / C♯ minor (4♯)"),
            KeyOption(5, "B / G♯ minor (5♯)"),
            KeyOption(6, "F♯ / D♯ minor (6♯)"),
            KeyOption(7, "C♯ / A♯ minor (7♯)")
        )
    }
}
