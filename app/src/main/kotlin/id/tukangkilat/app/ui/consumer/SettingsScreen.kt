package id.tukangkilat.app.ui.consumer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.hilt.navigation.compose.hiltViewModel
import id.tukangkilat.app.BuildConfig
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.BaseUrlInterceptor
import id.tukangkilat.app.data.repository.SystemRepository
import id.tukangkilat.app.data.local.ServerConfigManager
import id.tukangkilat.app.data.local.UiPreferencesManager
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.shared.ContentDto
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing
import id.tukangkilat.app.ui.theme.ThemeMode
import id.tukangkilat.app.ui.util.QrCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.System,
    val serverUrl: String = "",
    val message: String? = null,
    val connection: String? = null,
    val serverInfo: Map<String, String> = emptyMap(),
    val faq: ContentDto? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val uiPreferences: UiPreferencesManager,
    private val serverConfig: ServerConfigManager,
    private val systemRepository: SystemRepository,
    private val api: ApiService
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            uiPreferences.themeMode.collect { mode -> _state.value = _state.value.copy(themeMode = mode) }
        }
        viewModelScope.launch {
            serverConfig.serverUrl.collect { url -> _state.value = _state.value.copy(serverUrl = url) }
        }
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { uiPreferences.setThemeMode(mode) }

    fun setServer(url: String) = viewModelScope.launch {
        if (!serverConfig.save(url)) {
            _state.value = _state.value.copy(message = "Gunakan https, atau http hanya untuk server lokal")
            return@launch
        }
        BaseUrlInterceptor.invalidate()
        _state.value = _state.value.copy(
            message = "Alamat server disimpan", serverInfo = emptyMap(), faq = null, connection = null
        )
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }

    fun loadServerInfo() = viewModelScope.launch {
        try {
            _state.value = _state.value.copy(serverInfo = api.serverInfo(), message = "Info server dimuat")
        } catch (e: Exception) {
            _state.value = _state.value.copy(message = "Info server gagal dimuat")
        }
    }

    fun loadFaq() = viewModelScope.launch {
        try {
            _state.value = _state.value.copy(faq = api.publicContent("faq"))
        } catch (e: Exception) {
            _state.value = _state.value.copy(message = "FAQ server tidak tersedia")
        }
    }

    fun checkConnection() = viewModelScope.launch {
        _state.value = _state.value.copy(connection = "Memeriksa...")
        _state.value = _state.value.copy(
            connection = runCatching { systemRepository.health() }
                .map { "Terhubung: $it" }
                .getOrDefault("Tidak terhubung ke server")
        )
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onTrustCenter: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var serverInput by remember(state.serverUrl) { mutableStateOf(state.serverUrl) }
    val snackbarHostState = remember { SnackbarHostState() }
    var showFaq by remember { mutableStateOf(false) }
    var faqQuery by remember { mutableStateOf("") }
    var showPairQr by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.surface)
        ) {
            TKTopAppBar("Pengaturan", onBack = onBack, showBell = false)
            Column(Modifier.padding(TKSpacing.Sm), verticalArrangement = Arrangement.spacedBy(TKSpacing.Md)) {
                TKGroupedSection("Tampilan") {
                    Column(Modifier.padding(TKSpacing.Sm)) {
                        TKSegmentedControl(
                            options = listOf("Sistem", "Terang", "Gelap"),
                            selectedIndex = ThemeMode.values().indexOf(state.themeMode).coerceAtLeast(0),
                            onSelect = { viewModel.setTheme(ThemeMode.values()[it]) }
                        )
                    }
                }

                TKGroupedSection("Server") {
                    Row(
                        Modifier.fillMaxWidth().padding(TKSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(10.dp).clip(CircleShape).background(
                                if (state.connection?.startsWith("Terhubung") == true) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                        )
                        Spacer(Modifier.width(TKSpacing.Xs))
                        Column(Modifier.weight(1f)) {
                            Text(
                                state.serverUrl.ifBlank { "Backend di dalam aplikasi" },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                state.connection ?: "Status koneksi belum diperiksa",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TKRowDivider()
                    Column(Modifier.padding(TKSpacing.Sm), verticalArrangement = Arrangement.spacedBy(TKSpacing.Xs)) {
                        TKOutlinedField(
                            value = serverInput,
                            onValueChange = { serverInput = it },
                            label = "Alamat server",
                            placeholder = "Kosongkan untuk backend di dalam aplikasi"
                        )
                        Text(
                            "Kosongkan untuk memakai backend di dalam aplikasi (default).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(TKSpacing.Xs)) {
                            TKButton("Simpan", { viewModel.setServer(serverInput.trim()) }, modifier = Modifier.weight(1f))
                            TKButton(
                                "Pakai lokal",
                                { serverInput = ""; viewModel.setServer("") },
                                modifier = Modifier.weight(1f),
                                variant = TKButtonVariant.Tonal
                            )
                        }
                    }
                    TKRowDivider()
                    TKListRow(
                        "Cek koneksi server",
                        icon = Icons.Filled.Wifi,
                        subtitle = state.connection ?: "Periksa sambungan ke server",
                        onClick = { viewModel.checkConnection() }
                    )
                    TKRowDivider()
                    TKListRow(
                        "Pairing HP lain (QR)",
                        icon = Icons.Filled.QrCode2,
                        subtitle = state.serverUrl.ifBlank { "Belum ada alamat server" },
                        onClick = { showPairQr = true }
                    )
                    TKRowDivider()
                    TKListRow(
                        "Info server",
                        icon = Icons.Filled.Info,
                        subtitle = if (state.serverInfo.isEmpty()) "Muat versi dan status server" else "Ketuk untuk memuat ulang",
                        onClick = { viewModel.loadServerInfo() }
                    )
                    if (state.serverInfo.isNotEmpty()) {
                        Column(Modifier.padding(horizontal = TKSpacing.Sm, vertical = TKSpacing.Xs)) {
                            state.serverInfo.forEach { (key, value) ->
                                Text("$key: $value", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                TKGroupedSection("Akun dan keamanan") {
                    TKListRow(
                        "Pusat kepercayaan",
                        icon = Icons.Filled.VerifiedUser,
                        subtitle = "PIN, sesi, perangkat, dan privasi",
                        onClick = onTrustCenter
                    )
                }

                TKGroupedSection("Bantuan") {
                    Column(Modifier.padding(TKSpacing.Sm), verticalArrangement = Arrangement.spacedBy(TKSpacing.Xs)) {
                        TKOutlinedField(
                            value = faqQuery,
                            onValueChange = { faqQuery = it },
                            label = "Cari bantuan",
                            placeholder = "Contoh: server, teknisi, pesanan"
                        )
                        TKButton(
                            "Muat FAQ dari server",
                            { viewModel.loadFaq(); showFaq = true },
                            modifier = Modifier.fillMaxWidth(),
                            variant = TKButtonVariant.Tonal
                        )
                    }
                    val visibleFaqs = localFaqs.filter {
                        faqQuery.isBlank() || it.first.contains(faqQuery, true) || it.second.contains(faqQuery, true)
                    }
                    visibleFaqs.forEach { (question, answer) ->
                        TKRowDivider()
                        FaqItem(question, answer)
                    }
                    if (visibleFaqs.isEmpty()) {
                        TKRowDivider()
                        Text(
                            "Tidak ada FAQ yang cocok.",
                            modifier = Modifier.padding(TKSpacing.Sm),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TKGroupedSection("Tentang") {
                    Column(
                        Modifier.padding(TKSpacing.Sm),
                        verticalArrangement = Arrangement.spacedBy(TKSpacing.Xxs)
                    ) {
                        Text(
                            "Tukang Kilat v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                        Text(
                            "Aplikasi jasa teknisi rumah. Mode demo memakai backend lokal di perangkat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Peta © OpenStreetMap contributors.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showPairQr) {
        val url = state.serverUrl.ifBlank { BuildConfig.BASE_URL }
        val embedded = state.serverUrl.isBlank()
        AlertDialog(
            onDismissRequest = { showPairQr = false },
            shape = TKShape.Sheet,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            confirmButton = { TextButton(onClick = { showPairQr = false }) { Text("Tutup") } },
            title = { Text("Pairing HP lain", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (embedded) {
                        Text(
                            "Alamat server belum diatur. QR ini menunjuk ke perangkat ini sendiri dan tidak berguna di HP lain. Isi alamat server LAN di atas dulu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(TKSpacing.Sm))
                    }
                    Image(
                        bitmap = QrCode.image(ServerConfigManager.deepLink(url)),
                        contentDescription = "QR alamat server",
                        modifier = Modifier.size(220.dp)
                    )
                    Spacer(Modifier.height(TKSpacing.Sm))
                    Text(url, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Spacer(Modifier.height(TKSpacing.Xs))
                    Text(
                        "Di HP lain: pindai QR ini dengan kamera, lalu buka tautan Tukang Kilat. Kedua HP harus memakai alamat server yang sama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Alamat server", url))
                    }) { Text("Salin alamat") }
                }
            }
        )
    }

    if (showFaq) {
        AlertDialog(
            onDismissRequest = { showFaq = false },
            shape = TKShape.Sheet,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            confirmButton = { TextButton(onClick = { showFaq = false }) { Text("Tutup") } },
            title = { Text(state.faq?.title ?: "FAQ", style = MaterialTheme.typography.titleMedium) },
            text = { Text(state.faq?.body ?: "Memuat...") }
        )
    }
}


/** Offline FAQ shown in Settings, searchable by the field above it. */
private val localFaqs = listOf(
    "Bagaimana cara memesan teknisi?" to
        "Pilih layanan di Beranda, isi detail masalah dan alamat, atur jadwal, lalu bayar. Teknisi akan ditemukan otomatis.",
    "Teknisi tidak ditemukan?" to
        "Pastikan HP teknisi online, izin lokasi aktif, dan kedua perangkat memakai server yang sama.",
    "Bagaimana 2 HP memakai data yang sama?" to
        "Jalankan start-lan-server.bat di laptop, lalu di HP lain pindai QR dari halaman http://IP_LAPTOP:8080/pair (atau ketuk Pairing HP lain di menu Server).",
    "Peta atau alamat tidak akurat?" to
        "Di formulir pesanan, ketuk Geser pin lokasi di peta lalu sesuaikan titiknya. Pin disimpan sebagai alamat baru untuk pesanan itu."
)

@Composable
private fun FaqItem(question: String, answer: String) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().heightIn(min = TKSpacing.MinTouch).clickable { expanded = !expanded }
            .padding(horizontal = TKSpacing.Sm, vertical = TKSpacing.Xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(question, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.W600, modifier = Modifier.weight(1f))
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Tutup" else "Buka",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded) {
            Spacer(Modifier.height(TKSpacing.Xxs))
            Text(answer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
