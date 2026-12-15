package id.tukangkilat.app.ui.technician

import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import id.tukangkilat.app.ui.util.cleanApiError
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.repository.TechnicianRepository
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.data.ws.WsManager
import id.tukangkilat.app.ui.components.TKRowDivider
import id.tukangkilat.app.ui.components.TKListRow
import id.tukangkilat.app.ui.components.TKGroupedSection
import id.tukangkilat.app.ui.components.StatusChip
import id.tukangkilat.app.ui.components.TKTextButton
import id.tukangkilat.app.ui.components.ModeTukangChip
import id.tukangkilat.app.ui.components.SectionLabel
import id.tukangkilat.app.ui.components.AvatarCircle
import id.tukangkilat.app.ui.components.ErrorView
import id.tukangkilat.app.ui.components.LoadingView
import id.tukangkilat.app.ui.components.EmptyView
import id.tukangkilat.app.ui.components.TKMotionDurations
import id.tukangkilat.app.ui.components.TKMotionEasing
import id.tukangkilat.app.ui.components.rememberAppActive
import id.tukangkilat.app.ui.components.rememberMotionDuration
import id.tukangkilat.app.ui.components.rememberTkHaptics
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.theme.tukangKilatColors
import id.tukangkilat.shared.Format
import id.tukangkilat.shared.OfferDto
import id.tukangkilat.shared.OrderSummaryDto
import id.tukangkilat.shared.OrderStatus
import id.tukangkilat.shared.TechnicianProfileDto
import id.tukangkilat.shared.WsEventType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await

data class TechHomeUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val profile: TechnicianProfileDto? = null,
    val todayCount: Int = 0,
    val todayEarnings: Long = 0,
    val activeOrder: OrderSummaryDto? = null,
    val upcoming: List<OrderSummaryDto> = emptyList(),
    val offerCount: Int = 0,
    val snackbar: String? = null
)

@HiltViewModel
class TechHomeViewModel @Inject constructor(
    private val technicianRepository: TechnicianRepository,
    private val orderRepository: OrderRepository,
    private val wsManager: WsManager
) : ViewModel() {

    private val _state = MutableStateFlow(TechHomeUiState())
    val state: StateFlow<TechHomeUiState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            wsManager.events.collect { event ->
                if (event.type == WsEventType.OFFER_NEW || event.type == WsEventType.ORDER_STATUS) {
                    refresh()
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                val profile = technicianRepository.profile()
                val orders = technicianRepository.myOrders()
                val earnings = runCatching { technicianRepository.earnings() }.getOrNull()
                val offers = runCatching { technicianRepository.offers().size }.getOrDefault(0)
                val today = java.time.LocalDate.now().toString()
                val todayOrders = orders.filter { it.scheduledDate == today }
                val active = orders.firstOrNull {
                    it.status in setOf(
                        OrderStatus.TEKNISI_DITEMUKAN,
                        OrderStatus.DALAM_PERJALANAN,
                        OrderStatus.TIBA,
                        OrderStatus.SEDANG_BEKERJA
                    )
                }
                _state.value = _state.value.copy(
                    isLoading = false,
                    profile = profile,
                    todayCount = todayOrders.count { it.status == OrderStatus.SELESAI },
                    todayEarnings = earnings?.entries
                        ?.filter { it.finishedAt.take(10) == today }
                        ?.sumOf { it.net } ?: 0,
                    activeOrder = active,
                    upcoming = orders.filter {
                        it.status == OrderStatus.TEKNISI_DITEMUKAN && it.id != active?.id
                    }.sortedBy { it.scheduledDate + it.slotLabel }.take(5),
                    offerCount = offers,
                    error = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }
    }

    fun setOnline(online: Boolean) {
        viewModelScope.launch {
            try {
                technicianRepository.setOnline(online)
                _state.value = _state.value.copy(
                    profile = _state.value.profile?.copy(isOnline = online),
                    snackbar = if (online) "Kamu online, siap menerima tawaran" else "Kamu offline"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun sendLocationNow(context: android.content.Context) {
        viewModelScope.launch {
            try {
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.ACCESS_FINE_LOCATION
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    _state.value = _state.value.copy(snackbar = "Izin lokasi diperlukan untuk menerima tawaran")
                    return@launch
                }
                val client = LocationServices.getFusedLocationProviderClient(context)
                val request = com.google.android.gms.location.LocationRequest.Builder(
                    com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, 10_000L
                ).setMinUpdateIntervalMillis(5_000L).build()
                val fresh = kotlinx.coroutines.CompletableDeferred<android.location.Location?>()
                val callback = object : com.google.android.gms.location.LocationCallback() {
                    override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                        if (!fresh.isCompleted) fresh.complete(result.lastLocation)
                    }
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    client.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper())
                }
                val location = kotlinx.coroutines.withTimeoutOrNull(12_000L) { fresh.await() }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    client.removeLocationUpdates(callback)
                }
                val chosen = location ?: client.lastLocation.await()
                if (chosen != null) {
                    technicianRepository.sendLocation(chosen.latitude, chosen.longitude)
                } else {
                    _state.value = _state.value.copy(snackbar = "Lokasi belum tersedia. Coba lagi sebentar.")
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun clearSnackbar() { _state.value = _state.value.copy(snackbar = null) }
}

@Composable
fun TechHomeScreen(
    onOpenJob: (Long) -> Unit,
    onGoEarnings: () -> Unit,
    onOpenChats: () -> Unit = {},
    onWorkbench: () -> Unit = {},
    onOperations: () -> Unit = {},
    onEconomy: () -> Unit = {},
    viewModel: TechHomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var firstResume by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (firstResume) firstResume = false else viewModel.refresh()
    }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setOnline(true)
            viewModel.sendLocationNow(context)
        } else {
            // Surface the permission-required snackbar; stay offline so the
            // periodic location loop does not spam it every 15 seconds.
            viewModel.sendLocationNow(context)
        }
    }

    LaunchedEffect(state.snackbar) {
        state.snackbar?.let { snackbarHostState.showSnackbar(it); viewModel.clearSnackbar() }
    }
    // PRD T-03: while online, refresh the technician's location every 15 seconds.
    val appActive = rememberAppActive()
    LaunchedEffect(state.profile?.isOnline) {
        if (state.profile?.isOnline == true) {
            while (isActive) {
                if (appActive.value) viewModel.sendLocationNow(context)
                delay(15_000)
            }
        }
    }

    when {
        state.isLoading -> LoadingView()
        state.error != null && state.profile == null -> ErrorView(message = state.error!!, onRetry = { viewModel.refresh() })
        else -> {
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
                    // header with Mode Tukang label
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = TKSpacing.Screen, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TukangKilat", color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                        Spacer(Modifier.width(10.dp))
                        ModeTukangChip()
                    }

                    // online/offline bar
                    val isOnline = state.profile?.isOnline == true
                    val barDuration = rememberMotionDuration(TKMotionDurations.Short)
                    val successColor = tukangKilatColors().success
                    val onlineBarBg by animateColorAsState(
                        targetValue = if (isOnline) TKColor.OrangeSoft else TKColor.InkSoft,
                        animationSpec = tween(barDuration, easing = TKMotionEasing.Standard),
                        label = "onlineBarBg"
                    )
                    val onlineDot by animateColorAsState(
                        targetValue = if (isOnline) successColor else TKColor.Mist,
                        animationSpec = tween(barDuration, easing = TKMotionEasing.Standard),
                        label = "onlineDot"
                    )
                    val onlineHaptic = rememberTkHaptics()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = TKSpacing.Screen)
                            .clip(RoundedCornerShape(16.dp))
                            .background(onlineBarBg)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(onlineDot)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (isOnline) "Kamu Online" else "Kamu Offline",
                                color = TKColor.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                if (isOnline) "Menerima tawaran pekerjaan" else "Aktifkan untuk menerima tawaran",
                                color = TKColor.Mist,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = state.profile?.isOnline == true,
                            modifier = Modifier.semantics { contentDescription = "Terima tawaran pekerjaan" },
                            onCheckedChange = { online ->
                                if (online) {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onlineHaptic()
                                        viewModel.setOnline(true)
                                        viewModel.sendLocationNow(context)
                                    } else {
                                        // Stay offline until permission is granted (see callback above);
                                        // going online without a location means no offers ever arrive.
                                        locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    }
                                } else {
                                    onlineHaptic()
                                    viewModel.setOnline(false)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TKColor.White,
                                checkedTrackColor = TKColor.Orange,
                                uncheckedThumbColor = TKColor.Mist,
                                uncheckedTrackColor = TKColor.InkLine
                            )
                        )
                    }
                    Spacer(Modifier.height(TKSpacing.Sm))

                    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = TKSpacing.Screen)) {
                        item {
                            SectionLabel("Ringkasan hari ini")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SummaryCard("Selesai", "${state.todayCount}", Modifier.weight(1f))
                                SummaryCard("Pendapatan", Format.rupiah(state.todayEarnings), Modifier.weight(1f))
                                SummaryCard("Tawaran", "${state.offerCount}", Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(TKSpacing.Xs))
                            TKGroupedSection("Menu teknisi") {
                                TKListRow("Lihat pendapatan", icon = Icons.Filled.Payments, onClick = onGoEarnings)
                                TKRowDivider()
                                TKListRow("Percakapan konsumen", icon = Icons.Filled.Chat, onClick = onOpenChats)
                                TKRowDivider()
                                TKListRow("Ruang kerja teknisi", icon = Icons.Filled.Build, onClick = onWorkbench)
                                TKRowDivider()
                                TKListRow("Operasional teknisi", icon = Icons.Filled.Assignment, onClick = onOperations)
                                TKRowDivider()
                                TKListRow("Ekonomi teknisi", icon = Icons.Filled.AccountBalanceWallet, onClick = onEconomy)
                            }
                            Spacer(Modifier.height(TKSpacing.Sm))
                        }

                        item {
                            SectionLabel("Pekerjaan aktif")
                            Spacer(Modifier.height(4.dp))
                        }
                        if (state.activeOrder == null) {
                            item {
                                Text(
                                    "Belum ada pekerjaan aktif. Tawaran baru akan muncul otomatis saat online.",
                                    color = TKColor.Mist,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = TKSpacing.Xs)
                                )
                            }
                        } else {
                            item {
                                state.activeOrder?.let { order ->
                                    ActiveJobCard(order = order, onClick = { onOpenJob(order.id) })
                                }
                            }
                        }

                        if (state.upcoming.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                SectionLabel("Jadwal berikutnya")
                                Spacer(Modifier.height(4.dp))
                            }
                            items(state.upcoming, key = { it.id }) { order ->
                                UpcomingJobCard(order = order, onClick = { onOpenJob(order.id) })
                            }
                        }
                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .background(TKColor.InkSoft)
            .padding(14.dp)
    ) {
        Text(label, color = TKColor.Mist, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
    }
}

@Composable
private fun ActiveJobCard(order: OrderSummaryDto, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .background(TKColor.OrangeSoft)
            .padding(TKSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row {
            Text(order.code, color = TKColor.Mist, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            StatusChip(order.status, technicianView = true)
        }
        Text(order.serviceName, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("${order.scheduledDate} · ${order.slotLabel}", color = TKColor.Mist, fontSize = 12.sp)
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = TKColor.Orange, contentColor = TKColor.OnAccent),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
        ) {
            Text("Buka pekerjaan", fontWeight = FontWeight.Bold)
        }
    }
}


@Composable
private fun UpcomingJobCard(order: OrderSummaryDto, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Media)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Media)
            .background(TKColor.InkSoft)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row {
            Text(order.code, color = TKColor.Mist, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(order.slotLabel, color = TKColor.AccentText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(2.dp))
        Text(order.serviceName, color = TKColor.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(order.scheduledDate, color = TKColor.Mist, fontSize = 12.sp)
    }
}
