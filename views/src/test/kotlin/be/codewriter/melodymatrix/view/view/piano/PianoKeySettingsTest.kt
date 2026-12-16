package be.codewriter.melodymatrix.view.view.piano

import be.codewriter.melodymatrix.view.data.SettingStorage
import be.codewriter.melodymatrix.view.helper.SettingHelper
import be.codewriter.melodymatrix.view.license.LicenseStatus
import be.codewriter.melodymatrix.view.view.piano.keyboard.Key
import be.codewriter.melodymatrix.view.view.piano.keyboard.KeyBlack
import be.codewriter.melodymatrix.view.view.piano.keyboard.KeyWhite
import javafx.application.Platform
import javafx.scene.Node
import javafx.scene.Parent
import javafx.scene.Scene
import javafx.scene.control.Button
import javafx.scene.control.ColorPicker
import javafx.scene.control.Label
import javafx.scene.control.ScrollPane
import javafx.scene.control.Slider
import javafx.scene.input.MouseButton
import javafx.scene.input.MouseEvent
import javafx.scene.input.PickResult
import javafx.scene.paint.Color
import javafx.scene.shape.Shape
import javafx.stage.Stage
import javafx.stage.Window
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * The "Piano Keys" settings of both piano views, operated the way the user does: through the button in the top bar
 * and the controls of the dialog. Runs on JavaFX' headless platform, so no display is needed.
 */
class PianoKeySettingsTest {

    private class InMemorySettings : SettingHelper {
        val values = mutableMapOf<String, String>()
        private val listeners = CopyOnWriteArrayList<SettingStorage.ChangeListener>()

        override fun get(key: String) = values[key] ?: ""
        override fun put(key: String, value: String) {
            if (values.put(key, value) != value) listeners.forEach { it.onChanged(key, value) }
        }

        override fun addChangeListener(listener: SettingStorage.ChangeListener) {
            listeners.add(listener)
        }

        override fun removeChangeListener(listener: SettingStorage.ChangeListener) {
            listeners.remove(listener)
        }

        override fun getBoolean(key: String, defaultValue: Boolean) = get(key).toBooleanStrictOrNull() ?: defaultValue
        override fun putBoolean(key: String, value: Boolean) = put(key, value.toString())
        override fun getInt(key: String, defaultValue: Int) = get(key).toIntOrNull() ?: defaultValue
        override fun putInt(key: String, value: Int) = put(key, value.toString())
        override fun getDouble(key: String, defaultValue: Double) = get(key).toDoubleOrNull() ?: defaultValue
        override fun putDouble(key: String, value: Double) = put(key, value.toString())
        override fun <E : Enum<E>> getEnum(key: String, enumType: Class<E>, defaultValue: E) =
            enumType.enumConstants.firstOrNull { it.name == get(key) } ?: defaultValue

        override fun <E : Enum<E>> putEnum(key: String, value: E) = put(key, value.name)
        override fun getSettingsFile() = java.io.File("unused")
    }

    @Test
    fun `key settings of the piano with effects change its keys`() {
        val settings = InMemorySettings()
        checkKeySettings("view.piano.effects", settings) {
            PianoWithEffectsView(LicenseStatus(), false, settings).rootNode
        }
    }

    @Test
    fun `key settings of the simple piano change its keys`() {
        val settings = InMemorySettings()
        checkKeySettings("view.piano.simple", settings) { PianoSimpleView(settings).rootNode }
    }

    @Test
    fun `sliding with the button held down plays each key and releases the previous one`() = onFx {
        val notes = mutableListOf<String>()
        val view = PianoSimpleView(InMemorySettings())
        view.noteEventListener = be.codewriter.melodymatrix.view.event.NoteEventListener { note, on ->
            notes += (if (on) "+" else "-") + note.name
        }
        val keys = all(view.rootNode).filterIsInstance<KeyWhite>()
        val keyboard = keys.first().parent

        fun mouse(type: javafx.event.EventType<MouseEvent>, over: Node) = keyboard.fireEvent(
            MouseEvent(
                type, 0.0, 0.0, 0.0, 0.0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, false,
                PickResult(over, 0.0, 0.0)
            )
        )
        mouse(MouseEvent.MOUSE_PRESSED, keys[0])
        mouse(MouseEvent.MOUSE_DRAGGED, keys[0])
        mouse(MouseEvent.MOUSE_DRAGGED, keys[1])
        mouse(MouseEvent.MOUSE_DRAGGED, view.rootNode)
        mouse(MouseEvent.MOUSE_DRAGGED, keys[0])
        mouse(MouseEvent.MOUSE_RELEASED, keys[0])

        assertEquals(listOf("+C3", "-C3", "+D3", "-D3", "+C3", "-C3"), notes)
    }

    @Test
    fun `a key that was played looks like before`() = onFx {
        val keys = all(PianoSimpleView(InMemorySettings()).rootNode)
        listOf(keys.filterIsInstance<KeyWhite>().first(), keys.filterIsInstance<KeyBlack>().first()).forEach { key ->
            fun colors() = all(key as Node).filterIsInstance<Shape>().map { it.fill }

            val before = colors()
            (key as Key).update(true)
            assertNotEquals(before, colors(), "pressed")
            (key as Key).update(false)
            assertEquals(before, colors(), "released")
        }
    }

    private fun checkKeySettings(prefix: String, settings: InMemorySettings, view: () -> Node) = onFx {
        val root = view() as Parent
        val stage = Stage().apply {
            scene = Scene(root, 1200.0, 700.0)
            show()
        }
        try {
            all(root).filterIsInstance<Button>().single { it.text == "Piano Keys" }.fire()
            val dialog = Window.getWindows().filterIsInstance<Stage>().single { it !== stage && it.owner === stage }
            try {
                val controls = all(dialog.scene.root)
                // in the order of the dialog: white, white active, black, black active, note name
                val colors = controls.filterIsInstance<ColorPicker>()
                val fontSize = controls.filterIsInstance<Slider>().last()
                assertEquals(5.0, fontSize.min, "smallest label font size")
                assertEquals(13.0, fontSize.max, "largest label font size")

                colors[0].value = Color.LIME
                fontSize.value = 12.0

                val key = all(all(root).filterIsInstance<KeyWhite>().first())
                assertEquals(Color.LIME, key.filterIsInstance<Shape>().first { it.fill == Color.LIME }.fill)
                key.filterIsInstance<Label>().forEach { assertEquals(12.0, it.font.size) }
                assertEquals(Color.LIME.toString(), settings.get("$prefix.pianoWhiteKeyColor"))
                assertEquals("12.0", settings.get("$prefix.pianoKeyNameFontSize"))
            } finally {
                dialog.close()
            }
        } finally {
            stage.close()
        }
    }

    private fun all(node: Node): List<Node> = listOf(node) + when (node) {
        // the content of a ScrollPane only becomes its child once the skin exists
        is ScrollPane -> node.content?.let { all(it) } ?: emptyList()
        is Parent -> node.childrenUnmodifiable.flatMap { all(it) }
        else -> emptyList()
    }

    private fun onFx(block: () -> Unit) {
        val result = CompletableFuture<Unit>()
        Platform.runLater {
            try {
                block()
                result.complete(Unit)
            } catch (t: Throwable) {
                result.completeExceptionally(t)
            }
        }
        result.get(1, TimeUnit.MINUTES)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun startToolkit() {
            System.setProperty("glass.platform", "Headless")
            System.setProperty("prism.order", "sw")
            try {
                Platform.startup { }
            } catch (_: IllegalStateException) {
                // already started by another test
            }
            Platform.setImplicitExit(false)
        }
    }
}
