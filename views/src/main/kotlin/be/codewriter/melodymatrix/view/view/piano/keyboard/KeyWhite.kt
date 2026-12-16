package be.codewriter.melodymatrix.view.view.piano.keyboard

import be.codewriter.melodymatrix.view.definition.Note
import be.codewriter.melodymatrix.view.definition.PianoKeyType
import be.codewriter.melodymatrix.view.view.piano.data.PianoConfiguration
import javafx.animation.Interpolator
import javafx.animation.KeyFrame
import javafx.animation.KeyValue
import javafx.animation.Timeline
import javafx.beans.binding.BooleanBinding
import javafx.beans.property.BooleanProperty
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleDoubleProperty
import javafx.geometry.Pos
import javafx.scene.control.Label
import javafx.scene.layout.Region
import javafx.scene.paint.Color
import javafx.scene.paint.CycleMethod
import javafx.scene.paint.LinearGradient
import javafx.scene.paint.Stop
import javafx.scene.shape.Rectangle
import javafx.scene.shape.Shape
import javafx.scene.text.Font
import javafx.scene.text.TextAlignment
import javafx.util.Duration

/**
 * Visual representation of a white (natural) piano key.
 *
 * The key shape is built by subtracting rectangular cutouts from a full-height rectangle
 * to leave room for adjacent black keys. The exact cutout depends on [PianoKeyType]:
 * left cutout only, right cutout only, both, or none for the edge keys.
 *
 * Fill colour switches between [PianoConfiguration.pianoWhiteKeyColor] and
 * [PianoConfiguration.pianoWhiteKeyActiveColor] when the key is pressed. Along the bottom the front edge of the key is
 * seen, like on [KeyBlack]: a pressed key goes down, so less of it is visible. [PianoConfiguration.pianoWhiteKeyDepth]
 * sets its height, with 0 giving flat keys.
 * An optional note-name label is displayed at the bottom of the key.
 *
 * @param config Observable configuration for colours and label visibility
 * @param note   The musical note this key represents
 * @param x      The horizontal position of the key's left edge in keyboard coordinates
 * @param dims   The calculated pixel dimensions for this keyboard's keys
 * @see Key
 * @see KeyBlack
 * @see KeyboardView
 */
class KeyWhite(
    val config: PianoConfiguration,
    val note: Note,
    val x: Double,
    val dims: KeyDimensions,
    /** Whether this is the lowest key of the keyboard: nothing is cut out on its left. */
    first: Boolean = false,
    /** Whether this is the highest key of the keyboard: nothing is cut out on its right. */
    last: Boolean = false
) : Key, Region() {

    private var pressed = false

    /** Mirrors [pressed] so the label visibility can follow it. */
    private val pressedProperty = SimpleBooleanProperty(false)
    private val key: Shape
    private val noteName: Label
    private var pressAnimation: Timeline? = null

    /** Visible height of the front edge. */
    private val frontHeight = SimpleDoubleProperty()
    private val front = Rectangle(dims.whiteKeyWidth - 1.0, 0.0).apply {
        translateX = 0.5
        yProperty().bind(frontHeight.negate().add(dims.whiteKeyHeight - 0.5))
        heightProperty().bind(frontHeight)
    }

    init {
        val type = note.mainNote.pianoKeyType
        val hasLeft = !first && (type == PianoKeyType.LEFT || type == PianoKeyType.BOTH)
        val hasRight = !last && (type == PianoKeyType.RIGHT || type == PianoKeyType.BOTH)
        val cutOutType = when {
            hasLeft && hasRight -> PianoKeyType.BOTH
            hasLeft -> PianoKeyType.LEFT
            hasRight -> PianoKeyType.RIGHT
            else -> PianoKeyType.NONE
        }

        val cutoutBlackWidth = dims.whiteKeyWidth / 5
        val cutoutBlackHeight = dims.blackKeyHeight

        val fullKey = Rectangle(dims.whiteKeyWidth, dims.whiteKeyHeight)

        val cutoutLeft = Rectangle(cutoutBlackWidth, cutoutBlackHeight).apply {
            translateX = 0.0
        }
        val cutoutRight = Rectangle(cutoutBlackWidth, cutoutBlackHeight).apply {
            translateX = dims.whiteKeyWidth - (cutoutBlackWidth)
        }

        // Cut out the pieces that are filled with a sharp key
        when (cutOutType) {
            PianoKeyType.LEFT -> {
                key = Shape.subtract(fullKey, cutoutLeft)
            }

            PianoKeyType.RIGHT -> {
                key = Shape.subtract(fullKey, cutoutRight)
            }

            PianoKeyType.BOTH -> {
                key = Shape.subtract(Shape.subtract(fullKey, cutoutLeft), cutoutRight)
            }

            PianoKeyType.NONE -> {
                key = Shape.union(fullKey, fullKey)
            }

            PianoKeyType.SHARP -> {
                // Black keys are KeyBlack
                key = Rectangle()
            }
        }

        key.apply {
            strokeWidth = 0.5
            stroke = Color.BLACK
        }

        noteName = Label(note.name).apply {
            prefWidth = dims.whiteKeyWidth
            minWidth = dims.whiteKeyWidth
            maxWidth = dims.whiteKeyWidth
            font = Font.font(config.pianoKeyNameFontSize.value)
            alignment = Pos.CENTER
            textAlignment = TextAlignment.CENTER
            translateYProperty().bind(frontHeight.negate().add(dims.whiteKeyHeight - LABEL_BOTTOM))
            translateX = 0.0
            visibleProperty().bind(labelVisible(config.pianoKeyNameVisible))
            textFillProperty().bind(config.pianoKeyNameColor)
        }

        val solfegeText = note.mainNote.solfege ?: ""
        val solfegeLabel = Label(solfegeText).apply {
            prefWidth = dims.whiteKeyWidth
            minWidth = dims.whiteKeyWidth
            maxWidth = dims.whiteKeyWidth
            font = Font.font(config.pianoKeyNameFontSize.value)
            alignment = Pos.CENTER
            textAlignment = TextAlignment.CENTER
            translateYProperty().bind(frontHeight.negate().add(dims.whiteKeyHeight - LABEL_BOTTOM - LABEL_LINE))
            translateX = 0.0
            visibleProperty().bind(labelVisible(config.pianoKeySolfegeVisible))
            textFillProperty().bind(config.pianoKeyNameColor)
        }

        children.addAll(key, front, solfegeLabel, noteName)
        frontHeight.set(targetFrontHeight())
        setColor()

        config.pianoWhiteKeyColor.addListener { _, _, _ -> setColor() }
        config.pianoWhiteKeyActiveColor.addListener { _, _, _ -> setColor() }
        // Re-apply current visual intensities immediately when depth slider changes.
        config.pianoWhiteKeyDepth.addListener { _, _, _ -> animatePress() }
        // Update label font size when the slider changes.
        config.pianoKeyNameFontSize.addListener { _, _, newSize ->
            noteName.font = Font.font(newSize.toDouble())
            solfegeLabel.font = Font.font(newSize.toDouble())
        }
    }

    /** A label is shown when its style is on and, if configured, only while this key is pressed. */
    private fun labelVisible(styleVisible: BooleanProperty): BooleanBinding =
        styleVisible.and(config.pianoKeyNameOnlyWhenPressed.not().or(pressedProperty))

    override fun note(): Note {
        return note
    }

    override fun keyX(): Double {
        return x
    }

    override fun update(pressed: Boolean) {
        this.pressed = pressed
        pressedProperty.set(pressed)
        setColor()
        animatePress()
    }

    /**
     * Applies the correct colours based on the current pressed state and configuration.
     */
    private fun setColor() {
        val color = if (pressed) config.pianoWhiteKeyActiveColor.value else config.pianoWhiteKeyColor.value
        key.fill = color

        // The front is in the shade; on a near-black key only a lighter shade can be seen
        val shade = if (color.brightness < 0.25) Color.WHITE else Color.BLACK
        front.fill = LinearGradient(
            0.0, 0.0, 0.0, 1.0, true, CycleMethod.NO_CYCLE,
            Stop(0.0, color.interpolate(shade, 0.28)), Stop(1.0, color.interpolate(shade, 0.12))
        )
    }

    private fun targetFrontHeight(): Double {
        val full = dims.whiteKeyHeight * FRONT_RATIO * config.pianoWhiteKeyDepth.value.coerceIn(0.0, 2.0)
        return if (pressed) full * PRESSED_FRONT_RATIO else full
    }

    private fun animatePress() {
        pressAnimation?.stop()
        pressAnimation = Timeline(
            KeyFrame(
                Duration.millis(if (pressed) 40.0 else 110.0),
                KeyValue(frontHeight, targetFrontHeight(), Interpolator.EASE_OUT)
            )
        ).apply { play() }
    }

    private companion object {
        /** Height of the front edge of a key at depth 1, as part of the key height. */
        const val FRONT_RATIO = 0.05

        /** How much of the front edge is still seen on a pressed key. */
        const val PRESSED_FRONT_RATIO = 0.3

        /** Distance of the top of the lowest label to the front edge, and between the two labels. */
        const val LABEL_BOTTOM = 18.0
        const val LABEL_LINE = 16.0
    }
}
