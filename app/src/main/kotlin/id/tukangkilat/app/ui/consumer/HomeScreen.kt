package id.tukangkilat.app.ui.consumer

import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import id.tukangkilat.app.ui.util.cleanApiError
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Immutable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.R
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.ui.components.StatusChip
import id.tukangkilat.app.ui.components.tkPressScale
import id.tukangkilat.app.ui.components.tkScreenEnter
import id.tukangkilat.app.ui.components.TKMotionDurations
import id.tukangkilat.app.ui.components.TKMotionEasing
import id.tukangkilat.app.ui.components.TKMotionSprings
import id.tukangkilat.app.ui.components.rememberMotionDuration
import id.tukangkilat.app.ui.components.rememberReduceMotion
import id.tukangkilat.app.ui.components.tkStaggeredEnter
import id.tukangkilat.app.ui.components.EmptyView
import id.tukangkilat.app.ui.components.ErrorView
import id.tukangkilat.app.ui.components.LoadingView
import id.tukangkilat.app.ui.components.TKWordmark
import id.tukangkilat.app.ui.components.SectionLabel
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.shared.Format
import id.tukangkilat.shared.OrderStatus
import id.tukangkilat.shared.OrderSummaryDto
import id.tukangkilat.shared.ServiceDto
import id.tukangkilat.shared.AddressDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val services: List<ServiceDto> = emptyList(),
    val query: String = "",
    val primaryAddress: AddressDto? = null,
    val activeOrder: OrderSummaryDto? = null
) {
    val filteredServices: List<ServiceDto>
        get() = if (query.isBlank()) services
        else services.filter { it.name.contains(query, ignoreCase = true) }
}

private val ACTIVE_ORDER_STATUSES = setOf(
    OrderStatus.MENUNGGU_PEMBAYARAN,
    OrderStatus.PEMBAYARAN_GAGAL,
    OrderStatus.MENCARI_TEKNISI,
    OrderStatus.TEKNISI_DITEMUKAN,
    OrderStatus.DALAM_PERJALANAN,
    OrderStatus.TIBA,
    OrderStatus.SEDANG_BEKERJA,
    OrderStatus.MENUNGGU_KONFIRMASI,
    OrderStatus.KUNJUNGAN_ULANG,
    OrderStatus.DILAPORKAN
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun onQuery(value: String) { _state.value = _state.value.copy(query = value) }

    fun cancelUnpaid(orderId: Long) {
        viewModelScope.launch {
            try {
                orderRepository.cancel(orderId, "Dibatalkan dari beranda")
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.cleanApiError())
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                // cache first for instant render
                val cached = orderRepository.cachedOrders()
                val cachedActive = cached.firstOrNull {
                    it.status in ACTIVE_ORDER_STATUSES &&
                        it.status != OrderStatus.MENUNGGU_PEMBAYARAN &&
                        it.status != OrderStatus.PEMBAYARAN_GAGAL
                } ?: cached.firstOrNull { it.status in ACTIVE_ORDER_STATUSES }
                if (cachedActive != null) {
                    _state.value = _state.value.copy(activeOrder = cachedActive)
                }
                val cachedServices = orderRepository.cachedServices()
                val cachedAddresses = orderRepository.cachedAddresses()
                if (cachedServices.isNotEmpty() || cachedAddresses.isNotEmpty()) {
                    _state.value = _state.value.copy(
                        services = cachedServices,
                        primaryAddress = cachedAddresses.firstOrNull { it.isPrimary } ?: cachedAddresses.firstOrNull()
                    )
                }
                val services = orderRepository.services()
                val addresses = orderRepository.addresses()
                val orders = orderRepository.myOrders()
                _state.value = _state.value.copy(
                    isLoading = false,
                    services = services,
                    primaryAddress = addresses.firstOrNull { it.isPrimary } ?: addresses.firstOrNull(),
                    activeOrder = orders.firstOrNull {
                        it.status in ACTIVE_ORDER_STATUSES &&
                            it.status != OrderStatus.MENUNGGU_PEMBAYARAN &&
                            it.status != OrderStatus.PEMBAYARAN_GAGAL
                    } ?: orders.firstOrNull { it.status in ACTIVE_ORDER_STATUSES }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }
    }
}

private fun serviceIcon(icon: String) = when (icon) {
    "water_drop", "pipa" -> Icons.Filled.WaterDrop
    "ac_unit", "ac" -> Icons.Filled.AcUnit
    else -> Icons.Filled.ElectricBolt
}


@Composable
fun HomeScreen(
    onOrder: (Long) -> Unit,
    onActiveOrder: (Long, OrderStatus) -> Unit,
    onFindTechnicians: () -> Unit,
    onCatalog: () -> Unit = {},
    onCommerce: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var firstResume by remember { mutableStateOf(true) }
    val enteredServiceIds = remember { mutableStateListOf<Long>() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (firstResume) firstResume = false else viewModel.refresh()
    }

    when {
        state.isLoading && state.services.isEmpty() && state.error == null -> LoadingView()
        state.error != null && state.services.isEmpty() ->
            ErrorView(message = state.error!!, onRetry = { viewModel.refresh() })
        else -> {
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { viewModel.refresh() }
            ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TKColor.Ink)
                    .padding(horizontal = TKSpacing.Screen)
                    .tkScreenEnter()
            ) {
                item {
                    Row(
                        modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_brand),
                            contentDescription = "Tukang Kilat",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        TKWordmark(fontSize = 20.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Place, "Lokasi", tint = TKColor.TextAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            state.primaryAddress?.let { addr ->
                                listOfNotNull(addr.label.takeIf { it.isNotBlank() }, addr.fullAddress.takeIf { it.isNotBlank() })
                                    .joinToString(" · ")
                            } ?: "Atur alamat di tab Akun",
                            color = TKColor.White,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    // search
                    var searchFocused by remember { mutableStateOf(false) }
                    val searchReduceMotion = rememberReduceMotion()
                    val searchDuration = rememberMotionDuration(TKMotionDurations.Short)
                    val searchElevation by animateDpAsState(
                        targetValue = if (searchFocused) 8.dp else 0.dp,
                        animationSpec = tween(searchDuration, easing = TKMotionEasing.Emphasized),
                        label = "searchElevation"
                    )
                    val searchScale by animateFloatAsState(
                        targetValue = if (searchFocused) 1.015f else 1f,
                        animationSpec = if (searchReduceMotion) snap() else TKMotionSprings.Enter,
                        label = "searchScale"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .shadow(searchElevation, TKShape.Button)
                            .graphicsLayer { scaleX = searchScale; scaleY = searchScale }
                            .clip(TKShape.Button)
                            .background(TKColor.Orange)
                            .padding(horizontal = TKSpacing.Sm)
                            .semantics { contentDescription = "Cari layanan" }
                            .tkStaggeredEnter(1),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Search, "Cari", tint = TKColor.TextOnAccent)
                        Spacer(Modifier.width(10.dp))
                        androidx.compose.foundation.text.BasicTextField(
                            value = state.query,
                            onValueChange = viewModel::onQuery,
                            modifier = Modifier.weight(1f).onFocusChanged { searchFocused = it.isFocused },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = TKColor.TextOnAccent,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            decorationBox = { inner ->
                                if (state.query.isEmpty()) {
                                    Text("Butuh bantuan apa hari ini?", color = TKColor.TextOnAccent, fontSize = 15.sp)
                                }
                                inner()
                            },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Text)
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }

                itemsIndexed(state.filteredServices, key = { _, service -> service.id }) { index, service ->
                    val animateEnter = remember(service.id) { service.id !in enteredServiceIds }
                    LaunchedEffect(service.id) {
                        if (service.id !in enteredServiceIds) enteredServiceIds.add(service.id)
                    }
                    ServiceCard(
                        service = service,
                        onClick = { onOrder(service.id) },
                        modifier = Modifier.tkStaggeredEnter(index, animate = animateEnter)
                    )
                    Spacer(Modifier.height(12.dp))
                }

                if (state.filteredServices.isEmpty()) {
                    item {
                        EmptyView(
                            title = "Layanan tidak ditemukan",
                            subtitle = "Coba kata kunci lain, misalnya \"listrik\", \"pipa\", atau \"AC\"."
                        )
                    }
                }

                item {
                    val catalogPress = remember { MutableInteractionSource() }
                    val commercePress = remember { MutableInteractionSource() }
                    SectionLabel("Layanan")
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(TKShape.Card)
                            .border(1.dp, TKColor.InkLine, TKShape.Card)
                            .background(TKColor.InkSoft)
                            .clickable(interactionSource = catalogPress, onClick = onCatalog)
                            .tkPressScale(catalogPress, pressedScale = 0.99f)
                            .padding(TKSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) { Text("Katalog layanan, paket, dan estimasi harga", color = TKColor.White) }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(TKShape.Card)
                            .border(1.dp, TKColor.InkLine, TKShape.Card)
                            .background(TKColor.InkSoft)
                            .clickable(interactionSource = commercePress, onClick = onCommerce)
                            .tkPressScale(commercePress, pressedScale = 0.99f)
                            .padding(TKSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) { Text("Dompet, poin, voucher, dan cicilan", color = TKColor.White) }
                }
                item {
                    val techPress = remember { MutableInteractionSource() }
                    SectionLabel("Teknisi")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(TKShape.Card)
                            .border(1.dp, TKColor.InkLine, TKShape.Card)
                            .background(TKColor.InkSoft)
                            .clickable(interactionSource = techPress, onClick = onFindTechnicians)
                            .tkPressScale(techPress, pressedScale = 0.99f)
                            .padding(TKSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Search, "Cari", tint = TKColor.TextAccent, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Cari teknisi terverifikasi", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Lihat rating, keahlian, dan simpan favorit", color = TKColor.Mist, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                state.activeOrder?.let { order ->
                    item {
                        SectionLabel("Pesanan aktif")
                        ActiveOrderCard(
                            order = order,
                            onClick = { onActiveOrder(order.id, order.status) },
                            onCancel = if (order.status == OrderStatus.MENUNGGU_PEMBAYARAN ||
                                order.status == OrderStatus.PEMBAYARAN_GAGAL
                            ) {
                                { viewModel.cancelUnpaid(order.id) }
                            } else null
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
            }
        }
    }
}

@Composable
private fun ServiceCard(service: ServiceDto, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .border(1.dp, TKColor.InkLine, TKShape.Card)
            .background(TKColor.InkSoft)
            .clickable(onClick = onClick, interactionSource = pressSource)
            .tkPressScale(pressSource)
            .padding(TKSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(TKSpacing.MinTouch)
                .clip(TKShape.Media)
                .background(TKColor.Ink),
            contentAlignment = Alignment.Center
        ) {
            Icon(serviceIcon(service.icon), service.name, tint = TKColor.TextAccent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(service.name, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(2.dp))
            Text("Mulai ${Format.rupiah(service.basePrice)}", color = TKColor.Mist, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ActiveOrderCard(order: OrderSummaryDto, onClick: () -> Unit, onCancel: (() -> Unit)? = null) {
    val pressSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .background(TKColor.Cream)
            .clickable(onClick = onClick, interactionSource = remember { MutableInteractionSource() })
            .padding(TKSpacing.Sm)
    ) {
        Row {
            Text(order.code, color = TKColor.CreamText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            StatusChip(order.status)
        }
        Spacer(Modifier.height(TKSpacing.Xs))
        Text(order.serviceName, color = TKColor.CreamText, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        Spacer(Modifier.height(4.dp))
        Text("${order.scheduledDate} · ${order.slotLabel}", color = TKColor.CreamText, fontSize = 13.sp)
        if (onCancel != null) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClick) {
                    Text("Bayar sekarang", color = TKColor.TextOnCream, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onCancel) { Text("Batalkan", color = TKColor.Red) }
            }
        }
    }
}
