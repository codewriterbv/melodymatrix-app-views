package be.codewriter.melodymatrix.view.view.piano.data

import javafx.scene.image.Image
import javafx.scene.image.WritableImage
import org.apache.logging.log4j.LogManager
import java.io.File
import kotlin.math.ceil
import kotlin.math.max

/**
 * Loads an image chosen by the user as background of the piano scene.
 *
 * The scene has a fixed size and the picture has any size, so the image is scaled until it covers the whole scene
 * (keeping its aspect ratio) and the overflow is cut off equally on both sides, like CSS `background-size: cover`.
 * The result is always exactly the size of the scene, so the canvas can draw it like a preset.
 */
object CustomBackgroundImage {
    private val logger = LogManager.getLogger(CustomBackgroundImage::class.java)

    /** File extensions the file chooser offers (what JavaFX can decode). */
    val EXTENSIONS = listOf("png", "jpg", "jpeg", "gif", "bmp")

    /** Size at which an image of [imageWidth] x [imageHeight] covers [width] x [height], aspect ratio kept. */
    internal fun coverSize(imageWidth: Double, imageHeight: Double, width: Double, height: Double): Pair<Double, Double> {
        val scale = max(width / imageWidth, height / imageHeight)
        return Pair(ceil(imageWidth * scale), ceil(imageHeight * scale))
    }

    /** Top-left corner of the [width] x [height] part cut from the middle of an image of the covering size. */
    internal fun cropOrigin(coveredWidth: Double, coveredHeight: Double, width: Double, height: Double): Pair<Int, Int> =
        Pair(max(0.0, (coveredWidth - width) / 2).toInt(), max(0.0, (coveredHeight - height) / 2).toInt())

    /**
     * @return the image scaled and cropped to exactly [width] x [height], or `null` when [path] is not a readable image
     * (moved or deleted file, unsupported format): the caller then falls back on a preset.
     */
    fun load(path: String, width: Double, height: Double): Image? {
        val file = File(path)
        if (!file.isFile) {
            logger.warn("Custom background image {} does not exist (any more), using the preset", path)
            return null
        }
        return try {
            val url = file.toURI().toString()
            // Decoded at most at scene size, and only to learn the aspect ratio of the picture
            val probe = Image(url, width, height, true, true)
            if (probe.isError || probe.width <= 0.0 || probe.height <= 0.0) {
                logger.warn("Custom background image {} cannot be read: {}", path, probe.exception?.message)
                return null
            }
            val (coverWidth, coverHeight) = coverSize(probe.width, probe.height, width, height)
            val scaled = Image(url, coverWidth, coverHeight, false, true)
            if (scaled.isError) {
                logger.warn("Custom background image {} cannot be read: {}", path, scaled.exception?.message)
                return null
            }
            if (scaled.width < width || scaled.height < height) {
                // rounding by the decoder: better a slightly stretched picture than a gap
                return Image(url, width, height, false, true)
            }
            val (cropLeft, cropTop) = cropOrigin(scaled.width, scaled.height, width, height)
            val result = WritableImage(width.toInt(), height.toInt())
            result.pixelWriter.setPixels(0, 0, width.toInt(), height.toInt(), scaled.pixelReader, cropLeft, cropTop)
            result
        } catch (e: Exception) {
            logger.warn("Custom background image {} cannot be used: {}", path, e.message)
            null
        }
    }
}
