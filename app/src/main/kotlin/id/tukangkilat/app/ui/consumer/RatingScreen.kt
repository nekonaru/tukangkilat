package id.tukangkilat.app.ui.consumer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.BuildConfig
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.data.repository.FavoriteRepository
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.app.ui.util.prettyDateId
import id.tukangkilat.shared.Format
import id.tukangkilat.shared.OrderDto
import id.tukangkilat.shared.OrderStatus
import id.tukangkilat.shared.PaymentMethod
import id.tukangkilat.shared.PaymentStatus
import id.tukangkilat.shared.RatingRequest
import id.tukangkilat.shared.ReportReviewRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject

data class RatingUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val order: OrderDto? = null,
    val stars: Int = 5,
    val tags: Set<String> = emptySet(),
    val comment: String = "",
    val photos: List<String> = emptyList(),
    val uploadingPhotos: Boolean = false,
    val isSubmitting: Boolean = false,
    val submitted: Boolean = false,
    val isFavorite: Boolean = false
)

@HiltViewModel
class RatingViewModel @Inject constructor(
    private val orderRepository: OrderRepository,
    private val favoriteRepository: FavoriteRepository,
    private val api: ApiService
) : ViewModel() {

    private val _state = MutableStateFlow(RatingUiState())
    val state: StateFlow<RatingUiState> = _state.asStateFlow()

    fun load(orderId: Long) {
        viewModelScope.launch {
            try {
                val order = orderRepository.detail(orderId)
                val favorite = order.technician?.let { favoriteRepository.isFavorite(it.id) } ?: false
                _state.value = _state.value.copy(isLoading = false, order = order, isFavorite = favorite)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }
    }

    fun toggleFavorite() {
        val technician = _state.value.order?.technician ?: return
        viewModelScope.launch {
            favoriteRepository.toggle(technician)
            _state.value = _state.value.copy(isFavorite = favoriteRepository.isFavorite(technician.id))
        }
    }

    fun reportReview(orderId: Long) {
        viewModelScope.launch {
            try {
                api.reportReview(orderId, ReportReviewRequest("Ulasan tidak pantas"))
                _state.value = _state.value.copy(error = "Ulasan dilaporkan")
            } catch (e: Exception) { _state.value = _state.value.copy(error = e.cleanApiError()) }
        }
    }

    fun onStars(stars: Int) { _state.value = _state.value.copy(stars = stars) }
    fun toggleTag(tag: String) {
        val s = _state.value
        val newTags = if (tag in s.tags) s.tags - tag else s.tags + tag
        _state.value = s.copy(tags = newTags)
    }
    fun onComment(value: String) { _state.value = _state.value.copy(comment = value) }

    fun removePhoto(url: String) {
        _state.value = _state.value.copy(photos = _state.value.photos - url)
    }

    fun uploadPhotos(context: android.content.Context, uris: List<Uri>) {
        val remaining = 5 - _state.value.photos.size
        if (remaining <= 0 || uris.isEmpty()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(uploadingPhotos = true)
            val added = mutableListOf<String>()
            for (uri in uris.take(remaining)) {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("Berkas tidak bisa dibaca")
                    }
                    val part = MultipartBody.Part.createFormData(
                        "file", "review.jpg", bytes.toRequestBody("image/jpeg".toMediaType())
                    )
                    api.uploadPhoto(part)["url"]?.let { added += it }
                } catch (e: Exception) {
                    _state.value = _state.value.copy(error = e.cleanApiError())
                }
            }
            _state.value = _state.value.copy(
                photos = (_state.value.photos + added).distinct().take(5),
                uploadingPhotos = false
            )
        }
    }

    fun submit(orderId: Long) {
        if (_state.value.isSubmitting) return
        val s = _state.value
        viewModelScope.launch {
            _state.value = s.copy(isSubmitting = true, error = null)
            try {
                orderRepository.rate(orderId, RatingRequest(s.stars, s.tags.toList(), s.comment.trim(), s.photos))
                _state.value = _state.value.copy(isSubmitting = false, submitted = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSubmitting = false, error = e.cleanApiError())
            }
        }
    }
}

private val QUICK_TAGS = listOf("Tepat waktu", "Ramah", "Rapi")

@Composable
fun RatingScreen(
    orderId: Long,
    onDone: () -> Unit,
    onReorder: (Long) -> Unit = {},
    viewModel: RatingViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        viewModel.uploadPhotos(context, uris)
    }
    LaunchedEffect(orderId) { viewModel.load(orderId) }

    when {
        state.isLoading -> LoadingView()
        state.error != null && state.order == null -> ErrorView(message = state.error!!, onRetry = { viewModel.load(orderId) })
        state.submitted -> ReceiptContent(order = state.order!!, onBack = onDone, isFavorite = state.isFavorite, onToggleFavorite = { viewModel.toggleFavorite() }, onReorder = onReorder, onReportReview = viewModel::reportReview)
        else -> RatingForm(
            state = state,
            onStars = viewModel::onStars,
            onToggleTag = viewModel::toggleTag,
            onComment = viewModel::onComment,
            onSubmit = { viewModel.submit(orderId) },
            onBack = onDone,
            onPickPhotos = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemovePhoto = viewModel::removePhoto,
            onPreviewPhoto = { }
        )
    }
}

@Composable
private fun RatingForm(
    state: RatingUiState,
    onStars: (Int) -> Unit,
    onToggleTag: (String) -> Unit,
    onComment: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onPickPhotos: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onPreviewPhoto: (String) -> Unit
) {
    val order = state.order!!
    var preview by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(TKColor.Ink)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader("Penilaian", onBack = onBack)
        Column(
            modifier = Modifier.padding(horizontal = TKSpacing.Screen),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(TKSpacing.Xs))
            order.technician?.let { tech ->
                AvatarCircle(tech.fullName, size = 64)
                Spacer(Modifier.height(10.dp))
                Text(tech.fullName, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    "★ %.1f · %d pekerjaan".format(tech.ratingAvg, tech.jobsCount),
                    color = TKColor.Mist,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(18.dp))
            val haptic = rememberTkHaptics()
            val reduceMotion = rememberReduceMotion()
            val labelDuration = rememberMotionDuration(TKMotionDurations.Short)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 1..5) {
                    key(i) {
                        val filled = i <= state.stars
                        val starScale by animateFloatAsState(
                            targetValue = if (filled) 1f else 0.82f,
                            animationSpec = if (reduceMotion) snap() else TKMotionSprings.Pop,
                            label = "starScale"
                        )
                        IconButton(onClick = { haptic(); onStars(i) }) {
                            Icon(
                                if (filled) Icons.Filled.Star else Icons.Filled.StarBorder,
                                "$i bintang",
                                tint = TKColor.TextAccent,
                                modifier = Modifier.size(44.dp).graphicsLayer {
                                    scaleX = starScale
                                    scaleY = starScale
                                }
                            )
                        }
                    }
                }
            }
            AnimatedContent(
                targetState = state.stars,
                transitionSpec = {
                    (fadeIn(tween(labelDuration, easing = TKMotionEasing.Emphasized)) +
                        slideInVertically(tween(labelDuration, easing = TKMotionEasing.Emphasized)) { it / 2 }) togetherWith
                        (fadeOut(tween(labelDuration, easing = TKMotionEasing.Accelerate)) +
                            slideOutVertically(tween(labelDuration, easing = TKMotionEasing.Accelerate)) { -it / 2 })
                },
                label = "ratingLabel"
            ) { stars ->
                Text(
                    when (stars) {
                        5 -> "5 dari 5 · Sangat puas"
                        4 -> "4 dari 5 · Puas"
                        3 -> "3 dari 5 · Cukup"
                        2 -> "2 dari 5 · Kurang"
                        else -> "1 dari 5 · Sangat kecewa"
                    },
                    color = TKColor.AccentText,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QUICK_TAGS.forEach { tag ->
                    key(tag) {
                        val selected = tag in state.tags
                        val tagDuration = rememberMotionDuration(TKMotionDurations.Short)
                        val tagBg by animateColorAsState(
                            targetValue = if (selected) TKColor.Orange else TKColor.Card,
                            animationSpec = tween(tagDuration, easing = TKMotionEasing.Standard),
                            label = "tagBg"
                        )
                        val tagFg by animateColorAsState(
                            targetValue = if (selected) TKColor.TextOnAccent else TKColor.AccentText,
                            animationSpec = tween(tagDuration, easing = TKMotionEasing.Standard),
                            label = "tagFg"
                        )
                        val tagPress = remember { MutableInteractionSource() }
                        Text(
                            tag,
                            color = tagFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(interactionSource = tagPress) { haptic(); onToggleTag(tag) }
                                .tkPressScale(tagPress, pressedScale = 0.94f)
                                .background(tagBg)
                                .border(1.dp, TKColor.AccentText, RoundedCornerShape(16.dp))
                                .padding(horizontal = TKSpacing.Screen, vertical = 9.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(TKSpacing.Sm))
            TextFieldDark(
                value = state.comment,
                onValueChange = onComment,
                placeholder = "Tulis ulasan (opsional)", label = "Ulasan (opsional)"
            )
            Spacer(Modifier.height(TKSpacing.Sm))
            Text("Foto ulasan (opsional, maksimal 5)", color = TKColor.Mist, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.photos.forEach { url ->
                    Box {
                        AsyncImage(
                            model = "${BuildConfig.BASE_URL}$url",
                            contentDescription = "Foto ulasan",
                            modifier = Modifier.size(72.dp).clip(TKShape.Media).clickable { preview = url }
                        )
                        IconButton(
                            onClick = { onRemovePhoto(url) },
                            modifier = Modifier.align(Alignment.TopEnd).size(36.dp)
                        ) {
                            Icon(Icons.Filled.Close, "Hapus foto", tint = TKColor.Red, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                if (state.photos.size < 5) {
                    Button(onClick = onPickPhotos, enabled = !state.uploadingPhotos) {
                        Text(if (state.uploadingPhotos) "Mengunggah..." else "Tambah foto")
                    }
                }
            }
            preview?.let { url ->
                AlertDialog(
        shape = TKShape.Sheet,
                    onDismissRequest = { preview = null },
                    confirmButton = { TextButton(onClick = { preview = null }) { Text("Tutup") } },
                    text = {
                        AsyncImage(
                            model = "${BuildConfig.BASE_URL}$url",
                            contentDescription = "Pratinjau foto",
                            modifier = Modifier.fillMaxWidth().height(320.dp).clip(TKShape.Media)
                        )
                    }
                )
            }
            Spacer(Modifier.height(TKSpacing.Sm))
            if (state.isSubmitting) {
                CircularProgressIndicator(color = TKColor.AccentText)
            } else {
                TKPrimaryButton("Kirim penilaian", onClick = onSubmit, modifier = Modifier.fillMaxWidth())
            }
            state.error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = TKColor.Red, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Struk ringkas (layar 08 bagian bawah). Juga dipakai untuk pesanan SELESAI. */
@Composable
internal fun ReceiptContent(order: OrderDto, onBack: () -> Unit, isFavorite: Boolean = false, onToggleFavorite: () -> Unit = {}, onReorder: (Long) -> Unit = {}, onReportReview: (Long) -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TKColor.Ink)
            .verticalScroll(rememberScrollState())
    ) {
        val finished = order.status == OrderStatus.SELESAI
        ScreenHeader(if (finished) "Pesanan selesai" else "Pembayaran berhasil", onBack = onBack)
        Column(
            modifier = Modifier.padding(horizontal = TKSpacing.Screen),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(TKShape.Card)
                    .background(TKColor.GreenSoft)
                    .padding(TKSpacing.Sm)
            ) {
                Icon(Icons.Filled.CheckCircle, "Pilih", tint = TKColor.Green, modifier = Modifier.size(36.dp).tkPopIn())
                Spacer(Modifier.height(TKSpacing.Xs))
                Text(
                    if (finished) "Pesanan selesai" else "Pembayaran berhasil",
                    color = TKColor.GreenDeep,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Struk ${order.code} · ${prettyDateId(order.scheduledDate)}",
                    color = TKColor.CreamText,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "${order.addressLabel} · ${order.serviceName}",
                    color = TKColor.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(order.addressFull, color = TKColor.CreamText, fontSize = 12.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = TKColor.Mist.copy(alpha = 0.4f))
                Spacer(Modifier.height(12.dp))
                ReceiptRow("Biaya jasa", Format.rupiah(order.serviceFee))
                ReceiptRow("Biaya kunjungan", Format.rupiah(order.visitFee))
                if (order.discount > 0) ReceiptRow("Diskon", "-${Format.rupiah(order.discount)}")
                Spacer(Modifier.height(TKSpacing.Xs))
                HorizontalDivider(color = TKColor.Mist.copy(alpha = 0.4f))
                Spacer(Modifier.height(TKSpacing.Xs))
                Row {
                    Text(
                        "Lunas · ${methodLabel(order)}",
                        color = TKColor.GreenDeep,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        Format.rupiah(order.total),
                        color = TKColor.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            ShareReceiptButton(order)
            Spacer(Modifier.height(10.dp))
            val reduceMotion = rememberReduceMotion()
            val favScale by animateFloatAsState(
                targetValue = if (isFavorite) 1f else 0.85f,
                animationSpec = if (reduceMotion) snap() else TKMotionSprings.Pop,
                label = "favStar"
            )
            OutlinedButton(
                onClick = onToggleFavorite,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = TKShape.Card,
                border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.InkLine),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.TextPrimary)
            ) {
                Icon(
                    if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    null,
                    tint = TKColor.TextAccent,
                    modifier = Modifier.size(20.dp).graphicsLayer {
                        scaleX = favScale
                        scaleY = favScale
                    }
                )
                Spacer(Modifier.width(10.dp))
                Text(if (isFavorite) "Teknisi favorit" else "Simpan teknisi favorit", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { onReorder(order.serviceId) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = TKShape.Card,
                border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.InkLine),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.TextPrimary)
            ) {
                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Pesan lagi layanan ini", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { onReportReview(order.id) }) { Text("Laporkan ulasan", color = TKColor.Red) }
            TKPrimaryButton("Kembali ke Beranda", onClick = onBack, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShareReceiptButton(order: OrderDto) {
    val context = androidx.compose.ui.platform.LocalContext.current
    OutlinedButton(
        onClick = { id.tukangkilat.app.ui.util.ReceiptPdf.createAndShare(context, order) },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = TKShape.Card,
        border = androidx.compose.foundation.BorderStroke(1.dp, TKColor.InkLine),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = TKColor.TextPrimary)
    ) {
        Icon(Icons.Filled.Send, "Kirim", modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("Bagikan struk PDF", fontWeight = FontWeight.SemiBold)
    }
}

private fun methodLabel(order: OrderDto): String = when {
    order.paymentStatus == PaymentStatus.BELUM_DIBAYAR && order.paymentMethod == PaymentMethod.TUNAI -> "Tunai (dibayar di tempat)"
    order.paymentMethod == PaymentMethod.TRANSFER -> "Transfer BCA"
    order.paymentMethod == PaymentMethod.DOMPET_DIGITAL -> "Dompet digital"
    order.paymentMethod == PaymentMethod.TUNAI -> "Tunai"
    else -> "-"
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = TKColor.CreamText, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = TKColor.GreenDeep, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
