package id.tukangkilat.app.ui.consumer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.data.repository.NotificationRepository
import id.tukangkilat.shared.AnnouncementDto
import kotlinx.coroutines.flow.MutableStateFlow
import id.tukangkilat.app.ui.components.EmptyView
import id.tukangkilat.app.ui.components.ScreenHeader
import id.tukangkilat.app.ui.components.TKMotionDurations
import id.tukangkilat.app.ui.components.TKMotionEasing
import id.tukangkilat.app.ui.components.rememberMotionDuration
import id.tukangkilat.app.ui.components.tkPressScale
import id.tukangkilat.app.ui.components.tkScreenEnter
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.theme.TKSpacing
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    val repository: NotificationRepository,
    private val api: ApiService
) : ViewModel() {
    private val _announcements = MutableStateFlow<List<AnnouncementDto>>(emptyList())
    val announcements = _announcements.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            runCatching { api.publicAnnouncements() }.onSuccess { _announcements.value = it }
            _isRefreshing.value = false
        }
    }

    fun markAllRead() = viewModelScope.launch { repository.markAllRead() }
    fun clear() = viewModelScope.launch { repository.clear() }
}

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenOrder: (Long) -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val allItems by viewModel.repository.notifications.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    var unreadOnly by remember { mutableStateOf(false) }
    val items = if (unreadOnly) allItems.filter { !it.read } else allItems

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TKColor.Ink)
            .tkScreenEnter()
    ) {
        ScreenHeader("Notifikasi", onBack = onBack)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = TKSpacing.Screen),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = unreadOnly,
                onClick = { unreadOnly = !unreadOnly },
                label = { Text(if (unreadOnly) "Belum dibaca" else "Semua") }
            )
            TextButton(onClick = { viewModel.markAllRead() }, enabled = allItems.isNotEmpty()) {
                Text("Tandai dibaca", color = if (allItems.isEmpty()) TKColor.Mist else TKColor.AccentText)
            }
            TextButton(onClick = { viewModel.clear() }, enabled = allItems.isNotEmpty()) {
                Text("Hapus semua", color = TKColor.Mist)
            }
        }
        if (items.isEmpty()) {
            EmptyView(
                title = "Belum ada notifikasi",
                subtitle = "Perubahan pesanan dan tawaran akan muncul di sini.",
                icon = { androidx.compose.material3.Icon(Icons.Filled.Notifications, "Notifikasi", tint = TKColor.Mist, modifier = Modifier.size(48.dp)) }
            )
        } else {
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh() }
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = TKSpacing.Screen),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(announcements, key = { "a${it.id}" }) { announcement ->
                        Column(Modifier.animateItem()) {
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, TKColor.InkLine, RoundedCornerShape(16.dp)).background(TKColor.Cream).padding(14.dp)
                            ) {
                                Text(announcement.title, color = TKColor.CreamText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(announcement.body, color = TKColor.CreamText, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    items(items, key = { it.id }) { item ->
                        Column(Modifier.animateItem()) {
                            NotificationCard(item, onOpen = { notification -> notification.orderId?.let(onOpenOrder) })
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}

private val notificationTimeFormat = SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id"))

@Composable
private fun NotificationCard(
    item: id.tukangkilat.app.data.repository.AppNotification,
    onOpen: (id.tukangkilat.app.data.repository.AppNotification) -> Unit
) {
    val time = notificationTimeFormat.format(Date(item.createdAt))
    val duration = rememberMotionDuration(TKMotionDurations.Short)
    val cardBg by animateColorAsState(
        targetValue = if (item.read) TKColor.InkSoft else TKColor.Cream,
        animationSpec = tween(duration, easing = TKMotionEasing.Standard),
        label = "notifBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (item.read) TKColor.Mist else TKColor.Orange,
        animationSpec = tween(duration, easing = TKMotionEasing.Standard),
        label = "notifIcon"
    )
    val titleColor by animateColorAsState(
        targetValue = if (item.read) TKColor.White else TKColor.Ink,
        animationSpec = tween(duration, easing = TKMotionEasing.Standard),
        label = "notifTitle"
    )
    val bodyColor by animateColorAsState(
        targetValue = if (item.read) TKColor.Mist else TKColor.CreamText,
        animationSpec = tween(duration, easing = TKMotionEasing.Standard),
        label = "notifBody"
    )
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TKSpacing.MinTouch)
            .clickable(interactionSource = pressSource) { onOpen(item) }
            .tkPressScale(pressSource, pressedScale = 0.99f)
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Notifications,
            "Notifikasi",
            tint = iconTint,
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, color = titleColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(item.body, color = bodyColor, fontSize = 12.sp)
            Text(time, color = TKColor.Mist, fontSize = 11.sp)
        }
    }
}
