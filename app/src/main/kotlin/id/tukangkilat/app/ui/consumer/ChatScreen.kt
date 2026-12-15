package id.tukangkilat.app.ui.consumer

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Immutable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.data.ws.WsManager
import id.tukangkilat.app.ui.components.ScreenHeader
import id.tukangkilat.app.ui.components.rememberTkHaptics
import id.tukangkilat.app.ui.components.tkPressScale
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.MessageDto
import id.tukangkilat.shared.WsEventType
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.AddAPhoto
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@Immutable
data class ChatUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val messages: List<MessageDto> = emptyList(),
    val myUserId: Long? = null,
    val draft: String = ""
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val orderRepository: OrderRepository,
    private val wsManager: WsManager,
    private val sessionManager: id.tukangkilat.app.data.local.SessionManager,
    private val api: id.tukangkilat.app.data.api.ApiService
) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var wsJob: Job? = null
    @Volatile private var pollActive = true

    fun setPollActive(value: Boolean) { pollActive = value }

    fun load(orderId: Long, technicianSide: Boolean) {
        pollJob?.cancel()
        wsJob?.cancel()
        viewModelScope.launch {
            try {
                val s = sessionManager.session.first()
                s.user?.let { u -> _state.value = _state.value.copy(myUserId = u.id) }
            } catch (_: Exception) {}
            refresh(orderId, technicianSide)
        }
        wsJob = viewModelScope.launch {
            wsManager.events.collect { event ->
                if (event.type == WsEventType.CHAT_MESSAGE && event.orderId == orderId) {
                    refresh(orderId, technicianSide)
                }
            }
        }
        pollJob = viewModelScope.launch {
            while (true) {
                delay(5_000)
                if (pollActive) refresh(orderId, technicianSide)
            }
        }
    }

    private suspend fun refresh(orderId: Long, technicianSide: Boolean) {
        try {
            val messages = if (technicianSide) orderRepository.technicianMessages(orderId)
            else orderRepository.messages(orderId)
            _state.value = _state.value.copy(isLoading = false, messages = messages, error = null)
        } catch (e: Exception) {
            _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
        }
    }

    fun onDraft(value: String) { _state.value = _state.value.copy(draft = value) }

    fun sendPhoto(context: android.content.Context, uri: android.net.Uri, orderId: Long, technicianSide: Boolean) {
        viewModelScope.launch {
            try {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Foto tidak bisa dibaca")
                }
                if (bytes.size > 5 * 1024 * 1024) throw IllegalStateException("Ukuran foto maksimal 5 MB")
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val ext = if (mime.contains("png")) "png" else "jpg"
                val part = okhttp3.MultipartBody.Part.createFormData(
                    "file",
                    "chat.$ext",
                    bytes.toRequestBody(mime.toMediaType())
                )
                val url = api.uploadPhoto(part)["url"] ?: throw IllegalStateException("Unggahan foto gagal")
                if (technicianSide) orderRepository.technicianSendMessage(orderId, "Foto", url)
                else orderRepository.sendMessage(orderId, "Foto", url)
                refresh(orderId, technicianSide)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.cleanApiError())
            }
        }
    }

    fun send(orderId: Long, technicianSide: Boolean) {
        val body = _state.value.draft.trim()
        if (body.isBlank()) return
        _state.value = _state.value.copy(draft = "")
        viewModelScope.launch {
            try {
                if (technicianSide) orderRepository.technicianSendMessage(orderId, body)
                else orderRepository.sendMessage(orderId, body)
                refresh(orderId, technicianSide)
            } catch (e: Exception) {
                _state.value = _state.value.copy(draft = body, error = e.cleanApiError())
            }
        }
    }
}

@Composable
fun ChatScreen(
    orderId: Long,
    technicianSide: Boolean,
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val chatContext = LocalContext.current
    val photoLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.sendPhoto(chatContext, uri, orderId, technicianSide) }

    LaunchedEffect(orderId) { viewModel.load(orderId, technicianSide) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.setPollActive(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.setPollActive(false) }
    val lastMessageId = state.messages.lastOrNull()?.id
    LaunchedEffect(lastMessageId) {
        if (lastMessageId != null) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TKColor.Ink)
            .imePadding()
    ) {
        ScreenHeader(if (technicianSide) "Pesan ke konsumen" else "Pesan ke teknisi", onBack = onBack)

        if (state.isLoading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TKColor.AccentText)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = TKSpacing.Sm),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.messages, key = { it.id }) { message ->
                    val mine = message.senderId == state.myUserId
                    Box(Modifier.animateItem()) { ChatBubble(message = message, mine = mine) }
                }
                if (state.messages.isEmpty()) {
                    item {
                        Text(
                            "Belum ada pesan. Mulai obrolan.",
                            color = TKColor.Mist,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(TKSpacing.Md)
                        )
                    }
                }
            }
        }

        // composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TKColor.InkSoft)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.draft,
                onValueChange = viewModel::onDraft,
                modifier = Modifier
                    .weight(1f)
                    .background(TKColor.Card, TKShape.Button),
                placeholder = { Text("Tulis pesan...", color = TKColor.TextSecondary) },
                shape = TKShape.Button,
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TKColor.Orange,
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedTextColor = TKColor.TextPrimary,
                    unfocusedTextColor = TKColor.TextPrimary,
                    focusedContainerColor = TKColor.Card,
                    unfocusedContainerColor = TKColor.Card,
                    cursorColor = TKColor.Orange
                )
            )
            Spacer(Modifier.width(TKSpacing.Xs))
            IconButton(
                onClick = {
                    photoLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.size(TKSpacing.MinTouch)
            ) {
                Icon(Icons.Filled.AddAPhoto, "Kirim foto", tint = TKColor.TextAccent)
            }
            val sendSource = remember { MutableInteractionSource() }
            val sendHaptic = rememberTkHaptics()
            IconButton(
                onClick = { sendHaptic(); viewModel.send(orderId, technicianSide) },
                interactionSource = sendSource,
                modifier = Modifier
                    .size(TKSpacing.MinTouch)
                    .tkPressScale(sendSource, pressedScale = 0.92f)
                    .background(TKColor.Orange, androidx.compose.foundation.shape.CircleShape)
            ) {
                Icon(Icons.Filled.Send, "Kirim", tint = TKColor.TextOnAccent)
            }
        }
    }
}

@Composable
private fun ChatBubble(message: MessageDto, mine: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (mine) 16.dp else 4.dp,
                        bottomEnd = if (mine) 4.dp else 16.dp
                    )
                )
                .background(if (mine) TKColor.Orange else TKColor.Card)
                .padding(10.dp)
        ) {
            if (!mine) {
                Text(message.senderName, color = TKColor.CreamText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
            }
            message.photoUrl?.let { path ->
                val context = LocalContext.current
                coil.compose.AsyncImage(
                    model = coil.request.ImageRequest.Builder(context)
                        .data(id.tukangkilat.app.BuildConfig.BASE_URL + path)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Foto dari chat",
                    modifier = Modifier.size(180.dp).clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(message.body, color = if (mine) TKColor.TextOnAccent else TKColor.TextPrimary, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                formatTime(message.createdAt),
                color = if (mine) TKColor.TextOnAccent else TKColor.CreamText,
                fontSize = 11.sp
            )
        }
    }
}

private fun formatTime(iso: String): String =
    runCatching {
        OffsetDateTime.parse(iso).format(DateTimeFormatter.ofPattern("HH.mm"))
    }.getOrDefault("")
