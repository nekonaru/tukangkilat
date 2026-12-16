package id.tukangkilat.app.ui.consumer

import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.data.ws.WsManager
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.map.MapMarker
import id.tukangkilat.app.ui.map.OsmMap
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.app.ui.util.SignaturePad
import id.tukangkilat.app.util.OrderReminder
import java.text.SimpleDateFormat
import java.util.Locale
import id.tukangkilat.shared.ChecklistItemDto
import id.tukangkilat.shared.OrderDto
import id.tukangkilat.shared.OrderStatus
import id.tukangkilat.shared.SignatureRequest
import id.tukangkilat.shared.UpdateChecklistRequest
import id.tukangkilat.shared.PaymentStatus
import id.tukangkilat.shared.WsEventType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

data class StatusUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val order: OrderDto? = null,
    val snackbar: String? = null,
    val isCancelling: Boolean = false,
    val checklist: List<ChecklistItemDto> = emptyList(),
    val showSignature: Boolean = false
)

@HiltViewModel
class OrderStatusViewModel @Inject constructor(
    private val orderRepository: OrderRepository,
    private val wsManager: WsManager,
    private val api: ApiService
) : ViewModel() {

    private val _state = MutableStateFlow(StatusUiState())
    val state: StateFlow<StatusUiState> = _state.asStateFlow()
    private var pollJob: kotlinx.coroutines.Job? = null
    private var wsJob: kotlinx.coroutines.Job? = null
    @Volatile private var pollActive = true

    fun setPollActive(value: Boolean) { pollActive = value }

    fun load(orderId: Long) {
        pollJob?.cancel()
        wsJob?.cancel()
        viewModelScope.launch {
            try {
                val order = orderRepository.detail(orderId)
                val checklist = runCatching { api.checklist(orderId) }.getOrDefault(emptyList())
                _state.value = StatusUiState(isLoading = false, order = order, checklist = checklist)
            } catch (e: Exception) {
                _state.value = StatusUiState(isLoading = false, error = e.cleanApiError())
            }
        }
        wsJob = viewModelScope.launch {
            wsManager.events.collect { event ->
                if (event.type == WsEventType.ORDER_STATUS && event.orderId == orderId) {
                    refreshSilently(orderId)
                }
                if (event.type == WsEventType.TECHNICIAN_LOCATION && event.orderId == orderId) {
                    refreshSilently(orderId)
                }
            }
        }
        pollJob = viewModelScope.launch {
            while (true) {
                delay(6_000)
                if (pollActive) refreshSilently(orderId)
            }
        }
    }

    private suspend fun refreshSilently(orderId: Long) {
        try {
            val order = orderRepository.detail(orderId)
            // While the technician is on the job, keep the checklist in sync too.
            val tracking = order.status in setOf(
                OrderStatus.TIBA, OrderStatus.SEDANG_BEKERJA, OrderStatus.MENUNGGU_KONFIRMASI,
                OrderStatus.KUNJUNGAN_ULANG, OrderStatus.DILAPORKAN
            )
            val checklist = if (tracking) {
                runCatching { api.checklist(orderId) }.getOrDefault(_state.value.checklist)
            } else _state.value.checklist
            _state.value = _state.value.copy(order = order, checklist = checklist)
        } catch (_: Exception) {}
    }

    fun setSnackbar(message: String) { _state.value = _state.value.copy(snackbar = message) }

    fun toggleSignature() { _state.value = _state.value.copy(showSignature = !_state.value.showSignature) }

    fun payWithWallet(orderId: Long) {
        viewModelScope.launch {
            try {
                api.payWithWallet(orderId)
                _state.value = _state.value.copy(snackbar = "Pembayaran dompet berhasil")
                load(orderId)
            } catch (e: Exception) { _state.value = _state.value.copy(snackbar = e.cleanApiError()) }
        }
    }

    fun saveSignature(orderId: Long, dataUrl: String) {
        viewModelScope.launch {
            try {
                api.saveSignature(orderId, SignatureRequest(dataUrl, "KONSUMEN"))
                _state.value = _state.value.copy(showSignature = false, snackbar = "Tanda tangan tersimpan")
            } catch (e: Exception) { _state.value = _state.value.copy(snackbar = e.cleanApiError()) }
        }
    }

    fun toggleChecklist(orderId: Long, id: Long, done: Boolean, photoUrl: String, note: String) {
        viewModelScope.launch {
            try {
                val updated = api.updateChecklist(orderId, id, UpdateChecklistRequest(done, photoUrl, note))
                val current = _state.value.checklist.toMutableList()
                val index = current.indexOfFirst { it.id == id }
                if (index >= 0) current[index] = updated
                _state.value = _state.value.copy(checklist = current)
            } catch (e: Exception) { _state.value = _state.value.copy(snackbar = e.cleanApiError()) }
        }
    }

    fun clearSnackbar() { _state.value = _state.value.copy(snackbar = null) }

    fun cancel(orderId: Long, reason: String) {
        if (reason.isBlank()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isCancelling = true)
            try {
                val result = orderRepository.cancel(orderId, reason)
                _state.value = _state.value.copy(
                    isCancelling = false,
                    order = result,
                    snackbar = "Pesanan dibatalkan"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isCancelling = false, snackbar = e.cleanApiError())
            }
        }
    }
}

private val CANCELABLE = setOf(
    OrderStatus.MENUNGGU_PEMBAYARAN,
    OrderStatus.PEMBAYARAN_GAGAL,
    OrderStatus.MENCARI_TEKNISI,
    OrderStatus.TEKNISI_DITEMUKAN
)

@Composable
fun OrderStatusScreen(
    orderId: Long,
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    onBecomeSearching: () -> Unit,
    onWorkDone: () -> Unit,
    viewModel: OrderStatusViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showCancelDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(orderId) { viewModel.load(orderId) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.setPollActive(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.setPollActive(false) }
    LaunchedEffect(state.snackbar) {
        state.snackbar?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    when {
        state.isLoading -> LoadingView(onTimeout = { viewModel.load(orderId) })
        state.error != null && state.order == null -> ErrorView(message = state.error!!, onRetry = { viewModel.load(orderId) })
        else -> {
            val order = state.order!!
            Scaffold(
                containerColor = TKColor.Ink,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(TKColor.Ink)
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Kembali", tint = TKColor.White) }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Status pesanan", color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(order.code, color = TKColor.Mist, fontSize = 12.sp)
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (order.paymentStatus == PaymentStatus.LUNAS) TKColor.Green else TKColor.OrangeSoft)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        if (order.paymentStatus == PaymentStatus.LUNAS) "Sudah dibayar" else "Belum dibayar",
                                        color = if (order.paymentStatus == PaymentStatus.LUNAS) TKColor.TextOnGreen else TKColor.TextOnCream,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    // orange accent line like the design
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(TKColor.Orange))

                    Column(modifier = Modifier.padding(horizontal = TKSpacing.Sm)) {
                        when (order.status) {
                            OrderStatus.DIBATALKAN -> {
                                Spacer(Modifier.height(24.dp))
                                CancelledCard()
                                return@Column
                            }
                            OrderStatus.MENUNGGU_KONFIRMASI -> {
                                Spacer(Modifier.height(18.dp))
                                Text("Pekerjaan selesai!", color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                                Spacer(Modifier.height(10.dp))
                                TKPrimaryButton("Lihat bukti pekerjaan", onClick = onWorkDone, modifier = Modifier.fillMaxWidth())
                                return@Column
                            }
                            OrderStatus.DILAPORKAN -> {
                                Spacer(Modifier.height(18.dp))
                                InfoBanner("Laporan kamu sedang kami proses. Admin akan menjadwalkan kunjungan ulang.")
                                return@Column
                            }
                            OrderStatus.KUNJUNGAN_ULANG -> {
                                Spacer(Modifier.height(18.dp))
                                InfoBanner("Kunjungan ulang dijadwalkan. Menunggu teknisi menerima tawaran.")
                                return@Column
                            }
                            else -> Unit
                        }

                        // map
                        OsmMap(
                            centerLat = order.technicianLat ?: order.addressLat,
                            centerLng = order.technicianLng ?: order.addressLng,
                            markers = buildList {
                                add(MapMarker(order.addressLat, order.addressLng, order.addressLabel, isHome = true))
                                val tLat = order.technicianLat
                                val tLng = order.technicianLng
                                if (tLat != null && tLng != null) {
                                    add(MapMarker(tLat, tLng, order.technician?.fullName ?: "Teknisi", isHome = false))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                        Spacer(Modifier.height(12.dp))

                        // ETA
                        order.eta?.let { eta ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Schedule, "Jadwal", tint = TKColor.TextAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(TKSpacing.Xs))
                                Column {
                                    Text("Tiba sekitar ${eta.arriveAt}", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(
                                        "Teknisi berjarak %.1f km · ±%d menit".format(eta.distanceKm, eta.minutes),
                                        color = TKColor.Mist,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }

                        // technician card
                        order.technician?.let { tech ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(TKShape.Card)
                                    .background(TKColor.Card)
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AvatarCircle(tech.fullName, size = 52)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(tech.fullName, color = TKColor.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                        Text(
                                            "★ %.1f · %d pekerjaan".format(tech.ratingAvg, tech.jobsCount),
                                            color = TKColor.CreamText,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!tech.phone.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            tech.phone?.let { phone ->
                                                context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$phone".toUri()))
                                            }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = TKShape.Media,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.Mist),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.TextPrimary)
                                    ) {
                                        Icon(Icons.Filled.Phone, "Telepon", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(TKSpacing.Xs))
                                        Text("Telepon", fontWeight = FontWeight.SemiBold)
                                    }
                                    }
                                    OutlinedButton(
                                        onClick = onOpenChat,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = TKShape.Media,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.Mist),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.TextPrimary)
                                    ) {
                                        Icon(Icons.Filled.Chat, "Chat", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(TKSpacing.Xs))
                                        Text("Pesan", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }

                        if (order.status == id.tukangkilat.shared.OrderStatus.MENUNGGU_PEMBAYARAN) {
                            TKButton("Bayar dengan dompet", { viewModel.payWithWallet(orderId) }, variant = TKButtonVariant.Tonal)
                            Spacer(Modifier.height(TKSpacing.Xs))
                        }

                        if (state.checklist.isNotEmpty()) {
                            SectionLabel("Daftar pekerjaan")
                            state.checklist.forEach { step ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = step.done, onCheckedChange = { viewModel.toggleChecklist(orderId, step.id, it, step.photoUrl, step.note) })
                                    Text(step.title, modifier = Modifier.weight(1f))
                                    if (step.done) Text("Selesai", color = MaterialTheme.colorScheme.tertiary)
                                }
                            }
                            TextButton(onClick = viewModel::toggleSignature) { Text("Tanda tangani pekerjaan") }
                            if (state.showSignature) SignaturePad { viewModel.saveSignature(orderId, it) }
                        }

                        // timeline
                        SlaCountdownCard(order = order)
                        Spacer(Modifier.height(TKSpacing.Xs))
                        TimelineCard(order = order)
                        Spacer(Modifier.height(TKSpacing.Sm))

                        if (order.status in setOf(
                                id.tukangkilat.shared.OrderStatus.MENCARI_TEKNISI,
                                id.tukangkilat.shared.OrderStatus.TEKNISI_DITEMUKAN
                            )) {
                            OutlinedButton(
                                onClick = onBecomeSearching,
                                modifier = Modifier.fillMaxWidth().heightIn(min = TKSpacing.MinTouch),
                                shape = TKShape.Button
                            ) { Text("Cari teknisi pengganti") }
                            Spacer(Modifier.height(TKSpacing.Xs))
                        }

                        val reminderMillis = remember(order.scheduledDate, order.slotLabel) {
                            try {
                                val time = order.slotLabel.take(5).replace('.', ':')
                                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                                    .parse("${order.scheduledDate} $time")?.time?.minus(3_600_000L)
                            } catch (e: Exception) { null }
                        }
                        val notificationPermission = rememberLauncherForActivityResult(
                            ActivityResultContracts.RequestPermission()
                        ) { granted ->
                            if (granted && reminderMillis != null && reminderMillis > System.currentTimeMillis()) {
                                OrderReminder.schedule(context, orderId, "Pesanan ${order.code}", reminderMillis)
                            } else {
                                viewModel.setSnackbar("Gagal menjadwalkan pengingat: periksa izin notifikasi dan jadwal")
                            }
                        }
                        TextButton(onClick = {
                            if (android.os.Build.VERSION.SDK_INT >= 33) {
                                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }) { Text("Ingatkan 1 jam sebelum") }

                        if (order.status in CANCELABLE) {
                            OutlinedButton(
                                onClick = { showCancelDialog = true },
                                enabled = !state.isCancelling,
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.Red),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.Red)
                            ) {
                                Text("Batalkan pesanan", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showCancelDialog) {
        CancelDialog(
            onDismiss = { showCancelDialog = false },
            isSubmitting = state.isCancelling,
            onConfirm = { reason -> viewModel.cancel(orderId, reason); showCancelDialog = false }
        )
    }
}

@Composable
private fun InfoBanner(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Media)
            .background(TKColor.Cream)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Info, "Informasi", tint = TKColor.TextAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = TKColor.CreamText, fontSize = 13.sp)
    }
}

@Composable
private fun CancelledCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .background(TKColor.RedSoft)
            .padding(18.dp)
    ) {
        Text("Pesanan dibatalkan", color = TKColor.RedDeep, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Spacer(Modifier.height(6.dp))
        Text("Dana yang sudah dibayar akan dikembalikan penuh jika applicable. Hubungi bantuan bila ada kendala.",
            color = TKColor.RedDeep, fontSize = 13.sp)
    }
}

@Composable
private fun TimelineCard(order: OrderDto) {
    val steps = listOf(
        OrderStatus.TEKNISI_DITEMUKAN to "Teknisi ditemukan",
        OrderStatus.DALAM_PERJALANAN to "Dalam perjalanan",
        OrderStatus.TIBA to "Tiba",
        OrderStatus.SEDANG_BEKERJA to "Sedang bekerja"
    )
    val eventTimes = order.events.associate { it.status to it.createdAt }
    val reached = steps.filter { (status, _) -> status in eventTimes || order.status.ordinal >= status.ordinal }
    val currentIndex = steps.indexOfFirst { (status, _) -> status !in eventTimes }
    val dotDuration = rememberMotionDuration(TKMotionDurations.Short)
    val reduceMotion = rememberReduceMotion()
    val pulseScale = if (currentIndex >= 0 && !reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "statusPulse")
        val pulse by infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(
                tween(700, easing = TKMotionEasing.Standard),
                RepeatMode.Reverse
            ),
            label = "pulse"
        )
        pulse
    } else {
        1f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .background(TKColor.Orange)
            .padding(TKSpacing.Sm)
    ) {
        steps.forEachIndexed { index, (status, label) ->
            val eventTime = eventTimes[status]
            val isDone = eventTime != null
            val isCurrent = index == currentIndex
            val dotColor by animateColorAsState(
                targetValue = if (isDone) TKColor.TextOnAccent else TKColor.TextOnAccent.copy(alpha = 0.4f),
                animationSpec = tween(dotDuration, easing = TKMotionEasing.Standard),
                label = "stepDot"
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer {
                            val s = if (isCurrent) pulseScale else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    label,
                    color = TKColor.TextOnAccent,
                    fontWeight = if (isDone) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                if (eventTime != null) {
                    Text(formatTime(eventTime), color = TKColor.TextOnAccent, fontSize = 12.sp)
                }
            }
            if (index < steps.lastIndex) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .width(2.dp)
                        .height(18.dp)
                        .background(TKColor.TextOnAccent.copy(alpha = 0.5f))
                )
            }
        }
    }
}

private fun formatTime(iso: String): String =
    runCatching {
        OffsetDateTime.parse(iso).format(DateTimeFormatter.ofPattern("HH.mm"))
    }.getOrDefault("")

@Composable
private fun CancelDialog(
    onDismiss: () -> Unit,
    isSubmitting: Boolean,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val quickReasons = listOf("Berubah pikiran", "Teknisi terlalu lama", "Menemukan teknisi lain")

    AlertDialog(
        shape = TKShape.Sheet,
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = reason.isNotBlank() && !isSubmitting,
                onClick = { onConfirm(reason.trim()) }
            ) { Text("Batalkan pesanan", color = TKColor.Red) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kembali", color = TKColor.Mist) }
        },
        containerColor = TKColor.InkSoft,
        title = { Text("Batalkan pesanan?", color = TKColor.White) },
        text = {
            Column {
                Text("Alasan pembatalan:", color = TKColor.Mist, fontSize = 12.sp)
                Spacer(Modifier.height(TKSpacing.Xs))
                quickReasons.forEach { quick ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { reason = quick }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = reason == quick,
                            onClick = { reason = quick },
                            colors = RadioButtonDefaults.colors(selectedColor = TKColor.AccentText)
                        )
                        Spacer(Modifier.width(TKSpacing.Xs))
                        Text(quick, color = TKColor.White, fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(TKSpacing.Xs))
                TextFieldDark(reason, { reason = it }, placeholder = "Tulis alasan lain (opsional)", label = "Alasan lain (opsional)")
            }
        }
    )
}
@Composable
private fun SlaCountdownCard(order: OrderDto) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            now = System.currentTimeMillis()
        }
    }
    val deadline = remember(order.scheduledDate, order.slotLabel) {
        try {
            val time = order.slotLabel.take(5).replace('.', ':')
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                .parse("${order.scheduledDate} $time")?.time
        } catch (e: Exception) { null }
    }
    if (deadline == null) return
    val minutes = (deadline - now) / 60_000L
    val label = when {
        minutes > 0 -> "SLA: ${minutes / 60} jam ${minutes % 60} menit lagi"
        minutes > -120 -> "SLA terlewat ${-minutes} menit"
        else -> return
    }
    TKCard {
        Text(label, fontWeight = FontWeight.Bold, color = if (minutes > 0) TKColor.Orange else TKColor.Red)
        Text("Target kerja dimulai ${order.scheduledDate} · ${order.slotLabel}", fontSize = 12.sp)
    }
}
