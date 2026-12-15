package be.codewriter.melodymatrix.view.view.piano.data

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CustomBackgroundImageTest {

    @Test
    fun `a wide picture is scaled to the height and cut left and right`() {
        val (w, h) = CustomBackgroundImage.coverSize(4000.0, 1000.0, 1200.0, 600.0)
        assertEquals(2400.0, w)
        assertEquals(600.0, h)
        assertEquals(Pair(600, 0), CustomBackgroundImage.cropOrigin(w, h, 1200.0, 600.0))
    }

    @Test
    fun `a tall picture is scaled to the width and cut top and bottom`() {
        val (w, h) = CustomBackgroundImage.coverSize(1000.0, 3000.0, 1200.0, 600.0)
        assertEquals(1200.0, w)
        assertEquals(3600.0, h)
        assertEquals(Pair(0, 1500), CustomBackgroundImage.cropOrigin(w, h, 1200.0, 600.0))
    }

    @Test
    fun `a small picture is scaled up to cover the scene`() {
        val (w, h) = CustomBackgroundImage.coverSize(100.0, 50.0, 1200.0, 600.0)
        assertEquals(1200.0, w)
        assertEquals(600.0, h)
        assertEquals(Pair(0, 0), CustomBackgroundImage.cropOrigin(w, h, 1200.0, 600.0))
    }

    @Test
    fun `a picture with the ratio of the scene is not cut`() {
        val (w, h) = CustomBackgroundImage.coverSize(1920.0, 960.0, 1200.0, 600.0)
        assertEquals(1200.0, w)
        assertEquals(600.0, h)
    }

    @Test
    fun `a file that does not exist gives no image`() {
        assertNull(CustomBackgroundImage.load("/no/such/folder/background.png", 1200.0, 600.0))
    }
}
