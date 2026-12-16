package id.tukangkilat.app.ui.consumer

import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CreditCardOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Immutable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.data.ws.WsManager
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.app.ui.util.prettyDateId
import id.tukangkilat.app.ui.util.PaymentQr
import id.tukangkilat.app.ui.util.QrisPayload
import id.tukangkilat.shared.Format
import id.tukangkilat.shared.OrderDto
import id.tukangkilat.shared.OrderStatus
import id.tukangkilat.shared.PaymentMethod
import id.tukangkilat.shared.PaymentProviders
import id.tukangkilat.shared.PaymentStatus
import id.tukangkilat.shared.PayResponse
import id.tukangkilat.shared.WsEventType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@Immutable
data class PaymentUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val order: OrderDto? = null,
    val selectedMethod: PaymentMethod = PaymentMethod.TRANSFER,
    val selectedProvider: String = "BCA",
    val promoCode: String = "",
    val isSubmitting: Boolean = false,
    val payment: PayResponse? = null,
    val payFailed: Boolean = false,
    val snackbar: String? = null,
    val secondsLeft: Long = 0,
    val isConfirming: Boolean = false
)

@HiltViewModel
class PaymentViewModel @Inject constructor(
    private val orderRepository: OrderRepository,
    private val wsManager: WsManager
) : ViewModel() {

    private val _state = MutableStateFlow(PaymentUiState())
    val state: StateFlow<PaymentUiState> = _state.asStateFlow()

    private var pollJob: kotlinx.coroutines.Job? = null

    private var wsJob: kotlinx.coroutines.Job? = null
    @Volatile private var pollActive = true

    fun setPollActive(value: Boolean) { pollActive = value }

    fun load(orderId: Long, onPaid: (() -> Unit)? = null) {
        wsJob?.cancel()
        viewModelScope.launch {
            try {
                val order = orderRepository.detail(orderId)
                _state.value = _state.value.copy(isLoading = false, order = order)
                when (order.status) {
                    OrderStatus.PEMBAYARAN_GAGAL -> _state.value = _state.value.copy(payFailed = true)
                    else -> Unit
                }
                if (order.paymentStatus == PaymentStatus.MENUNGGU && _state.value.payment == null) {
                    val restored = runCatching { orderRepository.pendingPayment(orderId) }.getOrNull()
                    val payment = restored?.payment
                    if (restored?.exists == true && payment != null) {
                        _state.value = _state.value.copy(
                            payment = payment,
                            secondsLeft = secondsUntil(payment.expiresAt)
                        )
                        if (onPaid != null) startPoll(orderId, onPaid)
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }

        // realtime: refetch on ORDER_STATUS for this order
        wsJob = viewModelScope.launch {
            wsManager.events.collect { event ->
                if (event.type == WsEventType.ORDER_STATUS && event.orderId == orderId) {
                    refreshSilently(orderId)
                }
            }
        }
    }

    private suspend fun refreshSilently(orderId: Long) {
        try {
            val order = orderRepository.detail(orderId)
            when (order.status) {
                OrderStatus.PEMBAYARAN_GAGAL ->
                    _state.value = _state.value.copy(order = order, payFailed = true, payment = null)
                OrderStatus.MENCARI_TEKNISI,
                OrderStatus.TEKNISI_DITEMUKAN ->
                    _state.value = _state.value.copy(order = order, payFailed = false, payment = null)
                else -> _state.value = _state.value.copy(order = order)
            }
        } catch (_: Exception) {
            // keep last known state
        }
    }

    fun selectMethod(method: PaymentMethod) {
        val provider = if (method == PaymentMethod.DOMPET_DIGITAL) "GOPAY" else "BCA"
        _state.value = _state.value.copy(selectedMethod = method, selectedProvider = provider)
    }

    fun selectProvider(code: String) { _state.value = _state.value.copy(selectedProvider = code) }
    fun onPromo(value: String) { _state.value = _state.value.copy(promoCode = value) }

    fun pay(orderId: Long, onPaid: () -> Unit) {
        val s = _state.value
        val method = s.selectedMethod
        viewModelScope.launch {
            _state.value = s.copy(isSubmitting = true, error = null)
            try {
                val provider = if (method == PaymentMethod.TUNAI) null else s.selectedProvider
                val response = orderRepository.pay(
                    orderId,
                    method,
                    s.promoCode.trim().uppercase().ifBlank { null },
                    provider
                )
                if (method == PaymentMethod.TUNAI) {
                    onPaid()
                    return@launch
                }
                _state.value = _state.value.copy(
                    isSubmitting = false,
                    payment = response,
                    secondsLeft = secondsUntil(response.expiresAt)
                )
                startPoll(orderId, onPaid)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSubmitting = false, error = e.cleanApiError())
            }
        }
    }

    private fun secondsUntil(expiresAt: String?): Long {
        if (expiresAt == null) return 0
        return try {
            val instant = Instant.parse(expiresAt)
            (instant.epochSecond - Instant.now().epochSecond).coerceAtLeast(0)
        } catch (e: Exception) { 0 }
    }

    private fun startPoll(orderId: Long, onPaid: () -> Unit) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            val expiresAt = _state.value.payment?.expiresAt
            val deadline = if (expiresAt != null) {
                runCatching { Instant.parse(expiresAt).toEpochMilli() }.getOrDefault(
                    System.currentTimeMillis() + 30 * 60_000L
                )
            } else System.currentTimeMillis() + 30 * 60_000L
            while (System.currentTimeMillis() < deadline) {
                delay(4_000)
                if (!pollActive) continue
                _state.value = _state.value.copy(
                    secondsLeft = ((deadline - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
                )
                val order = try { orderRepository.detail(orderId) } catch (e: Exception) { null } ?: continue
                when (order.status) {
                    OrderStatus.MENCARI_TEKNISI, OrderStatus.TEKNISI_DITEMUKAN -> {
                        onPaid()
                        return@launch
                    }
                    OrderStatus.PEMBAYARAN_GAGAL -> {
                        _state.value = _state.value.copy(payFailed = true, payment = null, order = order)
                        return@launch
                    }
                    else -> Unit
                }
            }
            // expired locally
            _state.value = _state.value.copy(
                payFailed = true,
                payment = null,
                snackbar = "Waktu pembayaran habis"
            )
        }
    }

    /** Simulated transfer confirmation. The server holds the money in escrow. */
    fun confirmDemo(orderId: Long, onPaid: () -> Unit) {
        if (_state.value.isConfirming) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isConfirming = true, error = null)
            try {
                orderRepository.confirmDemoPayment(orderId)
                _state.value = _state.value.copy(isConfirming = false)
                startPoll(orderId, onPaid)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isConfirming = false, error = e.cleanApiError())
            }
        }
    }

    /** Try again with the same method (order is PEMBAYARAN_GAGAL, goes back to MENUNGGU_PEMBAYARAN). */
    fun tryAgain(orderId: Long, onPaid: () -> Unit) {
        _state.value = _state.value.copy(payFailed = false, snackbar = null)
        pay(orderId, onPaid)
    }

    /** Change payment method: back to the selection state. */
    fun changeMethod() {
        _state.value = _state.value.copy(payFailed = false, payment = null, snackbar = null)
    }

    fun cancelOrder(onDone: () -> Unit) {
        val id = _state.value.order?.id ?: return
        viewModelScope.launch {
            try {
                orderRepository.cancel(id, "Dibatalkan dari halaman pembayaran")
                onDone()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun clearSnackbar() { _state.value = _state.value.copy(snackbar = null) }
}

@Composable
fun PaymentScreen(
    orderId: Long,
    onPaid: () -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    viewModel: PaymentViewModel = hiltViewModel()
) {
    SecureScreen()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(orderId) { viewModel.load(orderId, onPaid) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.setPollActive(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.setPollActive(false) }

    when {
        state.isLoading -> LoadingView()
        state.error != null && state.order == null -> ErrorView(message = state.error!!, onRetry = { viewModel.load(orderId, onPaid) })
        state.payFailed -> PaymentFailedContent(
            state = state,
            onTryAgain = { viewModel.tryAgain(orderId, onPaid) },
            onChangeMethod = { viewModel.changeMethod() },
            onBack = onBack
        )
        state.payment != null -> PaymentPendingContent(
            state = state,
            onPaid = onPaid,
            onBack = onBack,
            onConfirm = { viewModel.confirmDemo(orderId, onPaid) },
            onCancel = onCancel,
            isConfirming = state.isConfirming
        )
        else -> PaymentSelectContent(
            state = state,
            onSelectMethod = viewModel::selectMethod,
            onSelectProvider = { viewModel.selectProvider(it) },
            onPromo = viewModel::onPromo,
            onPay = { viewModel.pay(orderId, onPaid) },
            onBack = onBack,
            onCancel = { viewModel.cancelOrder(onCancel) },
            onDismissSnackbar = viewModel::clearSnackbar
        )
    }
}

@Composable
private fun PaymentSelectContent(
    state: PaymentUiState,
    onSelectMethod: (PaymentMethod) -> Unit,
    onSelectProvider: (String) -> Unit,
    onPromo: (String) -> Unit,
    onPay: () -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onDismissSnackbar: () -> Unit
) {
    val order = state.order!!
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error, state.snackbar) {
        val msg = state.snackbar ?: state.error
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onDismissSnackbar()
        }
    }

    Scaffold(
        containerColor = TKColor.Ink,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            ScreenHeader("Pembayaran", onBack = onBack)
            Column(modifier = Modifier.padding(horizontal = TKSpacing.Screen)) {
                // summary card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(TKShape.Card)
                        .background(TKColor.Orange)
                        .padding(TKSpacing.Sm)
                ) {
                    Text(order.serviceName, color = TKColor.TextOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(order.description, color = TKColor.TextOnAccent, fontSize = 13.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Text("${prettyDateId(order.scheduledDate)} · ${order.slotLabel}", color = TKColor.TextOnAccent, fontSize = 12.sp)
                }
                Spacer(Modifier.height(TKSpacing.Sm))

                FeeRow("Biaya jasa", Format.rupiah(order.serviceFee))
                FeeRow("Biaya kunjungan", Format.rupiah(order.visitFee))
                if (order.discount > 0) FeeRow("Diskon", "-${Format.rupiah(order.discount)}")
                HorizontalDivider(color = TKColor.InkLine, modifier = Modifier.padding(vertical = 10.dp))
                Row {
                    Text("Total pembayaran", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(Format.rupiah(order.total), color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
                Spacer(Modifier.height(18.dp))

                Text("Metode pembayaran", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                MethodCard(
                    selected = state.selectedMethod == PaymentMethod.TRANSFER,
                    title = "Transfer bank",
                    subtitle = "BCA · Nomor pembayaran otomatis",
                    icon = { Icon(Icons.Filled.AccountBalance, "Transfer bank", tint = if (state.selectedMethod == PaymentMethod.TRANSFER) TKColor.Orange else TKColor.Ink) },
                    onClick = { onSelectMethod(PaymentMethod.TRANSFER) }
                )
                Spacer(Modifier.height(10.dp))
                MethodCard(
                    selected = state.selectedMethod == PaymentMethod.DOMPET_DIGITAL,
                    title = "Dompet digital",
                    subtitle = "Pilih dompet, QR dibuat otomatis",
                    icon = { Icon(Icons.Filled.Wallet, "Dompet digital", tint = if (state.selectedMethod == PaymentMethod.DOMPET_DIGITAL) TKColor.Orange else TKColor.Ink) },
                    onClick = { onSelectMethod(PaymentMethod.DOMPET_DIGITAL) }
                )
                Spacer(Modifier.height(10.dp))
                MethodCard(
                    selected = state.selectedMethod == PaymentMethod.TUNAI,
                    title = "Tunai",
                    subtitle = "Bayar setelah pekerjaan selesai",
                    icon = { Icon(Icons.Filled.LocalAtm, "Pembayaran tunai", tint = if (state.selectedMethod == PaymentMethod.TUNAI) TKColor.Orange else TKColor.Ink) },
                    onClick = { onSelectMethod(PaymentMethod.TUNAI) }
                )
                Spacer(Modifier.height(10.dp))
                val providers = if (state.selectedMethod == PaymentMethod.DOMPET_DIGITAL) {
                    PaymentProviders.wallets
                } else PaymentProviders.banks
                if (state.selectedMethod != PaymentMethod.TUNAI) {
                    Text("Penyedia", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(TKSpacing.Xs),
                        contentPadding = PaddingValues(vertical = TKSpacing.Xs)
                    ) {
                        items(providers, key = { it.code }) { provider ->
                            ChoiceFilterChip(
                                label = provider.name,
                                selected = provider.code == state.selectedProvider,
                                onClick = { onSelectProvider(provider.code) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                TextFieldDark(
                    value = state.promoCode,
                    onValueChange = onPromo,
                    placeholder = "Contoh: HEMAT25", label = "Kode promo (opsional)"
                )
                Text(
                    "Kode promo divalidasi saat menekan Bayar sekarang.",
                    color = TKColor.Mist,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                )
                Spacer(Modifier.height(TKSpacing.Sm))
                if (state.isSubmitting) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TKColor.AccentText)
                    }
                } else {
                    TKPrimaryButton("Bayar sekarang", onClick = onPay, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onCancel) {
                    Text("Batalkan pesanan", color = TKColor.Red)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Bank-specific Virtual Account prefix, matching common Indonesian VA conventions. */
private fun vaPrefix(bankCode: String): String = when (bankCode.uppercase()) {
    "BCA" -> "8808"
    "BNI" -> "8810"
    "BRI" -> "8888"
    "MANDIRI" -> "8890"
    "PERMATA" -> "8855"
    "BTN" -> "8820"
    else -> "8800"
}

/** Deterministic simulated VA number: bank prefix plus the last 10 digits of the reference. */
internal fun vaNumber(reference: String, bankCode: String): String {
    val digits = reference.filter(Char::isDigit).takeLast(10).padStart(10, '0')
    return vaPrefix(bankCode) + digits
}

/** Groups a VA number in fours so it is easy to read and type. */
internal fun formatVa(va: String): String = va.chunked(4).joinToString(" ")

@Composable
private fun FeeRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = TKColor.Mist, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = TKColor.White, fontSize = 13.sp)
    }
}

@Composable
private fun MethodCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val duration = rememberMotionDuration(TKMotionDurations.Short)
    val bg by animateColorAsState(
        targetValue = if (selected) TKColor.Cream else TKColor.Card,
        animationSpec = tween(duration, easing = TKMotionEasing.Standard),
        label = "methodBg"
    )
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .then(
                if (selected) Modifier.border(2.dp, TKColor.Orange, RoundedCornerShape(16.dp))
                else Modifier
            )
            .clickable(interactionSource = pressSource, onClick = onClick)
            .tkPressScale(pressSource, pressedScale = 0.99f)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(TKShape.Media)
                .background(TKColor.Cream),
            contentAlignment = Alignment.Center
        ) { icon() }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TKColor.CreamText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(subtitle, color = TKColor.CreamText, fontSize = 12.sp)
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) TKColor.AccentText else TKColor.Mist, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val dotScale by animateFloatAsState(
                targetValue = if (selected) 1f else 0f,
                animationSpec = if (reduceMotion) snap() else TKMotionSprings.Pop,
                label = "methodDot"
            )
            if (dotScale > 0.01f) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .graphicsLayer {
                            scaleX = dotScale
                            scaleY = dotScale
                            alpha = dotScale.coerceIn(0f, 1f)
                        }
                        .clip(CircleShape)
                        .background(TKColor.AccentText)
                )
            }
        }
    }
}

@Composable
private fun PaymentPendingContent(
    state: PaymentUiState,
    onPaid: () -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    isConfirming: Boolean
) {
    val payment = state.payment!!
    val mm = state.secondsLeft / 60
    val ss = state.secondsLeft % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TKColor.Ink)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader("Pembayaran", onBack = onBack)
        Column(
            modifier = Modifier.padding(horizontal = TKSpacing.Screen),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(18.dp))
            val reference = payment.referenceNo.orEmpty()
            val bankCode = reference.substringBefore('-')
            val bankName = PaymentProviders.nameOf(bankCode)
            val headerIcon = when (payment.method) {
                PaymentMethod.TRANSFER -> Icons.Filled.AccountBalance
                PaymentMethod.DOMPET_DIGITAL -> Icons.Filled.Wallet
                PaymentMethod.TUNAI -> Icons.Filled.LocalAtm
            }
            val headerDesc = when (payment.method) {
                PaymentMethod.TRANSFER -> "Transfer bank"
                PaymentMethod.DOMPET_DIGITAL -> "Dompet digital"
                PaymentMethod.TUNAI -> "Tunai"
            }
            Icon(
                headerIcon,
                headerDesc,
                tint = TKColor.TextAccent,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(TKSpacing.Sm))
            Text("Selesaikan pembayaran", color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                when (payment.method) {
                    PaymentMethod.TRANSFER -> "Transfer tepat sejumlah total ke nomor Virtual Account sebelum waktu habis."
                    PaymentMethod.DOMPET_DIGITAL -> "Pindai QRIS dengan dompet digital sebelum waktu habis."
                    PaymentMethod.TUNAI -> "Bayar tunai ke teknisi setelah pekerjaan selesai. Tidak perlu transfer."
                },
                color = TKColor.Mist,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(TKShape.Card)
                    .background(TKColor.Card)
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val context = LocalContext.current
                when (payment.method) {
                    PaymentMethod.TRANSFER -> {
                        val va = vaNumber(reference, bankCode)
                        var copied by remember(va) { mutableStateOf(false) }
                        LaunchedEffect(copied) { if (copied) { delay(2000); copied = false } }
                        Text(
                            "Virtual Account $bankName",
                            color = TKColor.CreamText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatVa(va),
                                color = TKColor.CreamText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                letterSpacing = 1.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Virtual Account", va))
                                copied = true
                            }) {
                                Icon(Icons.Filled.ContentCopy, "Salin nomor Virtual Account", tint = TKColor.Orange)
                            }
                        }
                        Text(
                            if (copied) "Nomor VA tersalin" else "a.n. Tukang Kilat · ketuk ikon untuk menyalin",
                            color = if (copied) TKColor.Green else TKColor.CreamText,
                            fontSize = 11.sp
                        )
                    }
                    PaymentMethod.DOMPET_DIGITAL -> {
                        val payload = QrisPayload.build(payment.amount, reference)
                        val qr = remember(reference, payment.amount) { PaymentQr.image(payload) }
                        val qrDuration = rememberMotionDuration(TKMotionDurations.Long)
                        val qrAlphaAnim = remember(reference, payment.amount) { Animatable(0f) }
                        LaunchedEffect(reference, payment.amount) {
                            qrAlphaAnim.snapTo(0f)
                            qrAlphaAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(qrDuration, easing = TKMotionEasing.Emphasized)
                            )
                        }
                        val qrAlpha = qrAlphaAnim.value
                        Image(
                            bitmap = qr,
                            alpha = qrAlpha,
                            contentDescription = "QRIS pembayaran ${PaymentProviders.nameOf(reference.substringBefore('-'))}",
                            modifier = Modifier
                                .size(220.dp)
                                .clip(TKShape.Media)
                                .background(androidx.compose.ui.graphics.Color.White)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("QRIS dompet digital (simulasi)", color = TKColor.CreamText, fontSize = 11.sp)
                    }
                    PaymentMethod.TUNAI -> {
                        Icon(Icons.Filled.Payments, "Tunai", tint = TKColor.Orange, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Bayar tunai ke teknisi",
                            color = TKColor.CreamText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            "Siapkan uang pas bila memungkinkan. Konfirmasi dilakukan setelah pekerjaan selesai.",
                            color = TKColor.CreamText,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Nomor pembayaran", color = TKColor.CreamText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text(
                    payment.referenceNo.orEmpty(),
                    color = TKColor.CreamText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = TKColor.Mist.copy(alpha = 0.4f))
                Spacer(Modifier.height(14.dp))
                FeeRow(
                    if (payment.method == PaymentMethod.TUNAI) "Total tagihan" else "Total yang ditransfer",
                    Format.rupiah(payment.amount)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (payment.method == PaymentMethod.TRANSFER) {
                        "Nomor VA dibuat otomatis dari kode pesanan"
                    } else {
                        "Kode pesanan dibuat otomatis"
                    },
                    color = TKColor.CreamText,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CalendarMonth, "Tanggal", tint = TKColor.TextAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(TKSpacing.Xs))
                Text(
                    "Sisa waktu: %02d:%02d".format(mm, ss),
                    color = TKColor.AccentText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Status pembayaran: Menunggu konfirmasi",
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "Status pembayaran: Menunggu konfirmasi"
                },
                color = TKColor.CreamText,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Setelah transfer, status akan berubah otomatis. Halaman ini memantau pembayaran secara langsung.",
                color = TKColor.Mist,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            TKPrimaryButton(
                if (isConfirming) "Memproses konfirmasi..." else "Saya sudah transfer, konfirmasi demo",
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isConfirming
            )
            Spacer(Modifier.height(10.dp))
            TKSecondaryButton("Batalkan pesanan", onClick = onCancel)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PaymentFailedContent(
    state: PaymentUiState,
    onTryAgain: () -> Unit,
    onChangeMethod: () -> Unit,
    onBack: () -> Unit
) {
    val order = state.order
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TKColor.Ink)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader("Pembayaran", onBack = onBack)
        Column(
            modifier = Modifier.padding(horizontal = TKSpacing.Screen),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(TKColor.RedSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CreditCardOff, "Pembayaran gagal", tint = TKColor.Red, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("Pembayaran belum berhasil", color = TKColor.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            Spacer(Modifier.height(TKSpacing.Xs))
            Text(
                "Pembayaran kamu belum terkonfirmasi. Coba lagi atau gunakan metode pembayaran lain.",
                color = TKColor.Mist,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            if (order != null) {
                Spacer(Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(TKShape.Card)
                        .background(TKColor.Card)
                        .padding(TKSpacing.Sm)
                ) {
                    InfoRow("Nomor pesanan", order.code)
                    InfoRow("Metode", when (order.paymentMethod) {
                        PaymentMethod.TRANSFER -> "Transfer BCA"
                        PaymentMethod.DOMPET_DIGITAL -> "Dompet digital"
                        PaymentMethod.TUNAI -> "Tunai"
                        null -> "-"
                    })
                    HorizontalDivider(color = TKColor.Mist.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 10.dp))
                    InfoRow("Total pembayaran", Format.rupiah(order.total), bold = true)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Jika saldo sudah terpotong, dana akan kembali dalam 1-3 hari kerja.",
                    color = TKColor.Mist,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(22.dp))
            TKPrimaryButton("Coba lagi", onClick = onTryAgain, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            TKSecondaryButton("Ganti metode pembayaran", onClick = onChangeMethod)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = TKColor.CreamText, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(
            value,
            color = TKColor.CreamText,
            fontSize = 13.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium
        )
    }
}
