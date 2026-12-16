package be.codewriter.melodymatrix.view.view.piano.configurator

import atlantafx.base.controls.ToggleSwitch
import be.codewriter.melodymatrix.view.component.TickerSlider
import be.codewriter.melodymatrix.view.license.LicenseStatus
import be.codewriter.melodymatrix.view.view.piano.PianoWithEffectsView.Companion.PIANO_BACKGROUND_HEIGHT
import be.codewriter.melodymatrix.view.view.piano.PianoWithEffectsView.Companion.PIANO_WIDTH
import be.codewriter.melodymatrix.view.view.piano.data.PianoBackgroundImage
import be.codewriter.melodymatrix.view.view.piano.data.PianoConfiguration
import javafx.beans.binding.Bindings
import java.io.File
import javafx.stage.FileChooser
import javafx.scene.layout.HBox
import javafx.scene.control.Label
import javafx.scene.control.Button
import javafx.geometry.Pos
import be.codewriter.melodymatrix.view.view.piano.data.CustomBackgroundImage
import be.codewriter.melodymatrix.view.i18n.I18n
import javafx.geometry.HorizontalDirection
import javafx.geometry.Insets
import javafx.scene.Cursor
import javafx.scene.image.Image
import javafx.scene.image.ImageView
import javafx.scene.layout.FlowPane
import javafx.scene.layout.StackPane
import javafx.scene.paint.Color
import javafx.scene.shape.Rectangle

/**
 * Settings panel for configuring the piano scene background and logo overlay.
 *
 * @see PianoConfiguration
 */
class ImageConfigurator(config: PianoConfiguration, licenseStatus: LicenseStatus) : BaseConfigurator() {

    init {
        val backgroundImageVisible = ToggleSwitch().apply {
            textProperty().bind(visibleHiddenBinding(config.backgroundImageEnabled))
            labelPosition = HorizontalDirection.RIGHT
            selectedProperty().bindBidirectional(config.backgroundImageEnabled)
        }
        val imageSelectionPane = FlowPane().apply {
            hgap = 5.0
            vgap = 5.0
            disableProperty().bind(config.backgroundImageEnabled.not())
            for (backgroundImage: PianoBackgroundImage in PianoBackgroundImage.entries) {
                val imageView = ImageView(thumbnail(backgroundImage))
                val border = Rectangle().apply {
                    widthProperty().bind(imageView.boundsInParentProperty().map { it.width + 4 })
                    heightProperty().bind(imageView.boundsInParentProperty().map { it.height + 4 })
                    fill = Color.TRANSPARENT
                    strokeWidth = 2.0
                    arcWidth = 4.0
                    arcHeight = 4.0
                    strokeProperty().bind(
                        Bindings.`when`(
                            config.backgroundImage.isEqualTo(backgroundImage)
                                .and(config.backgroundCustomImagePath.isEmpty)
                        )
                            .then(Color.web("#4fc3f7"))
                            .otherwise(Color.TRANSPARENT)
                    )
                }
                val cell = StackPane(imageView, border).apply {
                    cursor = Cursor.HAND
                    padding = Insets(2.0)
                    setOnMouseClicked {
                        // choosing a preset means: not the image of the user (any more)
                        config.backgroundCustomImagePath.value = ""
                        config.backgroundImage.value = backgroundImage
                    }
                }
                children.add(cell)
            }
        }
        val customImageName = Label().apply {
            textProperty().bind(config.backgroundCustomImagePath.map { path ->
                if (path.isNullOrBlank()) "" else File(path).name
            })
            maxWidth = 260.0
        }
        val chooseCustomImage = Button().apply {
            textProperty().bind(I18n.binding(labelBundle, "imageConfig.custom_choose"))
            disableProperty().bind(config.backgroundImageEnabled.not())
            setOnAction {
                val chooser = FileChooser().apply {
                    title = I18n.get(labelBundle, "imageConfig.custom_title")
                    extensionFilters.add(
                        FileChooser.ExtensionFilter(
                            I18n.get(labelBundle, "imageConfig.custom_filter"),
                            CustomBackgroundImage.EXTENSIONS.map { "*.$it" }
                        )
                    )
                    val current = File(config.backgroundCustomImagePath.value.orEmpty()).parentFile
                    initialDirectory = current?.takeIf { it.isDirectory } ?: File(System.getProperty("user.home"))
                }
                chooser.showOpenDialog(scene?.window)?.let { config.backgroundCustomImagePath.value = it.absolutePath }
            }
        }
        val removeCustomImage = Button().apply {
            textProperty().bind(I18n.binding(labelBundle, "imageConfig.custom_remove"))
            disableProperty().bind(config.backgroundCustomImagePath.isEmpty)
            setOnAction { config.backgroundCustomImagePath.value = "" }
        }
        val customImagePane = HBox(8.0, chooseCustomImage, removeCustomImage, customImageName).apply {
            alignment = Pos.CENTER_LEFT
        }
        val imageTransparency = TickerSlider().apply {
            min = 0.1
            max = 1.0
            majorTickUnit = 0.1
            disableProperty().bind(config.backgroundImageEnabled.not())
            valueProperty().bindBidirectional(config.backgroundImageTransparency)
        }
        val logoVisible = ToggleSwitch().apply {
            disableProperty().bind(Bindings.not(licenseStatus.isValid))
            selectedProperty().bindBidirectional(config.logoVisible)
            textProperty().bind(visibleHiddenBinding(config.logoVisible))
            labelPosition = HorizontalDirection.RIGHT
        }
        val logoTransparency = TickerSlider().apply {
            min = 0.2
            max = 1.0
            majorTickUnit = 0.1
            valueProperty().bindBidirectional(config.logoTransparency)
        }
        val logoWidth = TickerSlider().apply {
            min = 200.0
            max = PIANO_WIDTH - 100.0
            isSnapToTicks = false
            valueProperty().bindBidirectional(config.logoWidth)
        }
        val logoLeft = TickerSlider().apply {
            min = 0.0
            isSnapToTicks = false
            maxProperty().bind(Bindings.subtract(PIANO_WIDTH, logoWidth.valueProperty()))
            maxProperty().addListener { _, _, newVal ->
                if (value > newVal.toDouble()) {
                    value = newVal.toDouble()
                }
            }
            valueProperty().bindBidirectional(config.logoLeft)
        }
        val logoTop = TickerSlider().apply {
            min = 0.0
            isSnapToTicks = false
            val imageAspectRatio = 164.0 / 796.0
            maxProperty().bind(
                Bindings.subtract(
                    PIANO_BACKGROUND_HEIGHT,
                    Bindings.multiply(logoWidth.valueProperty(), imageAspectRatio)
                )
            )
            maxProperty().addListener { _, _, newVal ->
                if (value > newVal.toDouble()) {
                    value = newVal.toDouble()
                }
            }
            valueProperty().bindBidirectional(config.logoTop)
        }

        contentBox.children.addAll(
            sectionTitle("imageConfig.section.background"),
            backgroundImageVisible,
            labeledControl("imageConfig.selection", imageSelectionPane),
            labeledControl("imageConfig.custom", customImagePane),
            labeledControl("imageConfig.transparency", imageTransparency),
            sectionTitle("imageConfig.section.logo"),
            labeledControl("imageConfig.visible", logoVisible),
            labeledControl("imageConfig.transparency", logoTransparency),
            labeledControl("imageConfig.size", logoWidth),
            labeledControl("imageConfig.left", logoLeft),
            labeledControl("imageConfig.top", logoTop),
        )
    }

    companion object {
        private const val THUMBNAIL_WIDTH = 40.0

        // Decoded once at thumbnail size and shared: a full-size background is ~2 MB of pixels
        // and every piano view creates its own configurator.
        private val thumbnails = mutableMapOf<PianoBackgroundImage, Image>()

        private fun thumbnail(backgroundImage: PianoBackgroundImage): Image =
            thumbnails.getOrPut(backgroundImage) {
                Image(backgroundImage.file, THUMBNAIL_WIDTH, 0.0, true, true)
            }
    }
}
