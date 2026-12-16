package id.tukangkilat.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminQualityUiState(
    val limits: List<RateLimitDto> = emptyList(),
    val versions: List<ApiVersionDto> = emptyList(),
    val jobs: List<ScheduledJobDto> = emptyList(),
    val code: String = "",
    val maxCalls: String = "60",
    val notice: String? = null
)

@HiltViewModel
class AdminQualityViewModel @Inject constructor(private val api: ApiService) : ViewModel() {
    private val _state = MutableStateFlow(AdminQualityUiState())
    val state: StateFlow<AdminQualityUiState> = _state.asStateFlow()

    fun refresh() {
        val current = _state.value
        viewModelScope.launch {
            try {
                _state.value = AdminQualityUiState(
                    limits = runCatching { api.rateLimits() }.getOrDefault(emptyList()),
                    versions = runCatching { api.apiVersions() }.getOrDefault(emptyList()),
                    jobs = runCatching { api.scheduledJobs() }.getOrDefault(emptyList()),
                    code = current.code, maxCalls = current.maxCalls, notice = current.notice
                )
            } catch (e: Exception) { _state.value = _state.value.copy(notice = e.cleanApiError()) }
        }
    }

    fun field(name: String, value: String) {
        when (name) {
            "code" -> _state.value = _state.value.copy(code = value)
            "maxCalls" -> _state.value = _state.value.copy(maxCalls = value)
        }
    }

    fun saveLimit() {
        val s = _state.value
        if (s.code.isBlank()) return
        viewModelScope.launch {
            try {
                api.saveRateLimit(s.code, SaveRateLimitRequest(s.maxCalls.toIntOrNull() ?: 60, 60, true))
                _state.value = s.copy(notice = "Batas disimpan", code = "")
                refresh()
            } catch (e: Exception) { _state.value = s.copy(notice = e.cleanApiError()) }
        }
    }

    fun deprecate(version: String) {
        viewModelScope.launch {
            try {
                api.saveApiVersion(version, SaveApiVersionRequest("DEPREKATED", "Akan dihentikan"))
                refresh()
            } catch (e: Exception) { _state.value = _state.value.copy(notice = e.cleanApiError()) }
        }
    }

    fun runJob(code: String) {
        viewModelScope.launch {
            try { api.runJob(code); _state.value = _state.value.copy(notice = "Jadwal dijalankan"); refresh() }
            catch (e: Exception) { _state.value = _state.value.copy(notice = e.cleanApiError()) }
        }
    }

    fun clearNotice() { _state.value = _state.value.copy(notice = null) }
}

@Composable
fun AdminQualityScreen(onBack: () -> Unit, viewModel: AdminQualityViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { viewModel.refresh() }
    LaunchedEffect(state.notice) { state.notice?.let { snackbar.showSnackbar(it); viewModel.clearNotice() } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TKTopAppBar("Kualitas Platform", onBack = onBack, showBell = false) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(TKSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(TKSpacing.Xs)
        ) {
            item { SectionLabel("Batas laju (${state.limits.size})") }
            item {
                Column(
                    Modifier.fillMaxWidth().clip(TKShape.Card)
                        .background(MaterialTheme.colorScheme.surfaceContainer).padding(TKSpacing.Sm)
                ) {
                    TKOutlinedField(state.code, { viewModel.field("code", it) }, label = "Kode")
                    Spacer(Modifier.height(TKSpacing.Xs))
                    TKOutlinedField(state.maxCalls, { viewModel.field("maxCalls", it) }, label = "Maksimal panggilan")
                    Spacer(Modifier.height(TKSpacing.Xs))
                    TKButton(
                        "Simpan batas",
                        viewModel::saveLimit,
                        variant = TKButtonVariant.Tonal,
                        enabled = state.code.isNotBlank()
                    )
                }
            }
            if (state.limits.isEmpty()) {
                item { QualityEmpty("Belum ada batas khusus. Semua endpoint memakai batas bawaan.") }
            }
            items(state.limits, key = { "limit-${it.code}" }) { limit ->
                QualityRow(
                    icon = Icons.Filled.Speed,
                    title = limit.code,
                    subtitle = "${limit.maxCalls} panggilan per ${limit.windowSeconds} detik"
                )
            }

            item { SectionLabel("Versi API (${state.versions.size})") }
            if (state.versions.isEmpty()) {
                item { QualityEmpty("Belum ada versi API terdaftar.") }
            }
            items(state.versions, key = { "version-${it.version}" }) { version ->
                val active = version.status == "AKTIF"
                QualityRow(
                    icon = if (active) Icons.Filled.CheckCircle else Icons.Filled.Block,
                    title = version.version,
                    subtitle = versionStatusLabel(version.status)
                ) {
                    if (active) {
                        TextButton(onClick = { viewModel.deprecate(version.version) }) { Text("Hentikan") }
                    }
                }
            }

            item { SectionLabel("Jadwal (${state.jobs.size})") }
            if (state.jobs.isEmpty()) {
                item { QualityEmpty("Belum ada jadwal otomatis.") }
            }
            items(state.jobs, key = { "job-${it.id}" }) { job ->
                QualityRow(
                    icon = Icons.Filled.Schedule,
                    title = job.name,
                    subtitle = if (job.intervalMs % 1000L == 0L) "Tiap ${job.intervalMs / 1000} detik" else "Tiap ${job.intervalMs} ms"
                ) {
                    TextButton(onClick = { viewModel.runJob(job.code) }) { Text("Jalankan") }
                }
            }
        }
    }
}

@Composable
private fun QualityRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().clip(TKShape.Card)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = TKSpacing.Sm, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        action?.invoke()
    }
}

@Composable
private fun QualityEmpty(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

private fun versionStatusLabel(status: String): String = when (status.uppercase()) {
    "AKTIF" -> "Aktif"
    "DEPREKATED", "DEPRECATED" -> "Dihentikan"
    else -> status.lowercase().replaceFirstChar { it.uppercase() }
}
