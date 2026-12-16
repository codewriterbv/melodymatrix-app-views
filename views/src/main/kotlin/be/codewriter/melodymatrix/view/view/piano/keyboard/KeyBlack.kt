package be.codewriter.melodymatrix.view.view.piano.keyboard

import be.codewriter.melodymatrix.view.definition.Note
import be.codewriter.melodymatrix.view.view.piano.data.PianoConfiguration
import javafx.animation.Interpolator
import javafx.animation.KeyFrame
import javafx.animation.KeyValue
import javafx.animation.Timeline
import javafx.beans.property.SimpleDoubleProperty
import javafx.scene.layout.Region
import javafx.scene.paint.Color
import javafx.scene.paint.CycleMethod
import javafx.scene.paint.LinearGradient
import javafx.scene.paint.Stop
import javafx.scene.shape.Rectangle
import javafx.util.Duration

/**
 * Visual representation of a black (sharp/flat) piano key.
 *
 * Drawn the way a real black key is seen from above: the [body] with its sides, the [top] surface the finger touches
 * and, below that, the [front] slope that catches the light. A pressed key goes down, so less of its front slope is
 * seen. All shades are derived from [PianoConfiguration.pianoBlackKeyColor] or, while pressed,
 * [PianoConfiguration.pianoBlackKeyActiveColor]; [PianoConfiguration.pianoBlackKeyDepth] sets the height of the
 * front slope, with 0 giving flat keys.
 *
 * @param config Observable configuration providing key colours
 * @param note   The musical note this key represents
 * @param x      The horizontal position of the key's left edge in keyboard coordinates
 * @param dims   The calculated pixel dimensions for this keyboard's keys
 * @see Key
 * @see KeyWhite
 * @see KeyboardView
 */
class KeyBlack(
    val config: PianoConfiguration,
    val note: Note,
    val x: Double,
    val dims: KeyDimensions
) : Region(), Key {

    private var pressed = false

    /** Visible height of the front slope. */
    private val frontHeight = SimpleDoubleProperty()
    private var pressAnimation: Timeline? = null

    private val body = Rectangle(dims.blackKeyWidth, dims.blackKeyHeight).apply {
        arcWidth = CORNER
        arcHeight = CORNER
    }

    private val sideWidth = (dims.blackKeyWidth * 0.1).coerceIn(0.8, 3.0)

    private val top = Rectangle(dims.blackKeyWidth - 2 * sideWidth, 0.0).apply {
        this.x = sideWidth
        arcWidth = CORNER
        arcHeight = CORNER
        heightProperty().bind(frontHeight.negate().add(dims.blackKeyHeight - 1.0))
    }

    private val front = Rectangle(dims.blackKeyWidth - 2 * sideWidth, 0.0).apply {
        this.x = sideWidth
        yProperty().bind(top.heightProperty())
        heightProperty().bind(frontHeight)
    }

    init {
        children.addAll(body, front, top)
        frontHeight.set(targetFrontHeight())
        paint()

        config.pianoBlackKeyColor.addListener { _, _, _ -> paint() }
        config.pianoBlackKeyActiveColor.addListener { _, _, _ -> paint() }
        config.pianoBlackKeyDepth.addListener { _, _, _ -> animate() }
    }

    /**
     * Returns the [Note] associated with this key.
     */
    override fun note(): Note {
        return note
    }

    /**
     * Returns the X position of this key's left edge in keyboard coordinates.
     */
    override fun keyX(): Double {
        return x
    }

    /**
     * Updates the key's visual state.
     *
     * @param pressed True to show the key as pressed, in the active colour
     */
    override fun update(pressed: Boolean) {
        this.pressed = pressed
        paint()
        animate()
    }

    private fun targetFrontHeight(): Double {
        val full = dims.blackKeyHeight * FRONT_RATIO * config.pianoBlackKeyDepth.value.coerceIn(0.0, 2.0)
        return if (pressed) full * PRESSED_FRONT_RATIO else full
    }

    private fun animate() {
        pressAnimation?.stop()
        pressAnimation = Timeline(
            KeyFrame(
                Duration.millis(if (pressed) 40.0 else 110.0),
                KeyValue(frontHeight, targetFrontHeight(), Interpolator.EASE_OUT)
            )
        ).apply { play() }
    }

    private fun paint() {
        val color = if (pressed) config.pianoBlackKeyActiveColor.value else config.pianoBlackKeyColor.value
        fun lighter(amount: Double) = color.interpolate(Color.WHITE, amount)

        body.fill = color
        top.fill = gradient(lighter(0.04), lighter(0.16))
        front.fill = gradient(lighter(0.38), lighter(0.14))
    }

    private fun gradient(from: Color, to: Color) =
        LinearGradient(0.0, 0.0, 0.0, 1.0, true, CycleMethod.NO_CYCLE, Stop(0.0, from), Stop(1.0, to))

    private companion object {
        const val CORNER = 4.0

        /** Height of the front slope of a key at depth 1, as part of the key height. */
        const val FRONT_RATIO = 0.08

        /** How much of the front slope is still seen on a pressed key. */
        const val PRESSED_FRONT_RATIO = 0.3
    }
}
