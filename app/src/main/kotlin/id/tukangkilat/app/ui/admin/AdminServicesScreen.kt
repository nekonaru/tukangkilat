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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.repository.AdminRepository
import id.tukangkilat.app.ui.components.ScreenHeader
import id.tukangkilat.app.ui.components.ErrorView
import id.tukangkilat.app.ui.components.LoadingView
import id.tukangkilat.app.ui.components.TextFieldDark
import id.tukangkilat.app.ui.components.EmptyView
import id.tukangkilat.app.ui.util.serviceIcon
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.Format
import id.tukangkilat.shared.ServiceCreateRequest
import id.tukangkilat.shared.ServiceDto
import id.tukangkilat.shared.ServiceUpdateRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminServicesUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val services: List<ServiceDto> = emptyList(),
    val snackbar: String? = null
)

@HiltViewModel
class AdminServicesViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AdminServicesUiState())
    val state: StateFlow<AdminServicesUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                val services = adminRepository.services()
                _state.value = _state.value.copy(isLoading = false, services = services, error = null)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }
    }

    fun update(serviceId: Long, req: ServiceUpdateRequest) {
        viewModelScope.launch {
            try {
                adminRepository.updateService(serviceId, req)
                _state.value = _state.value.copy(snackbar = "Layanan tersimpan")
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun create(req: ServiceCreateRequest) {
        viewModelScope.launch {
            try {
                adminRepository.createService(req)
                _state.value = _state.value.copy(snackbar = "Layanan dibuat")
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun toggleActive(service: ServiceDto) {
        update(service.id, ServiceUpdateRequest(isActive = !service.isActive))
    }

    fun clearSnackbar() { _state.value = _state.value.copy(snackbar = null) }
}

@Composable
fun AdminServicesScreen(
    viewModel: AdminServicesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editTarget by remember { mutableStateOf<ServiceDto?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(state.snackbar) {
        state.snackbar?.let { snackbarHostState.showSnackbar(it); viewModel.clearSnackbar() }
    }

    when {
        state.isLoading -> LoadingView()
        state.error != null && state.services.isEmpty() -> ErrorView(message = state.error!!, onRetry = { viewModel.refresh() })
        else -> Scaffold(
            containerColor = TKColor.Ink,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(TKColor.Ink)
            ) {
                ScreenHeader(if (state.services.isEmpty()) "Layanan" else "Layanan (${state.services.size})")
                Column(Modifier.fillMaxWidth().padding(horizontal = TKSpacing.Sm)) {
                    TextFieldDark(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Contoh: AC, listrik, pipa",
                        label = "Cari layanan"
                    )
                    Spacer(Modifier.height(TKSpacing.Xs))
                }
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = TKSpacing.Sm)) {
                    Button(
                        onClick = { showCreate = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TKSpacing.MinTouch),
                        colors = ButtonDefaults.buttonColors(containerColor = TKColor.Orange, contentColor = TKColor.OnAccent),
                        shape = TKShape.Media
                    ) { Text("Layanan baru", color = TKColor.TextOnAccent, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(TKSpacing.Xs))
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = TKSpacing.Sm),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val shown = state.services.filter { query.isBlank() || it.name.contains(query, true) }
                    if (shown.isEmpty()) {
                        item {
                            EmptyView(
                                title = "Layanan tidak ditemukan",
                                subtitle = "Coba kata kunci lain, atau buat layanan baru.",
                                icon = {
                                    Icon(Icons.Filled.SearchOff, "Tidak ditemukan", tint = TKColor.Mist, modifier = Modifier.size(44.dp))
                                }
                            )
                        }
                    }
                    items(shown, key = { it.id }) { service ->
                        ServiceRow(
                            service = service,
                            onEdit = { editTarget = service },
                            onToggleActive = { viewModel.toggleActive(service) }
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateServiceDialog(
            onDismiss = { showCreate = false },
            onSave = { req -> viewModel.create(req); showCreate = false }
        )
    }

    editTarget?.let { service ->
        EditServiceDialog(
            service = service,
            onDismiss = { editTarget = null },
            onSave = { req ->
                viewModel.update(service.id, req)
                editTarget = null
            }
        )
    }
}

@Composable
private fun ServiceRow(
    service: ServiceDto,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .background(TKColor.InkSoft)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(TKColor.Ink),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    serviceIcon(service.icon),
                    contentDescription = null,
                    tint = TKColor.TextAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(service.name, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "Mulai ${Format.rupiah(service.basePrice)} · Kunjungan ${Format.rupiah(service.visitFee)}",
                    color = TKColor.Mist,
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = service.isActive,
                onCheckedChange = { onToggleActive() },
                modifier = Modifier.semantics { contentDescription = "Aktifkan layanan ${service.name}" },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TKColor.White,
                    checkedTrackColor = TKColor.Orange,
                    uncheckedThumbColor = TKColor.Mist,
                    uncheckedTrackColor = TKColor.InkLine
                )
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.InkLine),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.TextPrimary)
            ) {
                Icon(Icons.Filled.Edit, "Ubah", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ubah", fontSize = 13.sp)
            }
            Text(
                if (service.isActive) "Aktif" else "Nonaktif",
                color = if (service.isActive) TKColor.Green else TKColor.Mist,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
    }
}

@Composable
private fun CreateServiceDialog(
    onDismiss: () -> Unit,
    onSave: (ServiceCreateRequest) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var basePrice by remember { mutableStateOf("100000") }
    var visitFee by remember { mutableStateOf("25000") }
    var skill by remember { mutableStateOf("LISTRIK") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        shape = TKShape.Sheet,
        onDismissRequest = onDismiss,
        containerColor = TKColor.InkSoft,
        title = { Text("Layanan baru", color = TKColor.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                TextFieldDark(name, { name = it }, placeholder = "Contoh: Perbaikan listrik", label = "Nama layanan")
                Spacer(Modifier.height(TKSpacing.Xs))
                TextFieldDark(basePrice, { basePrice = it }, placeholder = "Contoh: 100000", label = "Harga mulai (Rp)")
                Spacer(Modifier.height(TKSpacing.Xs))
                TextFieldDark(visitFee, { visitFee = it }, placeholder = "Contoh: 25000", label = "Biaya kunjungan (Rp)")
                Spacer(Modifier.height(TKSpacing.Xs))
                Text("Keahlian", color = TKColor.Mist, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LISTRIK" to "Listrik", "PIPA" to "Pipa", "AC" to "AC").forEach { (code, label) ->
                        val selected = skill == code
                        Text(
                            label,
                            color = if (selected) TKColor.TextOnAccent else TKColor.Mist,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) TKColor.Orange else TKColor.InkLine)
                                .clickable { skill = code }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                error?.let { Text(it, color = TKColor.Red, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val price = basePrice.toLongOrNull()
                val fee = visitFee.toLongOrNull()
                if (name.isBlank() || price == null || price < 0 || fee == null || fee < 0) {
                    error = "Nama dan biaya harus valid"
                } else {
                    val icon = when (skill) { "PIPA" -> "water_drop"; "AC" -> "ac_unit"; else -> "bolt" }
                    onSave(ServiceCreateRequest(name.trim(), icon, skill, price, fee))
                }
            }) { Text("Simpan", color = TKColor.AccentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = TKColor.Mist) } }
    )
}

@Composable
private fun EditServiceDialog(
    service: ServiceDto,
    onDismiss: () -> Unit,
    onSave: (ServiceUpdateRequest) -> Unit
) {
    var name by remember { mutableStateOf(service.name) }
    var basePrice by remember { mutableStateOf(service.basePrice.toString()) }
    var visitFee by remember { mutableStateOf(service.visitFee.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        shape = TKShape.Sheet,
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val price = basePrice.toLongOrNull()
                val fee = visitFee.toLongOrNull()
                when {
                    name.isBlank() -> error = "Nama wajib diisi"
                    price == null || price < 0 -> error = "Harga tidak valid"
                    fee == null || fee < 0 -> error = "Biaya kunjungan tidak valid"
                    else -> onSave(ServiceUpdateRequest(name = name.trim(), basePrice = price, visitFee = fee))
                }
            }) { Text("Simpan", color = TKColor.AccentText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = TKColor.Mist) }
        },
        containerColor = TKColor.InkSoft,
        title = { Text("Ubah layanan", color = TKColor.White) },
        text = {
            Column {
                TextFieldDark(name, { name = it; error = null }, placeholder = "Contoh: Perbaikan listrik", label = "Nama layanan")
                Spacer(Modifier.height(10.dp))
                TextFieldDark(
                    basePrice,
                    { basePrice = it; error = null },
                    placeholder = "Contoh: 100000", label = "Harga mulai (Rp)",
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                )
                Spacer(Modifier.height(10.dp))
                TextFieldDark(
                    visitFee,
                    { visitFee = it; error = null },
                    placeholder = "Contoh: 25000", label = "Biaya kunjungan (Rp)",
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                )
                error?.let { Spacer(Modifier.height(TKSpacing.Xs)); Text(it, color = TKColor.Red, fontSize = 13.sp) }
            }
        }
    )
}
