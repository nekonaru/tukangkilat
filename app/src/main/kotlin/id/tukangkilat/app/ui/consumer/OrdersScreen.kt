package id.tukangkilat.app.ui.consumer

import id.tukangkilat.app.ui.theme.TKSpacing

import id.tukangkilat.app.ui.util.cleanApiError
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Immutable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.ui.components.tkPressScale
import id.tukangkilat.app.ui.components.tkScreenEnter
import id.tukangkilat.app.ui.components.EmptyView
import id.tukangkilat.app.ui.components.ErrorView
import id.tukangkilat.app.ui.components.LoadingView
import id.tukangkilat.app.ui.components.ScreenHeader
import id.tukangkilat.app.ui.components.StatusChip
import id.tukangkilat.app.ui.components.TKUnderlineTabs
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.shared.Format
import id.tukangkilat.shared.OrderStatus
import id.tukangkilat.shared.OrderSummaryDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class OrdersUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val orders: List<OrderSummaryDto> = emptyList(),
    val tab: Int = 0,
    val query: String = ""
) {
    private val activeStatuses = setOf(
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
    val active: List<OrderSummaryDto> get() = orders.filter { it.status in activeStatuses }
    val history: List<OrderSummaryDto> get() = orders.filter { it.status !in activeStatuses }
}

@HiltViewModel
class OrdersViewModel @Inject constructor(
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _state = MutableStateFlow(OrdersUiState())
    val state: StateFlow<OrdersUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isRefreshing = true)
            try {
                val cached = orderRepository.cachedOrders()
                if (cached.isNotEmpty()) {
                    _state.value = _state.value.copy(orders = cached, isLoading = false)
                }
                val orders = orderRepository.myOrders()
                _state.value = OrdersUiState(
                    isLoading = false,
                    orders = orders,
                    tab = _state.value.tab,
                    query = _state.value.query
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, isRefreshing = false, error = e.cleanApiError())
            }
        }
    }

    fun onTab(tab: Int) { _state.value = _state.value.copy(tab = tab) }
    fun onQuery(value: String) { _state.value = _state.value.copy(query = value) }
}

@Composable
fun OrdersScreen(
    onOpen: (Long, OrderStatus) -> Unit,
    viewModel: OrdersViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var firstResume by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (firstResume) firstResume = false else viewModel.refresh()
    }
    val base = if (state.tab == 0) state.active else state.history
    val shown = if (state.query.isBlank()) base else base.filter {
        it.code.contains(state.query, ignoreCase = true) || it.serviceName.contains(state.query, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TKColor.Ink)
            .tkScreenEnter()
    ) {
        ScreenHeader("Pesanan")
        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.onQuery(it) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = TKSpacing.Sm).height(56.dp).semantics { contentDescription = "Cari kode atau layanan" },
            placeholder = { Text("Cari kode atau layanan", color = TKColor.Mist, fontSize = 13.sp) },
            singleLine = true,
            shape = TKShape.Field
        )
        Spacer(Modifier.height(TKSpacing.Xs))
        TKUnderlineTabs(
            options = listOf("Aktif (${state.active.size})", "Riwayat (${state.history.size})"),
            selectedIndex = state.tab,
            onSelect = { viewModel.onTab(it) }
        )

        when {
            state.isLoading -> LoadingView()
            state.error != null && state.orders.isEmpty() -> ErrorView(message = state.error!!, onRetry = { viewModel.refresh() })
            shown.isEmpty() -> EmptyView(
                title = if (state.tab == 0) "Belum ada pesanan aktif" else "Belum ada riwayat",
                subtitle = if (state.tab == 0) "Pesanan yang menunggu pembayaran atau sedang berjalan akan tampil di sini." else "Pesanan yang selesai akan tampil di sini.",
                icon = { Icon(Icons.Filled.ReceiptLong, "Struk", tint = TKColor.Mist, modifier = Modifier.size(44.dp)) }
            )
            else -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refresh() }
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = TKSpacing.Sm),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    items(shown, key = { it.id }) { order ->
                        Column(Modifier.animateItem()) {
                            OrderListCard(order = order, onClick = { onOpen(order.id, order.status) })
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderListCard(order: OrderSummaryDto, onClick: () -> Unit) {
    val pressSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TKShape.Card)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Card)
            .background(TKColor.InkSoft)
            .clickable(interactionSource = pressSource, onClick = onClick)
            .tkPressScale(pressSource, pressedScale = 0.99f)
            .padding(TKSpacing.Sm)
    ) {
        Row {
            Text(order.code, color = TKColor.Mist, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            StatusChip(order.status)
        }
        Spacer(Modifier.height(6.dp))
        Text(order.serviceName, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(4.dp))
        Text("${order.scheduledDate} · ${order.slotLabel}", color = TKColor.Mist, fontSize = 12.sp)
        Spacer(Modifier.height(TKSpacing.Xs))
        Text(Format.rupiah(order.total), color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}
