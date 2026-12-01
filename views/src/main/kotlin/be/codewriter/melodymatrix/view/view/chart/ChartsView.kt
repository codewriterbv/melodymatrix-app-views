package be.codewriter.melodymatrix.view.view.chart

import be.codewriter.melodymatrix.view.component.MmxToolbar
import be.codewriter.melodymatrix.view.component.PillSwitch
import be.codewriter.melodymatrix.view.definition.MidiEvent
import be.codewriter.melodymatrix.view.event.MidiDataEvent
import be.codewriter.melodymatrix.view.event.MmxEvent
import be.codewriter.melodymatrix.view.event.MmxEventType
import be.codewriter.melodymatrix.view.helper.SettingHelper
import be.codewriter.melodymatrix.view.i18n.I18n
import be.codewriter.melodymatrix.view.view.MmxView
import be.codewriter.melodymatrix.view.view.MmxViewMetadata
import be.codewriter.melodymatrix.view.view.chart.component.BarChartPlayedNotes
import be.codewriter.melodymatrix.view.view.chart.component.ChartVisualizer
import be.codewriter.melodymatrix.view.view.chart.component.ConcentricPlayedNotes
import be.codewriter.melodymatrix.view.view.chart.component.CoxCombPlayedNotes
import be.codewriter.melodymatrix.view.view.chart.component.RadarChartPlayedNotes
import be.codewriter.melodymatrix.view.view.chart.component.RidgeLineChartPlayedNotes
import javafx.beans.property.ObjectProperty
import javafx.beans.property.SimpleObjectProperty
import javafx.scene.Node
import javafx.scene.layout.StackPane
import org.kordamp.ikonli.Ikon
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid

/** The charts of [ChartsView]; [key] is the part of the i18n key (`chart.<key>`) and the video script name. */
enum class ChartType(val key: String) {
    BAR("bar"),
    CONCENTRIC("concentric"),
    COX_COMB("coxcomb"),
    RIDGE_LINE("ridge"),
    RADAR("radar")
}

/**
 * Shows how often every note has been played, as one of five chart types.
 *
 * The standard top bar has a pill switch to choose the chart and a button to clear the counts. The chosen chart
 * fills the whole view; the other charts keep counting in the background, so switching never loses data.
 * The choice is remembered in the settings.
 *
 * Only notes of the melodic channels are counted: drum hits are not notes of a scale.
 *
 * @param settings Optional storage to persist the chosen chart.
 */
class ChartsView(
    settings: SettingHelper? = null
) : MmxView() {

    override val fitToViewport: Boolean = true

    private val bundle = I18n.registerBundle(bundleBaseName)

    private val selected: ObjectProperty<ChartType> = SimpleObjectProperty(ChartType.BAR)

    private val charts: Map<ChartType, ChartVisualizer> = linkedMapOf(
        ChartType.BAR to BarChartPlayedNotes(I18n.binding(bundle, "chart.count")),
        ChartType.CONCENTRIC to ConcentricPlayedNotes(),
        ChartType.COX_COMB to CoxCombPlayedNotes(),
        ChartType.RIDGE_LINE to RidgeLineChartPlayedNotes(),
        ChartType.RADAR to RadarChartPlayedNotes()
    )

    /** Only the selected chart is a child, so the others are not laid out or drawn. */
    private val content = StackPane()

    init {
        settings?.bindEnum(selected, SETTING_CHART, ChartType::class.java)

        val toolbar = MmxToolbar.create(
            PillSwitch(
                options = ChartType.entries,
                property = selected,
                labelOf = { I18n.binding(bundle, "chart.${it.key}") }
            ),
            MmxToolbar.actionButton("chart.clear", bundle) { charts.values.forEach(ChartVisualizer::reset) }
        )
        val root = MmxToolbar.frame(toolbar, content)

        selected.addListener { _, _, type -> show(type) }
        show(selected.get())

        setupSurface(root, 1000.0, 700.0, content, 1000, 700) { charts.values.forEach(ChartVisualizer::reset) }
    }

    private fun show(type: ChartType) {
        content.children.setAll(charts.getValue(type) as Node)
    }

    /** Video recorder script `ui.chart|<number 0-4 or the chart name, e.g. ridge>`: selects a chart like its button does. */
    override fun demoSetting(name: String, value: String): Boolean {
        if (name != "chart") return false
        val type = value.toIntOrNull()?.let { ChartType.entries.getOrNull(it) }
            ?: ChartType.entries.firstOrNull { it.key.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
            ?: return false
        selected.set(type)
        return true
    }

    /** Counts every melodic NOTE_ON in all charts, also the ones that are not shown. */
    override fun onEvent(event: MmxEvent) {
        if (event.type != MmxEventType.MIDI) return
        val midi = event as? MidiDataEvent ?: return
        if (midi.event != MidiEvent.NOTE_ON || midi.isDrum) return
        charts.values.forEach { it.onNote(midi.note) }
    }

    companion object : MmxViewMetadata {
        override val bundleBaseName = "i18n/view/chart"
        override fun getViewImagePath(): String = "/view/charts.png"
        override fun getViewIcon(): Ikon = FontAwesomeSolid.CHART_BAR

        private const val SETTING_CHART = "view.charts.chart"
    }
}
