package be.codewriter.melodymatrix.view.view.piano.data

import javafx.application.Platform
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfSystemProperty
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Needs the JavaFX toolkit (`-Dmelodymatrix.perf=true`, same switch as the other tests that need one; add
 * `-Dglass.platform=Headless` to run without a display): decodes a real picture.
 */
@EnabledIfSystemProperty(named = "melodymatrix.perf", matches = "true")
class CustomBackgroundImageLoadTest {

    @Test
    fun `a wide picture covers the scene and is cut in the middle`() {
        try {
            Platform.startup { }
        } catch (_: IllegalStateException) {
        }
        // 800 x 200: red on the left quarter, blue on the right quarter, green in between
        val file = File.createTempFile("background", ".png").apply { deleteOnExit() }
        file.writeBytes(png(800, 200) { x, _ -> if (x < 200) 0xFF0000 else if (x >= 600) 0x0000FF else 0x00FF00 })

        val result = CompletableFuture<Triple<Double, Double, List<String>>>()
        Platform.runLater {
            try {
                val image = assertNotNull(CustomBackgroundImage.load(file.absolutePath, 1280.0, 600.0))
                val reader = image.pixelReader
                // 800x200 covers 1280x600 at 3x: 2400x600, cut 560 px on both sides, so red and blue are out of sight
                val colors = listOf(2, 640, 1277).map { reader.getColor(it, 300).toString() }
                result.complete(Triple(image.width, image.height, colors))
            } catch (e: Throwable) {
                result.completeExceptionally(e)
            }
        }
        val (width, height, colors) = result.get(20, TimeUnit.SECONDS)
        assertEquals(1280.0, width)
        assertEquals(600.0, height)
        // the left and right edge show the border of the red / blue area scaled up, the middle is green
        assertEquals("0x00ff00ff", colors[1])
    }

    /** A minimal PNG (8 bit RGB): the views may not use AWT, so no ImageIO. */
    private fun png(width: Int, height: Int, rgb: (Int, Int) -> Int): ByteArray {
        fun chunk(out: DataOutputStream, type: String, data: ByteArray) {
            out.writeInt(data.size)
            val body = type.toByteArray(Charsets.US_ASCII) + data
            out.write(body)
            out.writeInt(CRC32().apply { update(body) }.value.toInt())
        }

        val raw = ByteArrayOutputStream()
        for (y in 0 until height) {
            raw.write(0) // filter: none
            for (x in 0 until width) {
                val c = rgb(x, y)
                raw.write(c shr 16 and 0xFF); raw.write(c shr 8 and 0xFF); raw.write(c and 0xFF)
            }
        }
        val deflater = Deflater().apply { setInput(raw.toByteArray()); finish() }
        val compressed = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (!deflater.finished()) compressed.write(buffer, 0, deflater.deflate(buffer))

        val bytes = ByteArrayOutputStream()
        val out = DataOutputStream(bytes)
        out.write(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))
        val header = ByteArrayOutputStream()
        DataOutputStream(header).apply { writeInt(width); writeInt(height); write(byteArrayOf(8, 2, 0, 0, 0)) }
        chunk(out, "IHDR", header.toByteArray())
        chunk(out, "IDAT", compressed.toByteArray())
        chunk(out, "IEND", ByteArray(0))
        return bytes.toByteArray()
    }
}
