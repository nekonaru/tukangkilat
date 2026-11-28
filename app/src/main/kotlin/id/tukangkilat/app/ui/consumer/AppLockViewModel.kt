package id.tukangkilat.app.ui.consumer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.tukangkilat.app.data.api.ApiService
import id.tukangkilat.shared.AppLockDto
import id.tukangkilat.shared.VerifyPinRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppLockViewModel @Inject constructor(private val api: ApiService) : ViewModel() {
    private val _state = MutableStateFlow<AppLockDto?>(null)
    val state: StateFlow<AppLockDto?> = _state.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()
    private val _checkFailed = MutableStateFlow(false)
    val checkFailed: StateFlow<Boolean> = _checkFailed.asStateFlow()

    fun check() = viewModelScope.launch {
        try {
            _state.value = api.appLock()
            _checkFailed.value = false
        } catch (_: Exception) {
            _state.value = null
            _checkFailed.value = true
        }
    }

    fun verify(pin: String) = viewModelScope.launch {
        try {
            val result = api.verifyPin(VerifyPinRequest(pin))
            if (result["valid"] == true) _unlocked.value = true
            else _error.value = "PIN tidak benar"
        } catch (e: Exception) {
            _error.value = e.message ?: "Gagal memverifikasi PIN"
        }
    }

    fun reset() {
        _state.value = null
        _unlocked.value = false
        _checkFailed.value = false
        _error.value = null
    }

    fun clearError() { _error.value = null }
}
