package id.tukangkilat.app.ui.technician

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.ui.components.*
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.DirectPeerDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class TechnicianChatsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val peers: List<DirectPeerDto> = emptyList()
)

@HiltViewModel
class TechnicianChatsViewModel @Inject constructor(private val api: ApiService) : ViewModel() {
    private val _state = MutableStateFlow(TechnicianChatsUiState())
    val state: StateFlow<TechnicianChatsUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                _state.value = TechnicianChatsUiState(isLoading = false, peers = api.directPeerSummaries())
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }
    }
}

@Composable
fun TechnicianChatsScreen(onOpenChat: (Long) -> Unit, onBack: () -> Unit, viewModel: TechnicianChatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { TKTopAppBar("Percakapan", onBack = onBack, showBell = false) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).tkScreenEnter()) {
            when {
                state.isLoading -> SkeletonCard()
                state.error != null && state.peers.isEmpty() ->
                    ErrorView(message = state.error ?: "Ada kendala sebentar", onRetry = viewModel::refresh)
                state.peers.isEmpty() -> StateView(
                    kind = StateViewKind.Empty,
                    title = "Belum ada percakapan",
                    description = "Percakapan dengan konsumen akan muncul di sini."
                )
                else -> LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = TKSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(TKSpacing.Xs)
                ) {
                    items(state.peers, key = { it.peerId }) { peer ->
                        val name = peer.peerName.ifBlank { "Konsumen #${peer.peerId}" }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = TKSpacing.MinTouch)
                                .clip(TKShape.Card)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { onOpenChat(peer.peerId) }
                                .padding(TKSpacing.Sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(40.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    name.trim().take(1).uppercase(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(TKSpacing.Xs))
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (peer.lastMessage.isNotBlank()) {
                                    Text(
                                        peer.lastMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                peerTime(peer.lastAt)?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall)
                                }
                                if (peer.unreadCount > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ) { Text(peer.unreadCount.toString()) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Compact chat timestamp: time for today, day and month otherwise. */
private fun peerTime(iso: String): String? = runCatching {
    val local = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
    val pattern = if (local.toLocalDate() == LocalDate.now()) "HH:mm" else "dd MMM"
    local.format(DateTimeFormatter.ofPattern(pattern, Locale("id")))
}.getOrNull()
