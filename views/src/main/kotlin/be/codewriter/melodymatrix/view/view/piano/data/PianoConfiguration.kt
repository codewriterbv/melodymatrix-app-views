package be.codewriter.melodymatrix.view.view.piano.data

import be.codewriter.melodymatrix.view.helper.SettingHelper
import be.codewriter.melodymatrix.view.data.SettingStorage
import javafx.beans.property.SimpleBooleanProperty
import javafx.beans.property.SimpleDoubleProperty
import javafx.beans.property.SimpleIntegerProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.property.SimpleStringProperty
import javafx.scene.paint.Color

/**
 * Observable configuration model for the piano visualizer stage.
 *
 * All properties are JavaFX observable so that UI controls in the settings accordion
 * (background, key colours, effects) can bind to them directly. Changes made in the
 * settings panel are automatically reflected in the piano scene and keyboard view.
 */
class PianoConfiguration(
    val viewName: String,
    private val settings: SettingHelper? = null
) {
    /** Enables extra debug information in the piano view. */
    var showDebugInfo = SimpleBooleanProperty(true)

    // Piano Key settings
    /** Fill color for idle white keys. */
    var pianoWhiteKeyColor = SimpleObjectProperty(Color.WHITE)

    /** Fill color for pressed white keys. */
    var pianoWhiteKeyActiveColor = SimpleObjectProperty(Color.web("#4d66cc"))

    /** Intensity multiplier for white-key 3D press depth (0.0 = off, 2.0 = strong). */
    var pianoWhiteKeyDepth = SimpleDoubleProperty(1.0)

    /** Fill color for idle black keys. */
    var pianoBlackKeyColor = SimpleObjectProperty(Color.BLACK)

    /** Fill color for pressed black keys. */
    var pianoBlackKeyActiveColor = SimpleObjectProperty(Color.web("#e64d4d"))

    /** Intensity multiplier for black-key 3D depth and bevel contrast (0.0 = off, 2.0 = strong). */
    var pianoBlackKeyDepth = SimpleDoubleProperty(1.0)

    /** Text color used for key labels (note names). */
    var pianoKeyNameColor = SimpleObjectProperty(Color.BLACK)

    /** Font size (in points) for key name labels. */
    var pianoKeyNameFontSize = SimpleDoubleProperty(11.0)

    /** Shows or hides key labels on the keyboard. */
    var pianoKeyNameVisible = SimpleBooleanProperty(false)

    /** Shows or hides solfège labels (Do, Re, Mi…) on white keys. */
    var pianoKeySolfegeVisible = SimpleBooleanProperty(false)

    /** Shows the key labels only on the keys that are pressed, instead of on all keys. */
    var pianoKeyNameOnlyWhenPressed = SimpleBooleanProperty(false)

    // Background settings
    /** Solid background color behind particles and keyboard. */
    var backgroundColor = SimpleObjectProperty(Color.BLACK)

    /** Enables rendering of the selected background image. */
    var backgroundImageEnabled = SimpleBooleanProperty(false)

    /** Selected background image preset. */
    var backgroundImage = SimpleObjectProperty(PianoBackgroundImage.ABSTRACT_1)

    /**
     * Path of an image file chosen by the user. When it is not empty (and the file can be read) it is shown
     * instead of the [backgroundImage] preset; empty means "use the preset".
     */
    var backgroundCustomImagePath = SimpleStringProperty("")

    /** Background image opacity from 0.0 (transparent) to 1.0 (opaque). */
    var backgroundImageTransparency = SimpleDoubleProperty(1.0)

    // Logo settings
    /** Horizontal position of the logo in pixels from the left edge. */
    var logoLeft = SimpleDoubleProperty(10.0)

    /** Vertical position of the logo in pixels from the top edge. */
    var logoTop = SimpleDoubleProperty(10.0)

    /** Logo opacity from 0.0 (transparent) to 1.0 (opaque). */
    var logoTransparency = SimpleDoubleProperty(1.0)

    /** Shows or hides the logo overlay. */
    var logoVisible = SimpleBooleanProperty(true)

    /** Rendered logo width in pixels (height keeps image ratio). */
    var logoWidth = SimpleDoubleProperty(300.0)

    // Fireworks settings
    /** Enables the fireworks effect triggered by note events. */
    var fireworksEnabled = SimpleBooleanProperty(false)

    /** Fixed fireworks color when random mode is disabled. */
    var fireworksColor = SimpleObjectProperty(Color.RED)

    /** Uses randomized fireworks colors instead of [fireworksColor]. */
    var fireworksRandomColor = SimpleBooleanProperty(true)

    /** Base spread radius for fireworks particles. */
    var fireworksRadius = SimpleDoubleProperty(5.0)

    /** Number of particles emitted per fireworks burst. */
    var fireworksNumberOfParticles = SimpleIntegerProperty(80)

    /** Size of each fireworks particle in pixels. */
    var fireworksParticleSize = SimpleDoubleProperty(5.0)

    /** Number of particles used for the fireworks launch tail. */
    var fireworksTailNumberOfParticles = SimpleIntegerProperty(10)

    /** Vertical launch height multiplier before explosion. */
    var fireworksLaunchHeightMultiplier = SimpleDoubleProperty(1.0)

    /** Additional upward lift multiplier for fireworks motion. */
    var fireworksLiftMultiplier = SimpleDoubleProperty(1.0)

    /** Fireworks explosion pattern shape. */
    var fireworksExplosionType = SimpleObjectProperty(FireworksExplosionType.CLASSIC)

    // Explosion settings
    /** Enables radial explosion particles on note events. */
    var explosionEnabled = SimpleBooleanProperty(true)

    /** Fixed explosion color when random mode is disabled. */
    var explosionColor = SimpleObjectProperty(Color.YELLOW)

    /** Uses randomized explosion colors instead of [explosionColor]. */
    var explosionRandomColor = SimpleBooleanProperty(false)

    /** Base explosion radius for particle spread. */
    var explosionRadius = SimpleDoubleProperty(5.0)

    /** Number of particles emitted per explosion. */
    var explosionNumberOfParticles = SimpleIntegerProperty(80)

    /** Size of each explosion particle in pixels. */
    var explosionParticleSize = SimpleDoubleProperty(5.0)

    /** Additional upward lift multiplier for explosion particles. */
    var explosionLiftMultiplier = SimpleDoubleProperty(1.0)

    /** Number of trailing particles emitted with each explosion. */
    var explosionTailNumberOfParticles = SimpleIntegerProperty(10)

    // Cloud settings
    /** Enables clouds/smoke rendered above the keys. */
    var cloudEnabled = SimpleBooleanProperty(true)

    /** Cloud color used as the default/idle tone. */
    var cloudColorStart = SimpleObjectProperty(Color.RED)

    /** Cloud color blend target when notes are active nearby. */
    var cloudColorEnd = SimpleObjectProperty(Color.YELLOW)

    /** Number of cloud particles seeded across the keyboard. */
    var cloudParticleCount = SimpleIntegerProperty(32)

    /** Nominal cloud blob size (actual size varies ±40% around this value). */
    var cloudParticleSize = SimpleDoubleProperty(160.0)

    /** Maximum horizontal drift speed in pixels/second. */
    var cloudDriftSpeed = SimpleDoubleProperty(22.0)

    /** Vertical wobble amplitude in pixels. */
    var cloudWobbleAmplitude = SimpleDoubleProperty(15.0)

    /** Base opacity of cloud particles (actual opacity varies ±50% around this value). */
    var cloudOpacity = SimpleDoubleProperty(0.12)

    /** X-radius around a pressed key within which new particles are spawned. */
    var cloudSpawnRadius = SimpleDoubleProperty(160.0)

    // Particle Cloud settings
    /** Enables the swirling particle cloud effect triggered on note events. */
    var particlesEnabled = SimpleBooleanProperty(false)

    /** Fixed particle cloud colour when [particlesRandomColor] is false. */
    var particlesColor = SimpleObjectProperty(Color.CYAN)

    /** Uses randomised colours instead of [particlesColor]. */
    var particlesRandomColor = SimpleBooleanProperty(true)

    /** Total number of particles spawned per key press. */
    var particlesParticleCount = SimpleIntegerProperty(300)

    /** Base diameter of each particle; actual size is 10–28 % of this value. */
    var particlesParticleSize = SimpleDoubleProperty(5.0)

    /** Horizontal radius of the spawn zone around the key centre. */
    var particlesSpreadRadius = SimpleDoubleProperty(50.0)

    /** Base upward speed in px/s; actual speed varies ±40 % per particle. */
    var particlesUpSpeed = SimpleDoubleProperty(130.0)

    /** Tangential speed in px/s that creates the rotational swirl. */
    var particlesSwirlSpeed = SimpleDoubleProperty(45.0)

    /** Additional vertical lift multiplier (0.6–1.8). */
    var particlesLiftMultiplier = SimpleDoubleProperty(1.0)

    // Note-block (Synthesia-style) settings
    /** Enables note blocks; playback renders falling blocks and live input renders rising blocks. */
    var noteBlocksEnabled = SimpleBooleanProperty(false)

    /**
     * Look-ahead / trail window in seconds.
     * Controls how far in advance falling blocks appear and how quickly rising blocks scroll upward.
     * Internally converted to pixels/second = PIANO_BACKGROUND_HEIGHT / lookAheadSeconds.
     */
    var noteBlockLookAheadSeconds = SimpleDoubleProperty(3.0)

    /** How note blocks are coloured (fixed / velocity / channel). */
    var noteBlockColorMode = SimpleObjectProperty(NoteBlockColorMode.FIXED)

    /** Colour used when [noteBlockColorMode] is [NoteBlockColorMode.FIXED]. */
    var noteBlockFixedColor = SimpleObjectProperty(Color.web("#4d66cc"))

    /** Low-velocity colour used when [noteBlockColorMode] is [NoteBlockColorMode.BY_VELOCITY]. */
    var noteBlockLowVelocityColor = SimpleObjectProperty(Color.web("#2e7dff"))

    /** High-velocity colour used when [noteBlockColorMode] is [NoteBlockColorMode.BY_VELOCITY]. */
    var noteBlockHighVelocityColor = SimpleObjectProperty(Color.web("#ff3b3b"))

    /** Corner radius (px) applied to each block. */
    var noteBlockCornerRadius = SimpleDoubleProperty(6.0)

    /** Fill opacity for note blocks (0.3–1.0). */
    var noteBlockOpacity = SimpleDoubleProperty(0.9)

    /** Whether to draw a stroke outline around each block. */
    var noteBlockOutlineEnabled = SimpleBooleanProperty(true)

    /** Outline colour used when [noteBlockOutlineEnabled] is true. */
    var noteBlockOutlineColor = SimpleObjectProperty(Color.WHITE)

    /** Outline stroke width in pixels. */
    var noteBlockOutlineWidth = SimpleDoubleProperty(1.0)

    fun restoreSettings() {
        val settings = settings ?: return
        settings.bindBoolean(showDebugInfo, registryKey("showDebugInfo"))

        settings.bindColor(pianoWhiteKeyColor, registryKey("pianoWhiteKeyColor"))
        settings.bindColor(pianoWhiteKeyActiveColor, registryKey("pianoWhiteKeyActiveColor"))
        settings.bindDouble(pianoWhiteKeyDepth, registryKey("pianoWhiteKeyDepth"))
        settings.bindColor(pianoBlackKeyColor, registryKey("pianoBlackKeyColor"))
        settings.bindColor(pianoBlackKeyActiveColor, registryKey("pianoBlackKeyActiveColor"))
        settings.bindDouble(pianoBlackKeyDepth, registryKey("pianoBlackKeyDepth"))
        settings.bindColor(pianoKeyNameColor, registryKey("pianoKeyNameColor"))
        settings.bindDouble(pianoKeyNameFontSize, registryKey("pianoKeyNameFontSize"))
        settings.bindBoolean(pianoKeyNameVisible, registryKey("pianoKeyNameVisible"))
        settings.bindBoolean(pianoKeySolfegeVisible, registryKey("pianoKeySolfegeVisible"))
        settings.bindBoolean(pianoKeyNameOnlyWhenPressed, registryKey("pianoKeyNameOnlyWhenPressed"))

        settings.bindColor(backgroundColor, registryKey("backgroundColor"))
        settings.bindBoolean(backgroundImageEnabled, registryKey("backgroundImageEnabled"))
        settings.bindEnum(backgroundImage, registryKey("backgroundImage"), PianoBackgroundImage::class.java)
        settings.bindString(backgroundCustomImagePath, registryKey("backgroundCustomImagePath"))
        settings.bindDouble(backgroundImageTransparency, registryKey("backgroundImageTransparency"))

        settings.bindDouble(logoLeft, registryKey("logoLeft"))
        settings.bindDouble(logoTop, registryKey("logoTop"))
        settings.bindDouble(logoTransparency, registryKey("logoTransparency"))
        settings.bindBoolean(logoVisible, registryKey("logoVisible"))
        settings.bindDouble(logoWidth, registryKey("logoWidth"))

        settings.bindBoolean(fireworksEnabled, registryKey("fireworksEnabled"))
        settings.bindColor(fireworksColor, registryKey("fireworksColor"))
        settings.bindBoolean(fireworksRandomColor, registryKey("fireworksRandomColor"))
        settings.bindDouble(fireworksRadius, registryKey("fireworksRadius"))
        settings.bindInt(fireworksNumberOfParticles, registryKey("fireworksNumberOfParticles"))
        settings.bindDouble(fireworksParticleSize, registryKey("fireworksParticleSize"))
        settings.bindInt(fireworksTailNumberOfParticles, registryKey("fireworksTailNumberOfParticles"))
        settings.bindDouble(fireworksLaunchHeightMultiplier, registryKey("fireworksLaunchHeightMultiplier"))
        settings.bindDouble(fireworksLiftMultiplier, registryKey("fireworksLiftMultiplier"))
        settings.bindEnum(
            fireworksExplosionType,
            registryKey("fireworksExplosionType"),
            FireworksExplosionType::class.java
        )

        settings.bindBoolean(explosionEnabled, registryKey("explosionEnabled"))
        settings.bindColor(explosionColor, registryKey("explosionColor"))
        settings.bindBoolean(explosionRandomColor, registryKey("explosionRandomColor"))
        settings.bindDouble(explosionRadius, registryKey("explosionRadius"))
        settings.bindInt(explosionNumberOfParticles, registryKey("explosionNumberOfParticles"))
        settings.bindDouble(explosionParticleSize, registryKey("explosionParticleSize"))
        settings.bindDouble(explosionLiftMultiplier, registryKey("explosionLiftMultiplier"))
        settings.bindInt(explosionTailNumberOfParticles, registryKey("explosionTailNumberOfParticles"))

        settings.bindBoolean(particlesEnabled, registryKey("particlesEnabled"))
        settings.bindColor(particlesColor, registryKey("particlesColor"))
        settings.bindBoolean(particlesRandomColor, registryKey("particlesRandomColor"))
        settings.bindInt(particlesParticleCount, registryKey("particlesParticleCount"))
        settings.bindDouble(particlesParticleSize, registryKey("particlesParticleSize"))
        settings.bindDouble(particlesSpreadRadius, registryKey("particlesSpreadRadius"))
        settings.bindDouble(particlesUpSpeed, registryKey("particlesUpSpeed"))
        settings.bindDouble(particlesSwirlSpeed, registryKey("particlesSwirlSpeed"))
        settings.bindDouble(particlesLiftMultiplier, registryKey("particlesLiftMultiplier"))

        settings.bindBoolean(cloudEnabled, registryKey("cloudEnabled"))
        settings.bindColor(cloudColorStart, registryKey("cloudColorStart"))
        settings.bindColor(cloudColorEnd, registryKey("cloudColorEnd"))
        settings.bindInt(cloudParticleCount, registryKey("cloudParticleCount"))
        settings.bindDouble(cloudParticleSize, registryKey("cloudParticleSize"))
        settings.bindDouble(cloudDriftSpeed, registryKey("cloudDriftSpeed"))
        settings.bindDouble(cloudWobbleAmplitude, registryKey("cloudWobbleAmplitude"))
        settings.bindDouble(cloudOpacity, registryKey("cloudOpacity"))
        settings.bindDouble(cloudSpawnRadius, registryKey("cloudSpawnRadius"))

        noteBlocksEnabled.set(resolveNoteBlocksEnabled(settings, viewName))
        settings.bindBoolean(noteBlocksEnabled, registryKey("noteBlocksEnabled"))
        settings.bindDouble(noteBlockLookAheadSeconds, registryKey("noteBlockLookAheadSeconds"))
        settings.bindEnum(noteBlockColorMode, registryKey("noteBlockColorMode"), NoteBlockColorMode::class.java)
        settings.bindColor(noteBlockFixedColor, registryKey("noteBlockFixedColor"))
        settings.bindColor(noteBlockLowVelocityColor, registryKey("noteBlockLowVelocityColor"))
        settings.bindColor(noteBlockHighVelocityColor, registryKey("noteBlockHighVelocityColor"))
        settings.bindDouble(noteBlockCornerRadius, registryKey("noteBlockCornerRadius"))
        settings.bindDouble(noteBlockOpacity, registryKey("noteBlockOpacity"))
        settings.bindBoolean(noteBlockOutlineEnabled, registryKey("noteBlockOutlineEnabled"))
        settings.bindColor(noteBlockOutlineColor, registryKey("noteBlockOutlineColor"))
        settings.bindDouble(noteBlockOutlineWidth, registryKey("noteBlockOutlineWidth"))
    }

    private fun registryKey(name: String): String = "view.piano.$viewName.$name"

    companion object {
        internal fun resolveNoteBlocksEnabled(settings: SettingStorage, viewName: String): Boolean {
            fun key(name: String): String = "view.piano.$viewName.$name"

            // Backward-compatible migration: old configs stored separate falling/rising toggles.
            val legacyBlocksEnabled =
                settings.getBoolean(key("fallingBlocksEnabled"), false) ||
                        settings.getBoolean(key("risingBlocksEnabled"), false)
            return settings.getBoolean(key("noteBlocksEnabled"), legacyBlocksEnabled)
        }
    }

}