package com.forgis.ironhabits.ui.report

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.report.AiReport
import com.forgis.ironhabits.domain.report.BuildAiReportUseCase
import com.forgis.ironhabits.domain.report.ReportRange
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AiReportUiState(
    val range: ReportRange = ReportRange.LAST_30,
    val format: ReportFormat = ReportFormat.MARKDOWN,
    /** `null` while generating. */
    val text: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AiReportViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val buildReport: BuildAiReportUseCase,
    @ApplicationContext context: Context,
) : ViewModel() {

    private val text = ResourcesReportText(context.resources)
    private val range = savedState.getStateFlow(KEY_RANGE, ReportRange.LAST_30)
    private val format = savedState.getStateFlow(KEY_FORMAT, ReportFormat.MARKDOWN)

    private val report = range.mapLatest { buildReport(it) }

    val state: StateFlow<AiReportUiState> = combine(range, format, report) { r, f, rep ->
        AiReportUiState(r, f, render(rep, f))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiReportUiState(range.value, format.value))

    fun selectRange(value: ReportRange) {
        savedState[KEY_RANGE] = value
    }

    fun selectFormat(value: ReportFormat) {
        savedState[KEY_FORMAT] = value
    }

    private fun render(report: AiReport, format: ReportFormat): String = when (format) {
        ReportFormat.MARKDOWN -> AiReportMarkdown.render(report, text)
        ReportFormat.JSON -> AiReportJson.render(report)
    }

    private companion object {
        const val KEY_RANGE = "report_range"
        const val KEY_FORMAT = "report_format"
    }
}
