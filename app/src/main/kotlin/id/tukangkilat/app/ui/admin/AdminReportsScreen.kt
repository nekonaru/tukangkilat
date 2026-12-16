package id.tukangkilat.app.ui.admin

import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.BuildConfig
import id.tukangkilat.app.data.repository.AdminRepository
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.IssueReportDto
import id.tukangkilat.shared.IssueStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminReportsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val reports: List<IssueReportDto> = emptyList(),
    val tab: Int = 0,
    val busyId: Long? = null,
    val snackbar: String? = null
) {
    val open: List<IssueReportDto> get() = reports.filter { it.status != IssueStatus.DITUTUP }
    val shown: List<IssueReportDto> get() = if (tab == 0) open else reports
}

@HiltViewModel
class AdminReportsViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AdminReportsUiState())
    val state: StateFlow<AdminReportsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isRefreshing = true)
            try {
                // One fetch, filtered locally, so the tab labels can show counts.
                val reports = adminRepository.reports(null)
                _state.value = _state.value.copy(isLoading = false, isRefreshing = false, reports = reports, error = null)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, isRefreshing = false, error = e.cleanApiError())
            }
        }
    }

    fun onTab(tab: Int) { _state.value = _state.value.copy(tab = tab) }

    fun revisit(reportId: Long) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busyId = reportId)
            try {
                adminRepository.revisitReport(reportId)
                _state.value = _state.value.copy(snackbar = "Kunjungan ulang dijadwalkan", busyId = null)
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError(), busyId = null)
            }
        }
    }

    fun close(reportId: Long) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busyId = reportId)
            try {
                adminRepository.closeReport(reportId)
                _state.value = _state.value.copy(snackbar = "Laporan ditutup", busyId = null)
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError(), busyId = null)
            }
        }
    }

    fun clearSnackbar() { _state.value = _state.value.copy(snackbar = null) }
}

@Composable
fun AdminReportsScreen(
    viewModel: AdminReportsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var closeTarget by remember { mutableStateOf<IssueReportDto?>(null) }

    LaunchedEffect(state.snackbar) {
        state.snackbar?.let { snackbarHostState.showSnackbar(it); viewModel.clearSnackbar() }
    }

    Scaffold(
        containerColor = TKColor.Ink,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(TKColor.Ink)
        ) {
            ScreenHeader("Laporan masalah")
            TKUnderlineTabs(
                options = listOf("Perlu ditangani (${state.open.size})", "Semua (${state.reports.size})"),
                selectedIndex = state.tab,
                onSelect = { viewModel.onTab(it) }
            )
            when {
                state.isLoading -> LoadingView()
                state.error != null && state.reports.isEmpty() -> ErrorView(message = state.error!!, onRetry = { viewModel.refresh() })
                state.shown.isEmpty() -> EmptyView(
                    title = "Tidak ada laporan",
                    subtitle = "Semua masalah sudah ditangani.",
                    icon = { Icon(Icons.Filled.CheckCircle, "Pilih", tint = TKColor.Mist, modifier = Modifier.size(44.dp)) }
                )
                else -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.refresh() }
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = TKSpacing.Sm),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.shown, key = { it.id }) { report ->
                            ReportCard(
                                report = report,
                                busy = state.busyId == report.id,
                                onRevisit = { viewModel.revisit(report.id) },
                                onClose = { closeTarget = report }
                            )
                        }
                    }
                }
            }
        }
    }
    closeTarget?.let { report ->
        ConfirmDialog(
            title = "Tutup laporan ${report.orderCode}?",
            message = "Laporan akan ditandai selesai dan hilang dari antrean.",
            confirmLabel = "Tutup laporan",
            onConfirm = { viewModel.close(report.id); closeTarget = null },
            onDismiss = { closeTarget = null }
        )
    }
}

@Composable
private fun ReportCard(
    report: IssueReportDto,
    busy: Boolean,
    onRevisit: () -> Unit,
    onClose: () -> Unit
) {
    var zoom by remember { mutableStateOf<String?>(null) }
    val isOpen = report.status != IssueStatus.DITUTUP
    val statusLabel = when (report.status) {
        IssueStatus.TERBUKA -> "Terbuka"
        IssueStatus.KUNJUNGAN_ULANG -> "Kunjungan ulang"
        IssueStatus.DITUTUP -> "Ditutup"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Card)
            .background(TKColor.InkSoft)
            .padding(TKSpacing.Sm)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(report.orderCode, color = TKColor.Mist, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(TKShape.Pill)
                    .background(if (isOpen) TKColor.OrangeSoft else TKColor.GreenSoft)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    statusLabel,
                    color = if (isOpen) TKColor.TextOnCream else TKColor.GreenDeep,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(report.reason.label, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(shortDateTime(report.createdAt), color = TKColor.Mist, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(report.description, color = TKColor.Mist, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (report.photoUrls.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                report.photoUrls.take(3).forEach { url ->
                    AsyncImage(
                        model = BuildConfig.BASE_URL + url,
                        contentDescription = "Foto laporan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TKColor.Ink)
                            .clickable { zoom = BuildConfig.BASE_URL + url }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (isOpen) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onClose,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = TKShape.Media,
                    border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.InkLine),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.TextPrimary)
                ) { Text("Tutup", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = onRevisit,
                    enabled = !busy,
                    modifier = Modifier.weight(1.5f).heightIn(min = 48.dp),
                    shape = TKShape.Media,
                    colors = ButtonDefaults.buttonColors(containerColor = TKColor.Orange, contentColor = TKColor.OnAccent)
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TKColor.OnAccent)
                    } else {
                        Text("Jadwalkan kunjungan ulang", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    zoom?.let { url ->
        Dialog(onDismissRequest = { zoom = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            AsyncImage(
                model = url,
                contentDescription = "Foto laporan diperbesar",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black)
                    .clickable { zoom = null }
            )
        }
    }
}

private fun shortDateTime(iso: String): String = runCatching {
    java.time.OffsetDateTime.parse(iso)
        .format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy HH.mm", java.util.Locale.forLanguageTag("id")))
}.getOrDefault(iso.take(16))
