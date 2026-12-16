package id.tukangkilat.app.ui.auth

import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.app.data.repository.AuthRepository
import id.tukangkilat.app.ui.components.ScreenHeader
import id.tukangkilat.app.ui.components.TKPrimaryButton
import id.tukangkilat.app.ui.components.TextFieldDark
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.util.cleanApiError
import id.tukangkilat.shared.RegisterTechnicianRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import javax.inject.Inject

data class RegisterTechUiState(
    val fullName: String = "",
    val username: String = "",
    val phone: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val serviceRadiusKm: Int = 10,
    val skills: Set<String> = emptySet(),
    val ktpPhotoUrl: String? = null,
    val ktpLocalUri: Uri? = null,
    val selfiePhotoUrl: String? = null,
    val selfieLocalUri: Uri? = null,
    val uploadingKtp: Boolean = false,
    val uploadingSelfie: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val done: Boolean = false
)

@HiltViewModel
class RegisterTechnicianViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val api: ApiService
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterTechUiState())
    val state: StateFlow<RegisterTechUiState> = _state.asStateFlow()

    fun onChange(block: RegisterTechUiState.() -> RegisterTechUiState) {
        _state.value = _state.value.block().copy(error = null)
    }

    fun toggleSkill(skill: String) {
        val s = _state.value
        val newSkills = if (skill in s.skills) s.skills - skill else s.skills + skill
        _state.value = s.copy(skills = newSkills, error = null)
    }

    fun uploadPhoto(context: android.content.Context, uri: Uri, which: String) {
        viewModelScope.launch {
            try {
                if (which == "ktp") _state.value = _state.value.copy(uploadingKtp = true, ktpLocalUri = uri, error = null)
                else _state.value = _state.value.copy(uploadingSelfie = true, selfieLocalUri = uri, error = null)

                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Berkas tidak bisa dibaca")
                }
                if (bytes.size > 5 * 1024 * 1024) throw IllegalStateException("Ukuran foto maksimal 5 MB")
                val body = MultipartBody.Part.createFormData(
                    "file",
                    if (which == "ktp") "ktp.jpg" else "selfie.jpg",
                    bytes.toRequestBody("image/jpeg".toMediaType())
                )
                val res = api.uploadRegistrationPhoto(body)
                val url = res["url"] ?: throw IllegalStateException("Respon unggahan tidak valid")
                if (which == "ktp") _state.value = _state.value.copy(uploadingKtp = false, ktpPhotoUrl = url)
                else _state.value = _state.value.copy(uploadingSelfie = false, selfiePhotoUrl = url)
            } catch (e: Exception) {
                // Drop the failed preview so it never looks like an uploaded photo.
                _state.value = _state.value.copy(
                    uploadingKtp = if (which == "ktp") false else _state.value.uploadingKtp,
                    uploadingSelfie = if (which == "selfie") false else _state.value.uploadingSelfie,
                    ktpLocalUri = if (which == "ktp") null else _state.value.ktpLocalUri,
                    selfieLocalUri = if (which == "selfie") null else _state.value.selfieLocalUri,
                    error = e.cleanApiError()
                )
            }
        }
    }

    fun clearPhoto(which: String) {
        _state.value = if (which == "ktp") _state.value.copy(ktpPhotoUrl = null, ktpLocalUri = null)
        else _state.value.copy(selfiePhotoUrl = null, selfieLocalUri = null)
    }

    fun submit() {
        val s = _state.value
        when {
            s.fullName.isBlank() || s.username.isBlank() || s.phone.isBlank() ->
                _state.value = s.copy(error = "Nama, username, dan nomor HP wajib diisi")
            s.skills.isEmpty() ->
                _state.value = s.copy(error = "Pilih minimal satu keahlian")
            s.ktpPhotoUrl == null || s.selfiePhotoUrl == null ->
                _state.value = s.copy(error = "Foto KTP dan selfie wajib diunggah")
            s.password.length < 8 ->
                _state.value = s.copy(error = "Password minimal 8 karakter")
            s.password != s.confirmPassword ->
                _state.value = s.copy(error = "Konfirmasi password tidak cocok")
            else -> {
                _state.value = s.copy(isLoading = true, error = null)
                viewModelScope.launch {
                    val result = authRepository.registerTechnician(
                        RegisterTechnicianRequest(
                            fullName = s.fullName.trim(),
                            username = s.username.trim(),
                            password = s.password,
                            phone = s.phone.trim(),
                            skills = s.skills.toList(),
                            serviceRadiusKm = s.serviceRadiusKm,
                            ktpPhotoUrl = s.ktpPhotoUrl!!,
                            selfiePhotoUrl = s.selfiePhotoUrl!!
                        )
                    )
                    result.onSuccess {
                        _state.value = RegisterTechUiState(done = true)
                    }.onFailure { e ->
                        _state.value = _state.value.copy(isLoading = false, error = e.cleanApiError())
                    }
                }
            }
        }
    }
}

private val SKILLS = listOf("LISTRIK" to "Listrik", "PIPA" to "Pipa", "AC" to "Servis AC")

@Composable
fun RegisterTechnicianScreen(
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: RegisterTechnicianViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.done) {
        if (state.done) onDone()
    }

    val ktpPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.uploadPhoto(context, it, "ktp") } }
    val selfiePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.uploadPhoto(context, it, "selfie") } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(TKColor.Ink)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader("Daftar jadi tukang", onBack = onBack)
        Column(modifier = Modifier.padding(horizontal = TKSpacing.Sm, vertical = TKSpacing.Xs)) {
            Text(
                "Isi data diri. Akun kamu diaktifkan setelah diverifikasi admin.",
                color = TKColor.Mist,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(TKSpacing.Md))
            TextFieldDark(state.fullName, { v -> viewModel.onChange { copy(fullName = v) } }, placeholder = "Sesuai KTP", label = "Nama lengkap")
            Spacer(Modifier.height(TKSpacing.Sm))
            TextFieldDark(state.username, { v -> viewModel.onChange { copy(username = v) } }, placeholder = "Contoh: budi", label = "Username")
            Spacer(Modifier.height(TKSpacing.Sm))
            TextFieldDark(state.phone, { v -> viewModel.onChange { copy(phone = v) } }, placeholder = "08xxxxxxxxxx", label = "Nomor HP")
            Spacer(Modifier.height(TKSpacing.Sm))
            var passwordVisible by remember { mutableStateOf(false) }
            Box {
                TextFieldDark(
                    state.password,
                    { v -> viewModel.onChange { copy(password = v) } },
                    placeholder = "Minimal 8 karakter", label = "Password",
                    visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None
                        else androidx.compose.ui.text.input.PasswordVisualTransformation()
                )
                IconButton(
                    onClick = { passwordVisible = !passwordVisible },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp)
                ) {
                    Icon(
                        if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        if (passwordVisible) "Sembunyikan password" else "Tampilkan password",
                        tint = TKColor.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(TKSpacing.Sm))
            var confirmVisible by remember { mutableStateOf(false) }
            Box {
                TextFieldDark(
                    state.confirmPassword,
                    { v -> viewModel.onChange { copy(confirmPassword = v) } },
                    placeholder = "Ketik ulang password", label = "Konfirmasi password",
                    visualTransformation = if (confirmVisible) androidx.compose.ui.text.input.VisualTransformation.None
                        else androidx.compose.ui.text.input.PasswordVisualTransformation()
                )
                IconButton(
                    onClick = { confirmVisible = !confirmVisible },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp)
                ) {
                    Icon(
                        if (confirmVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        if (confirmVisible) "Sembunyikan password" else "Tampilkan password",
                        tint = TKColor.TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(TKSpacing.Md))
            Text("Keahlian", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(TKSpacing.Xs))
            SKILLS.forEach { (key, label) ->
                val checked = key in state.skills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(TKShape.Media)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Media)
                        .background(if (checked) TKColor.OrangeSoft else TKColor.InkSoft)
                        .clickable { viewModel.toggleSkill(key) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (checked) TKColor.Orange else TKColor.InkLine),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) Icon(Icons.Filled.Check, "Centang", tint = TKColor.TextOnAccent, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(label, color = TKColor.White, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(TKSpacing.Xs))
            }

            Spacer(Modifier.height(TKSpacing.Xs))
            Text("Radius layanan (km): ${state.serviceRadiusKm}", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Slider(
                value = state.serviceRadiusKm.toFloat(),
                onValueChange = { v -> viewModel.onChange { copy(serviceRadiusKm = v.toInt()) } },
                valueRange = 1f..50f,
                steps = 48,
                colors = SliderDefaults.colors(thumbColor = TKColor.AccentText, activeTrackColor = TKColor.AccentText, inactiveTrackColor = TKColor.InkLine)
            )

            Spacer(Modifier.height(TKSpacing.Xs))
            Text("Foto KTP", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(TKSpacing.Xs))
            PhotoUploadBox(
                onClick = { ktpPicker.launch("image/*") },
                onClear = { viewModel.clearPhoto("ktp") },
                uploading = state.uploadingKtp,
                done = state.ktpPhotoUrl != null,
                preview = state.ktpLocalUri,
                label = "Unggah foto KTP"
            )
            Spacer(Modifier.height(TKSpacing.Sm))
            Text("Selfie", color = TKColor.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(TKSpacing.Xs))
            PhotoUploadBox(
                onClick = { selfiePicker.launch("image/*") },
                onClear = { viewModel.clearPhoto("selfie") },
                uploading = state.uploadingSelfie,
                done = state.selfiePhotoUrl != null,
                preview = state.selfieLocalUri,
                label = "Unggah selfie"
            )

            if (state.error != null) {
                Spacer(Modifier.height(TKSpacing.Sm))
                Text(state.error!!, color = TKColor.Red, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(TKSpacing.Md))
            if (state.isLoading) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TKColor.AccentText)
                }
            } else {
                TKPrimaryButton("Kirim pendaftaran", onClick = viewModel::submit, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PhotoUploadBox(
    onClick: () -> Unit,
    onClear: () -> Unit,
    uploading: Boolean,
    done: Boolean,
    preview: Uri?,
    label: String
) {
    var zoom by remember { mutableStateOf(false) }
    if (zoom && preview != null) {
        AlertDialog(
        shape = TKShape.Sheet,
            onDismissRequest = { zoom = false },
            confirmButton = { TextButton(onClick = { zoom = false }) { Text("Tutup") } },
            text = {
                AsyncImage(
                    model = preview,
                    contentDescription = "Pratinjau foto",
                    modifier = Modifier.fillMaxWidth().height(320.dp).clip(TKShape.Media)
                )
            }
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (done) TKColor.GreenSoft else TKColor.InkSoft)
            .clickable(enabled = !uploading) {
                if (preview != null) zoom = true else onClick()
            }
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            uploading -> {
                CircularProgressIndicator(color = TKColor.AccentText, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(TKSpacing.Xs))
                Text("Mengunggah...", color = TKColor.Mist, fontSize = 12.sp)
            }
            preview != null || done -> {
                if (preview != null) {
                    AsyncImage(
                        model = preview,
                        contentDescription = "Pratinjau $label",
                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(TKShape.Media)
                    )
                } else {
                    // Uploaded earlier but the local preview is gone (for example after a restart).
                    Icon(Icons.Filled.CheckCircle, "Terunggah", tint = TKColor.GreenDeep, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.height(TKSpacing.Xs))
                Text(
                    if (done) "Foto terunggah · ketuk untuk memperbesar" else "Ketuk untuk memperbesar",
                    color = if (done) TKColor.GreenDeep else TKColor.Mist,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(TKSpacing.Xs))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onClick) {
                        Text(if (done) "Ganti foto" else "Pilih ulang", color = TKColor.TextAccent)
                    }
                    if (done) {
                        TextButton(onClick = onClear) { Text("Hapus", color = TKColor.Red) }
                    }
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CameraAlt, "Ambil foto", tint = TKColor.TextAccent)
                    Spacer(Modifier.width(TKSpacing.Xs))
                    Text(label, color = TKColor.White, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
