package id.tukangkilat.app.ui.consumer

import id.tukangkilat.app.ui.theme.TKSpacing

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.core.content.ContextCompat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.local.FavoriteTechnician
import id.tukangkilat.app.data.repository.AuthRepository
import id.tukangkilat.app.data.repository.FavoriteRepository
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.data.repository.OrderRepository
import id.tukangkilat.app.ui.components.ScreenHeader
import id.tukangkilat.app.ui.components.TextFieldDark
import id.tukangkilat.app.ui.components.AvatarCircle
import id.tukangkilat.app.ui.components.TKGroupedSection
import id.tukangkilat.app.ui.components.TKListRow
import id.tukangkilat.app.ui.components.TKRowDivider
import id.tukangkilat.app.ui.components.ConfirmDialog
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.AddressDto
import id.tukangkilat.shared.AddressUpsertRequest
import id.tukangkilat.shared.ChangePasswordRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject

data class AccountUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val fullName: String = "",
    val username: String = "",
    val phone: String = "",
    val addresses: List<AddressDto> = emptyList(),
    val favorites: List<FavoriteTechnician> = emptyList(),
    val snackbar: String? = null
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val orderRepository: OrderRepository,
    private val favoriteRepository: FavoriteRepository,
    private val api: ApiService
) : ViewModel() {

    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            authRepository.currentSession().collect { s ->
                s.user?.let { u ->
                    _state.value = _state.value.copy(
                        fullName = u.fullName,
                        username = u.username,
                        phone = u.phone.orEmpty()
                    )
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                val addresses = orderRepository.addresses()
                favoriteRepository.refresh()
                _state.value = _state.value.copy(
                    isLoading = false,
                    addresses = addresses,
                    favorites = favoriteRepository.items.value
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
            }
        }
    }

    fun changePassword(oldPassword: String, newPassword: String, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                api.changePassword(ChangePasswordRequest(oldPassword, newPassword))
                _state.value = _state.value.copy(snackbar = "Password berhasil diubah")
                onDone()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun setPrimary(address: AddressDto) {
        viewModelScope.launch {
            try {
                orderRepository.updateAddress(
                    address.id,
                    AddressUpsertRequest(address.label, address.fullAddress, address.lat, address.lng, isPrimary = true)
                )
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun saveAddress(
        existing: AddressDto?,
        label: String,
        fullAddress: String,
        lat: Double,
        lng: Double
    ) {
        viewModelScope.launch {
            try {
                val request = AddressUpsertRequest(
                    label.trim(),
                    fullAddress.trim(),
                    lat,
                    lng,
                    isPrimary = existing?.isPrimary ?: _state.value.addresses.isEmpty()
                )
                if (existing == null) orderRepository.addAddress(request)
                else orderRepository.updateAddress(existing.id, request)
                refresh()
                _state.value = _state.value.copy(snackbar = if (existing == null) "Alamat ditambahkan" else "Alamat diperbarui")
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun deleteAddress(address: AddressDto) {
        viewModelScope.launch {
            try {
                orderRepository.deleteAddress(address.id)
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(snackbar = e.cleanApiError())
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    fun removeFavorite(userId: Long) {
        viewModelScope.launch {
            favoriteRepository.remove(userId)
            _state.value = _state.value.copy(favorites = favoriteRepository.items.value)
        }
    }

    fun clearSnackbar() { _state.value = _state.value.copy(snackbar = null) }
}

@Composable
fun AccountScreen(
    onNotifications: () -> Unit,
    onSettings: () -> Unit = {},
    onWallet: () -> Unit = {},
    onTrust: () -> Unit = {},
    onMarket: () -> Unit = {},
    onQuality: () -> Unit = {},
    onBrowseTechnicians: () -> Unit,
    viewModel: AccountViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showAddressDialog by remember { mutableStateOf(false) }
    var showAddressEditor by remember { mutableStateOf(false) }
    var addressBeingEdited by remember { mutableStateOf<AddressDto?>(null) }
    var showFavorites by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.snackbar) {
        state.snackbar?.let { snackbarHostState.showSnackbar(it); viewModel.clearSnackbar() }
    }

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
            ScreenHeader("Akun")
            state.error?.let { message ->
                Text(
                    message,
                    color = TKColor.Red,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = TKSpacing.Sm)
                )
                TextButton(onClick = { viewModel.refresh() }) { Text("Coba lagi", color = TKColor.AccentText) }
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = TKSpacing.Sm, vertical = TKSpacing.Xs)
                            .background(MaterialTheme.colorScheme.surfaceContainer, TKShape.Card)
                            .padding(TKSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarCircle(state.fullName.ifBlank { "U" }, size = 56)
                        Spacer(Modifier.width(TKSpacing.Sm))
                        Column(Modifier.weight(1f)) {
                            Text(state.fullName.ifBlank { "Pengguna" }, style = MaterialTheme.typography.titleMedium)
                            Text("@${state.username}", style = MaterialTheme.typography.bodySmall, color = TKColor.Mist)
                            if (state.phone.isNotBlank()) {
                                Text(state.phone, style = MaterialTheme.typography.bodySmall, color = TKColor.Mist)
                            }
                        }
                    }
                    Spacer(Modifier.height(TKSpacing.Sm))
                }
                item {
                    Column(
                        Modifier.padding(horizontal = TKSpacing.Sm),
                        verticalArrangement = Arrangement.spacedBy(TKSpacing.Md)
                    ) {
                        TKGroupedSection("Layanan") {
                            TKListRow(
                                "Dompet dan langganan",
                                icon = Icons.Filled.AccountBalanceWallet,
                                subtitle = "Saldo, cashback, dan paket langganan",
                                onClick = onWallet
                            )
                            TKRowDivider()
                            TKListRow(
                                "Pusat kepercayaan",
                                icon = Icons.Filled.Shield,
                                subtitle = "Keamanan dan perlindungan",
                                onClick = onTrust
                            )
                            TKRowDivider()
                            TKListRow(
                                "Pasar",
                                icon = Icons.Filled.Storefront,
                                subtitle = "Promo, beli bersama, wishlist, dan lelang",
                                onClick = onMarket
                            )
                            TKRowDivider()
                            TKListRow(
                                "Kualitas platform",
                                icon = Icons.Filled.VerifiedUser,
                                subtitle = "Diagnostik, sinkronisasi offline, dan widget",
                                onClick = onQuality
                            )
                        }
                        TKGroupedSection("Akun") {
                            TKListRow(
                                "Ubah password",
                                icon = Icons.Filled.Lock,
                                subtitle = "Ganti password akun kamu",
                                onClick = { showPasswordDialog = true }
                            )
                            TKRowDivider()
                            TKListRow(
                                "Kelola alamat",
                                icon = Icons.Filled.Place,
                                subtitle = "${state.addresses.size} alamat tersimpan",
                                onClick = { showAddressDialog = true }
                            )
                            TKRowDivider()
                            TKListRow(
                                "Notifikasi",
                                icon = Icons.Filled.Notifications,
                                subtitle = "Status pesanan dan promosi",
                                onClick = onNotifications
                            )
                            TKRowDivider()
                            TKListRow(
                                "Pengaturan",
                                icon = Icons.Filled.Settings,
                                subtitle = "Tampilan dan server",
                                onClick = onSettings
                            )
                        }
                        TKGroupedSection("Teknisi") {
                            TKListRow(
                                "Teknisi favorit",
                                icon = Icons.Filled.Star,
                                subtitle = "${state.favorites.size} teknisi tersimpan",
                                onClick = { showFavorites = true }
                            )
                            TKRowDivider()
                            TKListRow(
                                "Cari teknisi terverifikasi",
                                icon = Icons.Filled.Search,
                                subtitle = "Lihat teknisi di dekat kamu",
                                onClick = onBrowseTechnicians
                            )
                        }
                        TKGroupedSection("Sesi") {
                            TKListRow(
                                "Keluar akun",
                                icon = Icons.Filled.Logout,
                                subtitle = "Kamu bisa masuk lagi kapan saja",
                                destructive = true,
                                onClick = { showLogoutConfirm = true }
                            )
                        }
                    }
                    Spacer(Modifier.height(TKSpacing.Md))
                }
            }
        }
    }

    if (showFavorites) {
        AlertDialog(
        shape = TKShape.Sheet,
            onDismissRequest = { showFavorites = false },
            containerColor = TKColor.InkSoft,
            title = { Text("Teknisi favorit", color = TKColor.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    if (state.favorites.isEmpty()) {
                        Text("Belum ada teknisi favorit. Simpan teknisi dari struk pesanan selesai.", color = TKColor.Mist, fontSize = 13.sp)
                    } else {
                        state.favorites.forEach { fav ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fav.fullName, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Rating ${fav.ratingAvg} · ${fav.jobsCount} pekerjaan", color = TKColor.Mist, fontSize = 11.sp)
                                }
                                TextButton(onClick = { viewModel.removeFavorite(fav.userId) }) {
                                    Text("Hapus", color = TKColor.Red, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFavorites = false }) { Text("Tutup", color = TKColor.AccentText) } }
        )
    }


    if (showLogoutConfirm) {
        ConfirmDialog(
            title = "Keluar dari Tukang Kilat?",
            message = "Kamu akan keluar dari akun ini. Kamu bisa masuk lagi kapan saja.",
            confirmLabel = "Keluar",
            onConfirm = { showLogoutConfirm = false; viewModel.logout() },
            onDismiss = { showLogoutConfirm = false }
        )
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSubmit = { old, new -> viewModel.changePassword(old, new) { showPasswordDialog = false } }
        )
    }
    if (showAddressDialog) {
        AddressDialog(
            addresses = state.addresses,
            onDismiss = { showAddressDialog = false },
            onSetPrimary = viewModel::setPrimary,
            onDelete = viewModel::deleteAddress,
            onAdd = {
                addressBeingEdited = null
                showAddressEditor = true
            },
            onEdit = { address ->
                addressBeingEdited = address
                showAddressEditor = true
            }
        )
    }

    if (showAddressEditor) {
        AddressEditorDialog(
            existing = addressBeingEdited,
            onDismiss = { showAddressEditor = false },
            onSave = { label, fullAddress, lat, lng ->
                viewModel.saveAddress(addressBeingEdited, label, fullAddress, lat, lng)
                showAddressEditor = false
            }
        )
    }
}

@Composable
private fun AddressEditorDialog(
    existing: AddressDto?,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf(existing?.label ?: "Rumah") }
    var fullAddress by remember { mutableStateOf(existing?.fullAddress ?: "") }
    var latText by remember { mutableStateOf(existing?.lat?.toString().orEmpty()) }
    var lngText by remember { mutableStateOf(existing?.lng?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionGranted = it
        if (!it) error = "Izin lokasi ditolak. Isi titik lokasi Manual atau izinkan di pengaturan."
    }

    fun useCurrentLocation() {
        if (!permissionGranted) {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }
        scope.launch {
            try {
                val location = LocationServices.getFusedLocationProviderClient(context).lastLocation.await()
                if (location == null) {
                    error = "Lokasi belum tersedia. Coba lagi atau isi manual."
                    return@launch
                }
                latText = location.latitude.toString()
                lngText = location.longitude.toString()
                if (fullAddress.isBlank()) {
                    val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val geocoder = Geocoder(context, Locale.forLanguageTag("id"))
                        @Suppress("DEPRECATION")
                        try {
                            geocoder.getFromLocation(location.latitude, location.longitude, 1)
                                ?.firstOrNull()?.getAddressLine(0)
                        } catch (e: Exception) { null }
                    }
                    fullAddress = text ?: "Lokasi saya (${location.latitude}, ${location.longitude})"
                }
                error = null
            } catch (e: Exception) {
                error = e.cleanApiError()
            }
        }
    }

    AlertDialog(
        shape = TKShape.Sheet,
        onDismissRequest = onDismiss,
        containerColor = TKColor.InkSoft,
        title = {
            Text(if (existing == null) "Tambah alamat" else "Ubah alamat", color = TKColor.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                TextFieldDark(label, { label = it }, placeholder = "Contoh: Rumah", label = "Label alamat")
                Spacer(Modifier.height(TKSpacing.Xs))
                TextFieldDark(fullAddress, { fullAddress = it }, placeholder = "Jalan dan nomor rumah", label = "Alamat lengkap")
                Spacer(Modifier.height(TKSpacing.Xs))
                TextButton(onClick = { useCurrentLocation() }) {
                    Text("Gunakan lokasi saya", color = TKColor.AccentText, fontSize = 12.sp)
                }
                Text(
                    "Titik lokasi: ${if (latText.isBlank() || lngText.isBlank()) "belum diambil" else "$latText, $lngText"}",
                    color = TKColor.Mist,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(4.dp))
                TextFieldDark(latText, { latText = it }, placeholder = "Contoh: -6.260000", label = "Lintang")
                Spacer(Modifier.height(TKSpacing.Xs))
                TextFieldDark(lngText, { lngText = it }, placeholder = "Contoh: 106.810000", label = "Bujur")
                error?.let { Text(it, color = TKColor.Red, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedLat = latText.toDoubleOrNull()
                val parsedLng = lngText.toDoubleOrNull()
                error = when {
                    label.isBlank() -> "Label wajib diisi"
                    fullAddress.isBlank() -> "Alamat wajib diisi"
                    parsedLat == null || parsedLng == null -> "Titik lokasi harus berupa angka"
                    parsedLat !in -90.0..90.0 || parsedLng !in -180.0..180.0 -> "Titik lokasi tidak valid"
                    parsedLat == 0.0 && parsedLng == 0.0 -> "Ambil lokasi atau isi titik lokasi"
                    else -> {
                        onSave(label, fullAddress, parsedLat, parsedLng)
                        null
                    }
                }
            }) { Text("Simpan", color = TKColor.AccentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = TKColor.Mist) } }
    )
}

@Composable
private fun ChangePasswordDialog(onDismiss: () -> Unit, onSubmit: (String, String) -> Unit) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        shape = TKShape.Sheet,
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                when {
                    oldPassword.isBlank() || newPassword.isBlank() -> error = "Isi semua kolom"
                    newPassword.length < 8 -> error = "Password baru minimal 8 karakter"
                    newPassword != confirm -> error = "Konfirmasi tidak cocok"
                    else -> onSubmit(oldPassword, newPassword)
                }
            }) { Text("Simpan", color = TKColor.AccentText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = TKColor.Mist) }
        },
        containerColor = TKColor.InkSoft,
        title = { Text("Ubah password", color = TKColor.White) },
        text = {
            Column {
                TextFieldDark(oldPassword, { oldPassword = it }, placeholder = "Password saat ini", label = "Password lama", visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(10.dp))
                TextFieldDark(newPassword, { newPassword = it }, placeholder = "Minimal 8 karakter", label = "Password baru", visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(10.dp))
                TextFieldDark(confirm, { confirm = it }, placeholder = "Ketik ulang password baru", label = "Konfirmasi password", visualTransformation = PasswordVisualTransformation())
                error?.let { Spacer(Modifier.height(TKSpacing.Xs)); Text(it, color = TKColor.Red, fontSize = 13.sp) }
            }
        }
    )
}

@Composable
private fun AddressDialog(
    addresses: List<AddressDto>,
    onDismiss: () -> Unit,
    onSetPrimary: (AddressDto) -> Unit,
    onDelete: (AddressDto) -> Unit,
    onAdd: () -> Unit,
    onEdit: (AddressDto) -> Unit
) {
    AlertDialog(
        shape = TKShape.Sheet,
        onDismissRequest = onDismiss,
        confirmButton = {
            Row(horizontalArrangement = Arrangement.Start) {
                TextButton(onClick = onAdd) { Text("Tambah", color = TKColor.AccentText) }
                TextButton(onClick = onDismiss) { Text("Tutup", color = TKColor.Mist) }
            }
        },
        containerColor = TKColor.InkSoft,
        title = { Text("Kelola alamat", color = TKColor.White) },
        text = {
            LazyColumn {
                items(addresses, key = { it.id }) { address ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = TKSpacing.Xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(address.label, color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                if (address.isPrimary) {
                                    Spacer(Modifier.width(TKSpacing.Xs))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(TKColor.Orange)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) { Text("UTAMA", color = TKColor.TextOnAccent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                                }
                            }
                            Text(address.fullAddress, color = TKColor.Mist, fontSize = 12.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onEdit(address) }) {
                            Icon(Icons.Filled.Edit, "Ubah alamat", tint = TKColor.Mist)
                        }
                        if (!address.isPrimary) {
                            IconButton(onClick = { onSetPrimary(address) }) {
                                Icon(Icons.Filled.CheckCircle, "Jadikan utama", tint = TKColor.TextAccent)
                            }
                        }
                        IconButton(onClick = { onDelete(address) }) {
                            Icon(Icons.Filled.Delete, "Hapus", tint = TKColor.Red)
                        }
                    }
                    HorizontalDivider(color = TKColor.InkLine.copy(alpha = 0.4f))
                }
                if (addresses.isEmpty()) {
                    item {
                        Text("Belum ada alamat tersimpan.", color = TKColor.Mist, fontSize = 13.sp)
                    }
                }
            }
        }
    )
}
