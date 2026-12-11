package be.codewriter.melodymatrix.view.view.piano.scene

import javafx.scene.paint.Color
import javafx.scene.paint.Stop
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class PianoParticlePaintTest {

    @Test
    fun `reuses an opaque spark colour across frames`() {
        val color = Color.CORNFLOWERBLUE

        assertSame(color, particleFillColor(color))
    }

    @Test
    fun `spark paint takes only RGB from the configured colour`() {
        val transparentColor = Color.color(0.25, 0.5, 0.75, 0.2)

        assertEquals(Color.color(0.25, 0.5, 0.75), particleFillColor(transparentColor))
    }

    @Test
    fun `cloud layers keep their opacity falloff and share the transparent stop`() {
        val color = Color.CORNFLOWERBLUE
        val transparentStop = Stop(1.0, Color.color(color.red, color.green, color.blue, 0.0))
        val innerAlpha = 0.12 * 0.46
        val outerAlpha = 0.12 * 0.16

        val inner = cloudGradientStops(color, innerAlpha, transparentStop)
        val outer = cloudGradientStops(color, outerAlpha, transparentStop)

        assertEquals(listOf(0.0, 0.45, 1.0), inner.map { it.offset })
        assertEquals(innerAlpha * 1.05, inner[0].color.opacity, absoluteTolerance = 1e-8)
        assertEquals(innerAlpha * 0.45, inner[1].color.opacity, absoluteTolerance = 1e-8)
        assertEquals(outerAlpha * 1.05, outer[0].color.opacity, absoluteTolerance = 1e-8)
        assertSame(transparentStop, inner[2])
        assertSame(transparentStop, outer[2])
    }
}
