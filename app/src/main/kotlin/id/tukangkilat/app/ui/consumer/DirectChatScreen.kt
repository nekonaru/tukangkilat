package id.tukangkilat.app.ui.consumer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Immutable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.data.ws.WsManager
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.shared.WsEventType
import id.tukangkilat.app.data.local.SessionManager
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class DirectChatUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val messages: List<DirectMessageDto> = emptyList(),
    val draft: String = "",
    val myUserId: Long = -1L,
    val services: List<ServiceDto> = emptyList(),
    val proposalDescription: String = "",
    val proposalPrice: String = "",
    val proposalDate: String = "",
    val proposalTime: String = "",
    val selectedServiceId: Long? = null,
    val notice: String? = null,
    val search: String = "",
    val templates: List<TemplateDto> = emptyList(),
    val typing: Boolean = false,
    val uploadingPhoto: Boolean = false
)

@HiltViewModel
class DirectChatViewModel @Inject constructor(
    private val api: ApiService,
    private val sessionManager: SessionManager,
    private val wsManager: WsManager
) : ViewModel() {
    private val _state = MutableStateFlow(DirectChatUiState())
    val state: StateFlow<DirectChatUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { sessionManager.session.first().user?.id }
                .getOrNull()?.let { id -> _state.value = _state.value.copy(myUserId = id) }
        }
    }

    fun load(peerId: Long, technicianSide: Boolean) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val messages = if (technicianSide) api.technicianDirectMessages(peerId)
                else api.consumerMessages(peerId)
                val services = if (technicianSide) runCatching { api.services() }.getOrDefault(emptyList()) else emptyList()
                val templates = if (technicianSide) runCatching { api.chatTemplates() }.getOrDefault(emptyList()) else emptyList()
                runCatching {
                    if (technicianSide) api.markTechnicianPeerRead(peerId) else api.markConsumerPeerRead(peerId)
                }
                _state.value = _state.value.copy(
                    isLoading = false,
                    messages = messages,
                    services = services,
                    templates = templates,
                    selectedServiceId = _state.value.selectedServiceId ?: services.firstOrNull()?.id
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }
    }

    fun onDraft(value: String) {
        val wasEmpty = _state.value.draft.isEmpty()
        _state.value = _state.value.copy(draft = value)
        if (wasEmpty && value.isNotEmpty()) {
            viewModelScope.launch { runCatching { api.notifyTyping(currentPeer) } }
        }
    }

    private var currentPeer: Long = -1L

    fun setPeer(peerId: Long) { currentPeer = peerId }

    private var typingJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            wsManager.events.collect { event ->
                if (event.type == WsEventType.CHAT_TYPING || event.type == WsEventType.CHAT_SILENT ||
                    event.type == WsEventType.CHAT_MESSAGE) {
                    typingJob?.cancel()
                    typingJob = viewModelScope.launch {
                        _state.value = _state.value.copy(typing = true)
                        kotlinx.coroutines.delay(1500)
                        _state.value = _state.value.copy(typing = false)
                        if (currentPeer > 0) load(currentPeer, technicianSideValue)
                    }
                }
            }
        }
    }

    fun togglePin(messageId: Long, pinned: Boolean) {
        val peer = currentPeer
        if (peer <= 0) return
        viewModelScope.launch {
            try {
                val req = mapOf("pinned" to !pinned)
                if (technicianSideValue) api.pinTechnicianMessage(messageId, req)
                else api.pinConsumerMessage(messageId, req)
                _state.value = _state.value.copy(notice = if (pinned) "Semat dilepas" else "Pesan disematkan")
                load(peer, technicianSideValue)
            } catch (e: Exception) { _state.value = _state.value.copy(notice = e.cleanApiError()) }
        }
    }

    fun onSearch(value: String) { _state.value = _state.value.copy(search = value) }

    suspend fun exportText(peer: Long): String =
        if (technicianSideValue) api.exportTechnicianChat(peer) else api.exportChat(peer)

    private var technicianSideValue: Boolean = false

    fun setSide(value: Boolean) { technicianSideValue = value }

    fun deleteMessage(peerId: Long, technicianSide: Boolean, messageId: Long) {
        viewModelScope.launch {
            try {
                if (technicianSide) api.deleteTechnicianMessage(messageId)
                else api.deleteConsumerMessage(messageId)
                load(peerId, technicianSide)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.cleanApiError())
            }
        }
    }

    fun clearChat(peerId: Long, technicianSide: Boolean) {
        viewModelScope.launch {
            try {
                if (technicianSide) api.clearTechnicianChat(peerId)
                else api.clearConsumerChat(peerId)
                load(peerId, technicianSide)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.cleanApiError())
            }
        }
    }

    fun send(peerId: Long, technicianSide: Boolean) {
        val body = _state.value.draft.trim()
        if (body.isBlank()) return
        _state.value = _state.value.copy(draft = "")
        viewModelScope.launch {
            try {
                sendRequest(peerId, technicianSide, body, null)
                load(peerId, technicianSide)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.cleanApiError(), draft = body)
            }
        }
    }

    private suspend fun sendRequest(
        peerId: Long,
        technicianSide: Boolean,
        body: String,
        photoUrl: String?
    ) {
        val req = SendDirectMessageRequest(body, photoUrl)
        if (technicianSide) api.sendTechnicianMessage(peerId, req)
        else api.sendConsumerMessage(peerId, req)
    }

    /** Uploads one photo and sends it as a chat attachment. */
    fun sendPhoto(context: android.content.Context, uri: android.net.Uri, peerId: Long, technicianSide: Boolean) {
        if (_state.value.uploadingPhoto) return
        viewModelScope.launch {
            _state.value = _state.value.copy(uploadingPhoto = true, error = null)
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
                val url = api.uploadPhoto(part)["url"]
                    ?: throw IllegalStateException("Unggahan foto gagal")
                sendRequest(peerId, technicianSide, "Foto", url)
                load(peerId, technicianSide)
                _state.value = _state.value.copy(uploadingPhoto = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(uploadingPhoto = false, error = e.cleanApiError())
            }
        }
    }

    fun onProposal(field: String, value: String) {
        _state.value = when (field) {
            "description" -> _state.value.copy(proposalDescription = value)
            "price" -> _state.value.copy(proposalPrice = value)
            "date" -> _state.value.copy(proposalDate = value)
            "time" -> _state.value.copy(proposalTime = value)
            else -> _state.value
        }
    }

    fun selectService(id: Long) { _state.value = _state.value.copy(selectedServiceId = id) }

    fun submitProposal(peerId: Long) {
        val s = _state.value
        val price = s.proposalPrice.toLongOrNull()
        val serviceId = s.selectedServiceId
        if (price == null || price <= 0) {
            _state.value = s.copy(notice = "Isi harga dengan angka")
            return
        }
        if (serviceId == null) {
            _state.value = s.copy(notice = "Pilih layanan")
            return
        }
        if (s.proposalDescription.isBlank() || s.proposalDate.isBlank()) {
            _state.value = s.copy(notice = "Isi masalah dan tanggal")
            return
        }
        viewModelScope.launch {
            try {
                api.createProposal(
                    CreateProposalRequest(
                        consumerId = peerId,
                        serviceId = serviceId,
                        description = s.proposalDescription,
                        price = price,
                        scheduledDate = s.proposalDate,
                        customTime = s.proposalTime.ifBlank { null }
                    )
                )
                _state.value = _state.value.copy(
                    notice = "Penawaran dikirim",
                    proposalDescription = "",
                    proposalPrice = ""
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(notice = e.cleanApiError())
            }
        }
    }

    fun report(messageId: Long, technicianSide: Boolean, reason: String) {
        viewModelScope.launch {
            try {
                val req = ReportMessageRequest(messageId, reason)
                if (technicianSide) api.reportTechnicianMessage(messageId, req)
                else api.reportConsumerMessage(messageId, req)
                _state.value = _state.value.copy(notice = "Pesan dilaporkan")
            } catch (e: Exception) {
                _state.value = _state.value.copy(notice = e.cleanApiError())
            }
        }
    }

    fun clearNotice() { _state.value = _state.value.copy(notice = null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectChatScreen(
    peerId: Long,
    technicianSide: Boolean,
    onBack: () -> Unit,
    viewModel: DirectChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showProposal by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<DirectMessageDto?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val chatContext = LocalContext.current
    val photoLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.sendPhoto(chatContext, uri, peerId, technicianSide) }

    LaunchedEffect(peerId, technicianSide) {
        viewModel.setPeer(peerId)
        viewModel.setSide(technicianSide)
        viewModel.load(peerId, technicianSide)
    }
    LaunchedEffect(state.notice) {
        state.notice?.let { snackbar.showSnackbar(it); viewModel.clearNotice() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TKTopAppBar(
                if (technicianSide) "Chat konsumen" else "Chat teknisi",
                onBack = onBack,
                showBell = false
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).tkScreenEnter().imePadding()) {
            if (state.error != null && state.messages.isEmpty()) {
                ErrorView(message = state.error ?: "Ada kendala sebentar", onRetry = { viewModel.load(peerId, technicianSide) })
            } else {
                if (state.typing) Text("Lawan bicara sedang mengetik...", style = MaterialTheme.typography.bodySmall)
                TKOutlinedField(
                    value = state.search,
                    onValueChange = viewModel::onSearch,
                    placeholder = "Cari pesan",
                    accessibilityLabel = "Cari pesan",
                    modifier = Modifier.padding(horizontal = TKSpacing.Sm)
                )
                LazyColumn(
                    Modifier.fillMaxSize().weight(1f).padding(horizontal = TKSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(TKSpacing.Xs)
                ) {
                    if (state.messages.isEmpty() && state.search.isBlank()) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = TKSpacing.Xl),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Filled.Chat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.height(TKSpacing.Sm))
                                Text(
                                    "Belum ada pesan",
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(Modifier.height(TKSpacing.Xxs))
                                Text(
                                    if (technicianSide) "Sapa konsumen dengan pesan pertama."
                                    else "Sapa teknisi dengan pesan pertama.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                    items(state.messages.filter {
                        it.pinned && (state.search.isBlank() || it.body.contains(state.search, true))
                    }, key = { "pin${it.id}" }) { message ->
                        Column(Modifier.animateItem()) {
                            Text("Tersemat: ${message.body}", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    }
                    items(
                        state.messages.filter { it.pinned.not() &&
                            (state.search.isBlank() || it.body.contains(state.search, true)) },
                        key = { it.id }
                    ) { message ->
                        val mine = message.senderId == state.myUserId
                        Column(Modifier.animateItem()) {
                        ChatBubble(
                            text = message.body,
                            time = chatTime(message.createdAt),
                            mine = mine
                        )
                        if (!message.photoUrl.isNullOrBlank()) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                            ) {
                                Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                                    androidx.compose.foundation.Image(
                                        painter = coil.compose.rememberAsyncImagePainter(
                                            coil.request.ImageRequest.Builder(LocalContext.current)
                                                .data(id.tukangkilat.app.BuildConfig.BASE_URL + message.photoUrl)
                                                .crossfade(true)
                                                .build()
                                        ),
                                        contentDescription = "Foto dari chat",
                                        modifier = Modifier
                                            .size(180.dp)
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                            .clickable(enabled = mine) { deleteTarget = message }
                                    )
                                    Text(
                                        if (mine) "Ketuk foto untuk menghapus" else "Foto",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { viewModel.togglePin(message.id, message.pinned) }) {
                            Text(if (message.pinned) "Lepaskan sematan" else "Sematkan")
                        }
                        if (!mine) {
                            TextButton(onClick = { viewModel.report(message.id, technicianSide, "Pesan tidak pantas") }) {
                                Text("Laporkan pesan", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(TKSpacing.Xs)) {
                    val exportContext = androidx.compose.ui.platform.LocalContext.current
                    TextButton(onClick = {
                        viewModel.viewModelScope.launch {
                            try {
                                val text = viewModel.exportText(peerId)
                                val clipboard = exportContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Riwayat chat", text))
                            } catch (_: Exception) {}
                        }
                    }) { Text("Ekspor") }
                    TextButton(onClick = { showClearConfirm = true }) { Text("Bersihkan chat") }
                    if (technicianSide && state.templates.isNotEmpty()) {
                        var showTemplates by remember { mutableStateOf(false) }
                        TextButton(onClick = { showTemplates = true }) { Text("Template") }
                        if (showTemplates) {
                            AlertDialog(
        shape = TKShape.Sheet,
                                onDismissRequest = { showTemplates = false },
                                confirmButton = { TextButton(onClick = { showTemplates = false }) { Text("Tutup") } },
                                text = {
                                    Column {
                                        state.templates.forEach { template ->
                                            TextButton(onClick = {
                                                viewModel.onDraft(template.body)
                                                showTemplates = false
                                            }) { Text(template.title) }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                if (technicianSide) {
                    TextButton(onClick = { showProposal = true }) {
                        Text("Ajukan penawaran harga", color = MaterialTheme.colorScheme.tertiary)
                    }
                }
                Row(Modifier.padding(TKSpacing.Xs), verticalAlignment = Alignment.CenterVertically) {
                    TKOutlinedField(
                        value = state.draft,
                        onValueChange = viewModel::onDraft,
                        label = "Tulis pesan",
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { photoLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    ) }) {
                        Icon(Icons.Filled.AddAPhoto, "Kirim foto", tint = TKColor.TextAccent)
                    }
                    val sendSource = remember { MutableInteractionSource() }
                    val sendHaptic = rememberTkHaptics()
                    IconButton(
                        onClick = { sendHaptic(); viewModel.send(peerId, technicianSide) },
                        interactionSource = sendSource,
                        modifier = Modifier.tkPressScale(sendSource, pressedScale = 0.92f)
                    ) {
                        Icon(Icons.Filled.Send, "Kirim", tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
        shape = TKShape.Sheet,
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus foto?") },
            text = { Text("Foto dan pesan ini akan dihapus dari percakapan.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMessage(peerId, technicianSide, target.id)
                    deleteTarget = null
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
        shape = TKShape.Sheet,
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Bersihkan chat?") },
            text = { Text("Semua pesan dengan pengguna ini akan dihapus.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearChat(peerId, technicianSide)
                    showClearConfirm = false
                }) { Text("Bersihkan") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Batal") } }
        )
    }

    if (showProposal) {
        AlertDialog(
        shape = TKShape.Sheet,
            onDismissRequest = { showProposal = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.submitProposal(peerId)
                    showProposal = false
                }) { Text("Kirim penawaran") }
            },
            dismissButton = { TextButton(onClick = { showProposal = false }) { Text("Batal") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Ajukan harga", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(TKSpacing.Xs))
                    state.services.forEach { service ->
                        ChoiceFilterChip(
                            label = service.name,
                            selected = service.id == state.selectedServiceId,
                            onClick = { viewModel.selectService(service.id) }
                        )
                    }
                    TKOutlinedField(
                        value = state.proposalDescription,
                        onValueChange = { viewModel.onProposal("description", it) },
                        label = "Permasalahan"
                    )
                    TKOutlinedField(
                        value = state.proposalPrice,
                        onValueChange = { viewModel.onProposal("price", it) },
                        label = "Harga penawaran (Rp)"
                    )
                    TKOutlinedField(
                        value = state.proposalDate,
                        onValueChange = { viewModel.onProposal("date", it) },
                        label = "Tanggal (YYYY-MM-DD)"
                    )
                    TKOutlinedField(
                        value = state.proposalTime,
                        onValueChange = { viewModel.onProposal("time", it) },
                        label = "Jam (opsional, HH:mm)"
                    )
                }
            }
        )
    }
}

/** ISO instant to HH:mm; falls back to the raw prefix when parsing fails. */
internal fun chatTime(iso: String): String = runCatching {
    java.time.OffsetDateTime.parse(iso)
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault(iso.take(5))
