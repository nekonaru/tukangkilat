package id.tukangkilat.app.ui.consumer

import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import android.Manifest
import android.location.Geocoder
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Immutable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.map.MapMarker
import id.tukangkilat.app.ui.map.MapPickerDialog
import id.tukangkilat.app.ui.map.OsmMap
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.app.ui.util.serviceIcon
import id.tukangkilat.shared.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import java.io.ByteArrayOutputStream
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType

@Immutable
data class OrderFormUiState(
    val isLoadingServices: Boolean = true,
    val error: String? = null,
    val services: List<ServiceDto> = emptyList(),
    val selectedServiceId: Long? = null,
    val description: String = "",
    val severity: String = "RINGAN",
    val photos: List<String> = emptyList(),
    val pendingUris: List<android.net.Uri> = emptyList(),
    val uploadingCount: Int = 0,
    val date: String = "",
    val customTime: String? = null,
    val addresses: List<AddressDto> = emptyList(),
    val selectedAddressId: Long? = null,
    val isLocating: Boolean = false,
    val isSubmitting: Boolean = false,
    val showSlotError: Boolean = false,
    val slots: List<SlotDto> = emptyList(),
    val selectedSlotId: Long? = null,
    val isLoadingSlots: Boolean = false,
    val blockingOrder: OrderSummaryDto? = null
) {
    val selectedService: ServiceDto? get() = services.firstOrNull { it.id == selectedServiceId }
    val selectedAddress: AddressDto? get() = addresses.firstOrNull { it.id == selectedAddressId }
    val canSubmit: Boolean
        get() = selectedServiceId != null && description.isNotBlank() && date.isNotBlank() &&
            customTime != null && selectedAddressId != null &&
            uploadingCount == 0 && !isSubmitting
}

@HiltViewModel
class OrderFormViewModel @Inject constructor(
    private val orderRepository: OrderRepository,
    private val api: ApiService
) : ViewModel() {

    private val _state = MutableStateFlow(OrderFormUiState(date = tomorrowString()))
    val state: StateFlow<OrderFormUiState> = _state.asStateFlow()

    fun load(preselectedServiceId: Long?) {
        viewModelScope.launch {
            try {
                val services = orderRepository.services()
                val addresses = orderRepository.addresses()
                _state.value = _state.value.copy(
                    isLoadingServices = false,
                    services = services,
                    selectedServiceId = preselectedServiceId?.takeIf { id -> services.any { it.id == id } } ?: services.firstOrNull()?.id,
                    addresses = addresses,
                    selectedAddressId = addresses.firstOrNull { it.isPrimary }?.id ?: addresses.firstOrNull()?.id
                )
                loadSlots(_state.value.date)
                val unpaid = orderRepository.myOrders().firstOrNull {
                    it.status == OrderStatus.MENUNGGU_PEMBAYARAN || it.status == OrderStatus.PEMBAYARAN_GAGAL
                }
                _state.value = _state.value.copy(blockingOrder = unpaid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoadingServices = false, error = e.cleanApiError())
            }
        }
    }

    fun cancelBlocking() {
        val id = _state.value.blockingOrder?.id ?: return
        viewModelScope.launch {
            try {
                api.cancel(id, CancelRequest("Dibatalkan dari form pesanan"))
                _state.value = _state.value.copy(blockingOrder = null)
                load(null)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.cleanApiError())
            }
        }
    }

    fun selectService(id: Long) { _state.value = _state.value.copy(selectedServiceId = id) }
    fun onDescription(value: String) { _state.value = _state.value.copy(description = value) }
    fun onSeverity(value: String) { _state.value = _state.value.copy(severity = value) }
    fun onDate(value: String) {
        _state.value = _state.value.copy(date = value, selectedSlotId = null)
        loadSlots(value)
    }

    /** Loads remaining capacity for the chosen date so the user can pick a real slot. */
    fun loadSlots(date: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingSlots = true)
            try {
                val slots = api.slots(date)
                _state.value = _state.value.copy(isLoadingSlots = false, slots = slots)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoadingSlots = false, slots = emptyList())
            }
        }
    }

    fun selectSlot(slot: SlotDto) {
        val time = slot.label.substringBefore('-').trim().replace('.', ':')
        onCustomTime(time)
        if (_state.value.customTime == time) {
            _state.value = _state.value.copy(selectedSlotId = slot.id)
        }
    }

    fun onCustomTime(value: String) {
        val now = java.time.LocalDateTime.now()
        if (_state.value.date == now.toLocalDate().toString()) {
            val picked = runCatching { java.time.LocalTime.parse(value) }.getOrNull()
            if (picked != null && picked.isBefore(now.toLocalTime())) {
                _state.value = _state.value.copy(error = "Jam tidak boleh sebelum waktu sekarang")
                return
            }
        }
        _state.value = _state.value.copy(customTime = value, selectedSlotId = null, showSlotError = false, error = null)
    }
    fun selectAddress(id: Long) { _state.value = _state.value.copy(selectedAddressId = id) }

    fun uploadPhotos(uris: List<Uri>, context: android.content.Context) {
        val s = _state.value
        val remaining = 3 - s.photos.size
        val toUpload = uris.take(remaining)
        if (toUpload.isEmpty()) {
            _state.value = s.copy(error = "Maksimal 3 foto")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(
                uploadingCount = _state.value.uploadingCount + toUpload.size,
                pendingUris = _state.value.pendingUris + toUpload,
                error = null
            )
            for (uri in toUpload) {
                try {
                    val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("Berkas tidak bisa dibaca")
                    }
                    if (bytes.size > 5 * 1024 * 1024) throw IllegalStateException("Ukuran foto maksimal 5 MB")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val ext = if (mime.contains("png")) "png" else "jpg"
                    val body = okhttp3.MultipartBody.Part.createFormData(
                        "file",
                        "masalah.$ext",
                        bytes.toRequestBody(mime.toMediaType())
                    )
                    val res = api.uploadPhoto(body)
                    val url = res["url"] ?: throw IllegalStateException("Respon unggahan tidak valid")
                    // Drop the local preview once the server copy exists, otherwise the
                    // same photo renders twice: once undeletable (URI) and once deletable (URL).
                    _state.value = _state.value.copy(
                        photos = (_state.value.photos + url).distinct(),
                        pendingUris = _state.value.pendingUris - uri,
                        uploadingCount = _state.value.uploadingCount - 1
                    )
                } catch (e: Exception) {
                    _state.value = _state.value.copy(
                        pendingUris = _state.value.pendingUris - uri,
                        uploadingCount = _state.value.uploadingCount - 1,
                        error = e.cleanApiError()
                    )
                }
            }
        }
    }

    fun removePhoto(url: String) {
        _state.value = _state.value.copy(photos = _state.value.photos - url)
    }

    fun useCurrentLocation(context: android.content.Context) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLocating = true, error = null)
            try {
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    _state.value = _state.value.copy(isLocating = false, error = "Izin lokasi diperlukan")
                    return@launch
                }
                val client = LocationServices.getFusedLocationProviderClient(context)
                val location = client.lastLocation.await()
                if (location == null) {
                    _state.value = _state.value.copy(isLocating = false, error = "Lokasi tidak tersedia. Coba lagi di tempat terbuka.")
                    return@launch
                }
                val addressText = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        val geocoder = Geocoder(context, Locale.forLanguageTag("id"))
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(location.latitude, location.longitude, 1)
                            ?.firstOrNull()?.getAddressLine(0)
                    } catch (e: Exception) { null }
                } ?: "Lokasi saya (${location.latitude}, ${location.longitude})"

                val address = orderRepository.addAddress(
                    AddressUpsertRequest(
                        label = "Lokasi saya",
                        fullAddress = addressText,
                        lat = location.latitude,
                        lng = location.longitude,
                        isPrimary = true
                    )
                )
                _state.value = _state.value.copy(
                    isLocating = false,
                    addresses = _state.value.addresses.map { it.copy(isPrimary = false) } + address,
                    selectedAddressId = address.id
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLocating = false, error = e.cleanApiError())
            }
        }
    }

    /** Saves a hand-picked map point as a new address and selects it for this order. */
    fun usePickedLocation(context: android.content.Context, lat: Double, lng: Double) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLocating = true, error = null)
            try {
                val addressText = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        val geocoder = Geocoder(context, Locale.forLanguageTag("id"))
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0)
                    } catch (e: Exception) { null }
                } ?: "Pin peta (%.5f, %.5f)".format(Locale.US, lat, lng)
                val address = orderRepository.addAddress(
                    AddressUpsertRequest(
                        label = "Lokasi pin",
                        fullAddress = addressText,
                        lat = lat,
                        lng = lng,
                        isPrimary = false
                    )
                )
                _state.value = _state.value.copy(
                    isLocating = false,
                    addresses = _state.value.addresses + address,
                    selectedAddressId = address.id
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLocating = false, error = e.cleanApiError())
            }
        }
    }

    fun submit(onDone: (Long) -> Unit) {
        val s = _state.value
        if (s.isSubmitting) return
        if (s.description.isBlank()) { _state.value = s.copy(error = "Ceritakan masalahnya"); return }
        if (s.customTime == null) {
            _state.value = s.copy(showSlotError = true)
            return
        }
        val serviceId = s.selectedServiceId ?: return
        val addressId = s.selectedAddressId ?: return
        _state.value = s.copy(isSubmitting = true, error = null)
        viewModelScope.launch {
            try {
                val order = orderRepository.createOrder(
                    CreateOrderRequest(
                        serviceId = serviceId,
                        description = s.description.trim(),
                        addressId = addressId,
                        scheduledDate = s.date,
                        slotId = s.selectedSlotId ?: -1,
                        customTime = s.customTime,
                        photoUrls = s.photos,
                        severity = s.severity
                    )
                )
                onDone(order.id)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSubmitting = false, error = e.cleanApiError())
            }
        }
    }
}

private fun tomorrowString(): String =
    java.time.LocalDate.now().plusDays(1).toString()

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun OrderFormScreen(
    preselectedServiceId: Long?,
    onDone: (Long) -> Unit,
    onBack: () -> Unit,
    onPayUnpaid: (Long) -> Unit = {},
    onCancelUnpaid: () -> Unit = {},
    viewModel: OrderFormViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(preselectedServiceId) { viewModel.load(preselectedServiceId) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(3)
    ) { uris -> if (uris.isNotEmpty()) viewModel.uploadPhotos(uris, context) }

    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { viewModel.uploadPhotos(listOf(it), context) }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) viewModel.useCurrentLocation(context) }

    if (state.isLoadingServices) {
        LoadingView()
        return
    }
    if (state.error != null && state.services.isEmpty()) {
        ErrorView(message = state.error!!, onRetry = { viewModel.load(preselectedServiceId) })
        return
    }

    val previewMultiplier = when (state.severity) { "RINGAN" -> 1.0; "BERAT" -> 1.6; else -> 1.3 }
    val previewServiceTotal = (state.selectedService?.basePrice ?: 0L) * previewMultiplier
    val previewTotal = previewServiceTotal + (state.selectedService?.visitFee ?: 0L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(TKColor.Ink)
    ) {
        ScreenHeader("Pemesanan", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TKSpacing.Screen)
        ) {
            state.blockingOrder?.let { blocked ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(TKColor.OrangeSoft).padding(14.dp)
                ) {
                    Text(
                        "Transaksi ${blocked.code} belum dibayar",
                        color = TKColor.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Bayar atau batalkan dulu sebelum membuat pesanan baru.",
                        color = TKColor.CreamText,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TKPrimaryButton("Bayar sekarang", onClick = { onPayUnpaid(blocked.id) })
                        TKSecondaryButton("Batalkan", onClick = {
                            viewModel.cancelBlocking()
                            onCancelUnpaid()
                        })
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            // selected service card
            state.selectedService?.let { service ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(TKShape.Card)
                        .background(TKColor.Orange)
                        .padding(TKSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        serviceIcon(service.icon),
                        null,
                        tint = TKColor.TextOnAccent,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(service.name, color = TKColor.TextOnAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Biaya jasa ${Format.rupiah(service.basePrice)}", color = TKColor.TextOnAccent, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            // service picker (compact). LazyRow so a large catalog never overflows.
            FormSectionHeader(Icons.Filled.Build, "Layanan")
            Spacer(Modifier.height(TKSpacing.Xs))
            val chipHaptic = rememberTkHaptics()
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.services, key = { it.id }) { service ->
                    key(service.id) {
                        val selected = service.id == state.selectedServiceId
                        val chipDuration = rememberMotionDuration(TKMotionDurations.Short)
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) TKColor.Orange else TKColor.InkSoft,
                            animationSpec = tween(chipDuration, easing = TKMotionEasing.Standard),
                            label = "serviceChipBg"
                        )
                        val chipFg by animateColorAsState(
                            targetValue = if (selected) TKColor.TextOnAccent else TKColor.Mist,
                            animationSpec = tween(chipDuration, easing = TKMotionEasing.Standard),
                            label = "serviceChipFg"
                        )
                        val chipPress = remember { MutableInteractionSource() }
                        Text(
                            service.name,
                            color = chipFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(interactionSource = chipPress) { chipHaptic(); viewModel.selectService(service.id) }
                                .tkPressScale(chipPress, pressedScale = 0.94f)
                                .background(chipBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            FormSectionHeader(Icons.Filled.Description, "Ceritakan masalahnya")
            Spacer(Modifier.height(TKSpacing.Xs))
            TextFieldDark(
                value = state.description,
                onValueChange = viewModel::onDescription,
                placeholder = "Contoh: Stopkontak di ruang tamu tidak menyala.",
                accessibilityLabel = "Ceritakan masalahnya",
                minLines = 3,
                singleLine = false,
                isError = state.error == "Ceritakan masalahnya"
            )
            Spacer(Modifier.height(18.dp))

            FormSectionHeader(Icons.Filled.WarningAmber, "Tingkat kerusakan")
            Spacer(Modifier.height(TKSpacing.Xs))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("RINGAN" to "Ringan", "SEDANG" to "Sedang", "BERAT" to "Berat").forEach { (value, label) ->
                    key(value) {
                        val selected = state.severity == value
                        val chipDuration = rememberMotionDuration(TKMotionDurations.Short)
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) TKColor.Orange else TKColor.Card,
                            animationSpec = tween(chipDuration, easing = TKMotionEasing.Standard),
                            label = "severityChipBg"
                        )
                        val chipFg by animateColorAsState(
                            targetValue = if (selected) TKColor.TextOnAccent else TKColor.Mist,
                            animationSpec = tween(chipDuration, easing = TKMotionEasing.Standard),
                            label = "severityChipFg"
                        )
                        val chipPress = remember { MutableInteractionSource() }
                        Text(
                            label,
                            color = chipFg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(interactionSource = chipPress) { chipHaptic(); viewModel.onSeverity(value) }
                                .tkPressScale(chipPress, pressedScale = 0.94f)
                                .background(chipBg)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val previewService = previewServiceTotal
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(TKColor.Card).padding(14.dp)
            ) {
                Text("Rincian biaya", color = TKColor.Mist, fontSize = 12.sp)
                Text("Jasa (${state.severity.lowercase()}): ${Format.rupiah(previewService.toLong())}", color = TKColor.White, fontSize = 13.sp)
                Text("Kunjungan: ${Format.rupiah(state.selectedService?.visitFee ?: 0L)}", color = TKColor.White, fontSize = 13.sp)
                Text("Estimasi total: ${Format.rupiah(previewTotal.toLong())}", color = TKColor.AccentText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(18.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = TKColor.TextAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Foto masalah (opsional)", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val file = File(context.cacheDir, "camera-${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    cameraUri = uri
                    cameraLauncher.launch(uri)
                }) { Text("Ambil foto", color = TKColor.AccentText, fontSize = 12.sp) }
            }
            Spacer(Modifier.height(4.dp))
            var zoomModel by remember { mutableStateOf<Any?>(null) }
            zoomModel?.let { model ->
                AlertDialog(
        shape = TKShape.Sheet,
                    onDismissRequest = { zoomModel = null },
                    confirmButton = { TextButton(onClick = { zoomModel = null }) { Text("Tutup") } },
                    text = {
                        AsyncImage(
                            model = model,
                            contentDescription = "Pratinjau foto",
                            modifier = Modifier.fillMaxWidth().height(320.dp).clip(TKShape.Media)
                        )
                    }
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.pendingUris, key = { it.toString() }) { uri ->
                    Box(modifier = Modifier.clickable { zoomModel = uri }) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Pratinjau foto yang dipilih",
                            modifier = Modifier.size(96.dp).clip(TKShape.Media).border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Media).background(TKColor.InkSoft)
                        )
                        // Clear "still uploading" state so it never looks like a stuck duplicate.
                        Box(
                            Modifier.size(96.dp).clip(TKShape.Media)
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = TKColor.AccentText,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
                items(state.photos, key = { it }) { url ->
                    Box {
                        AsyncImage(
                            model = url.let { "${id.tukangkilat.app.BuildConfig.BASE_URL}$it" },
                            contentDescription = "Foto masalah",
                            modifier = Modifier
                                .size(96.dp)
                                .clip(TKShape.Media)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Media)
                                .background(TKColor.InkSoft)
                                .clickable {
                                    zoomModel = "${id.tukangkilat.app.BuildConfig.BASE_URL}$url"
                                }
                        )
                        IconButton(
                            onClick = { viewModel.removePhoto(url) },
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Icon(Icons.Filled.Cancel, "Hapus", tint = TKColor.White)
                        }
                    }
                }
                if (state.photos.size < 3) {
                    item {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(TKShape.Media)
                                .border(1.5.dp, TKColor.Orange, TKShape.Media)
                                .background(TKColor.InkSoft)
                                .clickable {
                                    photoPicker.launch(
                                        androidx.activity.result.PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (state.uploadingCount > 0) {
                                CircularProgressIndicator(color = TKColor.AccentText, modifier = Modifier.size(24.dp))
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.AddAPhoto, "Tambah foto", tint = TKColor.TextAccent)
                                    Text("Tambah", color = TKColor.AccentText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            FormSectionHeader(Icons.Filled.CalendarMonth, "Jadwal kunjungan")
            Spacer(Modifier.height(TKSpacing.Xs))
            DateSelector(date = state.date, onDate = viewModel::onDate)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Slot tersedia", color = TKColor.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (state.isLoadingSlots) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = TKColor.AccentText, strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.height(6.dp))
            val availableSlots = state.slots.filter { it.available }
            if (availableSlots.isEmpty()) {
                Text(
                    if (state.isLoadingSlots) "Memuat slot..." else "Slot tanggal ini habis. Atur jam manual di bawah.",
                    color = TKColor.Mist, fontSize = 12.sp
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableSlots, key = { it.id }) { slot ->
                        val selected = slot.id == state.selectedSlotId
                        val slotDuration = rememberMotionDuration(TKMotionDurations.Short)
                        val slotBg by animateColorAsState(
                            targetValue = if (selected) TKColor.Orange else TKColor.Card,
                            animationSpec = tween(slotDuration, easing = TKMotionEasing.Standard),
                            label = "slotBg"
                        )
                        val slotFg by animateColorAsState(
                            targetValue = if (selected) TKColor.TextOnAccent else TKColor.Mist,
                            animationSpec = tween(slotDuration, easing = TKMotionEasing.Standard),
                            label = "slotFg"
                        )
                        Text(
                            "${slot.label} · sisa ${slot.remaining}",
                            color = slotFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { viewModel.selectSlot(slot) }
                                .background(slotBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (state.customTime != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(TKColor.Card).padding(14.dp)
                ) {
                    Text("Jadwal kamu sudah diatur", color = TKColor.Mist, fontSize = 12.sp)
                    Text(
                        scheduleSummary(state.date, state.customTime!!),
                        color = TKColor.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Atau atur jam manual dengan memutar jam dan menit.",
                color = TKColor.Mist,
                fontSize = 12.sp
            )
            if (state.showSlotError) {
                Text("Pilih jam kunjungan", color = TKColor.Red, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            var showTimePicker by remember { mutableStateOf(false) }
            if (showTimePicker) {
                TimeWheelDialog(
                    initial = state.customTime,
                    onDismiss = { showTimePicker = false },
                    onConfirm = {
                        viewModel.onCustomTime(it)
                        showTimePicker = false
                    }
                )
            }
            TextButton(onClick = { showTimePicker = true }) {
                Text(
                    if (state.customTime != null) "Jam dipilih: ${state.customTime} · ketuk untuk ubah"
                    else "Pilih jam kunjungan sendiri"
                )
            }
            Spacer(Modifier.height(18.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = TKColor.TextAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Alamat kunjungan", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                AddressPickerDialog(
                    addresses = state.addresses,
                    selectedId = state.selectedAddressId,
                    onSelect = viewModel::selectAddress
                )
            }
            Spacer(Modifier.height(TKSpacing.Xs))
            var showMapPicker by remember { mutableStateOf(false) }
            state.selectedAddress?.let { address ->
                Text(address.label, color = TKColor.Mist, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(address.fullAddress, color = TKColor.White, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                OsmMap(
                    centerLat = address.lat,
                    centerLng = address.lng,
                    markers = listOf(MapMarker(address.lat, address.lng, address.label, isHome = true)),
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showMapPicker = true }) {
                    Icon(Icons.Filled.EditLocationAlt, "Atur pin", tint = TKColor.TextAccent)
                    Spacer(Modifier.width(TKSpacing.Xs))
                    Text("Geser pin lokasi di peta", color = TKColor.AccentText, fontWeight = FontWeight.SemiBold)
                }
            }
            if (showMapPicker) {
                val base = state.selectedAddress
                MapPickerDialog(
                    initialLat = base?.lat ?: -6.2,
                    initialLng = base?.lng ?: 106.816,
                    onDismiss = { showMapPicker = false },
                    onConfirm = { lat, lng ->
                        showMapPicker = false
                        viewModel.usePickedLocation(context, lat, lng)
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = { locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                enabled = !state.isLocating
            ) {
                Icon(Icons.Filled.MyLocation, "Gunakan lokasi saya", tint = TKColor.TextAccent)
                Spacer(Modifier.width(TKSpacing.Xs))
                Text(
                    if (state.isLocating) "Mencari lokasi..." else "Gunakan lokasi saya",
                    color = TKColor.AccentText,
                    fontWeight = FontWeight.SemiBold
                )
            }

            state.error?.let {
                Spacer(Modifier.height(TKSpacing.Xs))
                Text(it, color = TKColor.Red, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(16.dp))
        }
        Surface(color = TKColor.Ink, shadowElevation = 8.dp) {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(color = TKColor.InkLine)
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = TKSpacing.Screen, vertical = TKSpacing.Sm)
                ) {
                    if (state.selectedService != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Estimasi total", color = TKColor.Mist, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(
                                Format.rupiah(previewTotal.toLong()),
                                color = TKColor.AccentText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Spacer(Modifier.height(TKSpacing.Xs))
                    }
                    if (!state.canSubmit && !state.isSubmitting && state.blockingOrder == null) {
                        val hint = when {
                            state.selectedServiceId == null -> "Pilih layanan dulu untuk melanjutkan."
                            state.description.isBlank() -> "Ceritakan masalahnya dulu untuk melanjutkan."
                            state.customTime == null -> "Pilih jam kunjungan dulu untuk melanjutkan."
                            state.selectedAddressId == null -> "Pilih alamat kunjungan dulu untuk melanjutkan."
                            else -> null
                        }
                        hint?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(TKSpacing.Xs))
                        }
                    }
                    if (state.isSubmitting) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = TKColor.AccentText)
                        }
                    } else {
                        TKPrimaryButton(
                            "Lanjut ke pembayaran",
                            onClick = { viewModel.submit(onDone) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = state.canSubmit && state.blockingOrder == null
                        )
                    }
                }
            }
        }
    }
}

/** Icon plus title used to split the long order form into scannable sections. */
@Composable
private fun FormSectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = TKColor.TextAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
private fun DateSelector(date: String, onDate: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val parsed = runCatching { java.time.LocalDate.parse(date) }.getOrDefault(java.time.LocalDate.now())
    val label = parsed.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.forLanguageTag("id")))

    if (showPicker) {
        TKCalendarDialog(
            initial = parsed,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                onDate(picked.toString())
                showPicker = false
            }
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Card)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { showPicker = true }
            .padding(TKSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.CalendarMonth, "Tanggal", tint = TKColor.TextAccent)
        Spacer(Modifier.width(12.dp))
        Text(
            label.replaceFirstChar { it.uppercase() },
            color = TKColor.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Text("Ubah", color = TKColor.AccentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun AddressPickerDialog(
    addresses: List<AddressDto>,
    selectedId: Long?,
    onSelect: (Long) -> Unit
) {
    var show by remember { mutableStateOf(false) }
    Text(
        "Ubah",
        color = TKColor.AccentText,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        modifier = Modifier
            .clickable { show = true }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
    if (show) {
        AlertDialog(
        shape = TKShape.Sheet,
            onDismissRequest = { show = false },
            confirmButton = { TextButton(onClick = { show = false }) { Text("Tutup", color = TKColor.AccentText) } },
            containerColor = TKColor.InkSoft,
            title = { Text("Pilih alamat", color = TKColor.White) },
            text = {
                Column {
                    addresses.forEach { address ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(TKShape.Media)
                                .clickable { onSelect(address.id); show = false }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = address.id == selectedId,
                                onClick = { onSelect(address.id); show = false },
                                colors = RadioButtonDefaults.colors(selectedColor = TKColor.AccentText, unselectedColor = TKColor.Mist)
                            )
                            Spacer(Modifier.width(TKSpacing.Xs))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(address.label, color = TKColor.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text(address.fullAddress, color = TKColor.Mist, fontSize = 12.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (addresses.isEmpty()) {
                        Text("Belum ada alamat tersimpan. Gunakan \"Gunakan lokasi saya\".", color = TKColor.Mist, fontSize = 13.sp)
                    }
                }
            }
        )
    }
}

/** e.g. "Senin, 08 Desember 2026 pukul 14.35 WIB". */
internal fun scheduleSummary(date: String, time: String): String {
    val label = runCatching {
        java.time.LocalDate.parse(date).format(
            java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.forLanguageTag("id"))
        )
    }.getOrDefault(date)
    return "$label pukul ${time.replace(":", ".")} WIB"
}

@Composable
private fun TimeWheelDialog(initial: String?, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val parts = initial?.split(":")?.mapNotNull { it.toIntOrNull() }
    val now = java.time.LocalTime.now()
    var hour by remember { androidx.compose.runtime.mutableIntStateOf(parts?.getOrNull(0) ?: now.hour) }
    var minute by remember { androidx.compose.runtime.mutableIntStateOf(parts?.getOrNull(1) ?: now.minute) }
    AlertDialog(
        shape = TKShape.Sheet,
        onDismissRequest = onDismiss,
        title = { Text("Pilih jam kunjungan") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WheelColumn((0..23).map { "%02d".format(it) }, hour) { hour = it }
                    Text(
                        ":",
                        color = TKColor.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    WheelColumn((0..59).map { "%02d".format(it) }, minute) { minute = it }
                }
                Spacer(Modifier.height(8.dp))
                Text("Jam kunjungan: %02d:%02d WIB".format(hour, minute), color = TKColor.TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm("%02d:%02d".format(hour, minute)) }) { Text("Pakai jam ini") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun WheelColumn(items: List<String>, selected: Int, onSelected: (Int) -> Unit) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = selected)
    val fling = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(listState)
    val activeIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { onSelected(it) }
    }
    Box(modifier = Modifier.height(132.dp).width(64.dp)) {
        androidx.compose.foundation.lazy.LazyColumn(
            state = listState,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = 44.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(count = items.size) { index ->
                val active = index == activeIndex
                Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                    Text(
                        items[index],
                        color = if (active) TKColor.AccentText else TKColor.Mist,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                        fontSize = if (active) 22.sp else 16.sp
                    )
                }
            }
        }
        Box(
            Modifier.align(Alignment.Center).fillMaxWidth().height(44.dp)
                .border(1.dp, TKColor.AccentText, RoundedCornerShape(12.dp))
        )
    }
}
