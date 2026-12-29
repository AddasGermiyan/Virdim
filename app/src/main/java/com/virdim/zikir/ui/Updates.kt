package com.virdim.zikir.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.OutlinedTextField
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.update.Release
import com.virdim.zikir.update.UpdateException
import com.virdim.zikir.update.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UpdateState(
    val release: Release? = null,
    val busy: Boolean = false,
    val message: String? = null
)

class UpdateViewModel(private val updater: Updater) : ViewModel() {
    private val _state = MutableStateFlow(UpdateState())
    val state = _state.asStateFlow()

    var token: String
        get() = updater.token
        set(value) {
            updater.token = value
        }

    init {
        check(silent = true)
    }

    /** Sessiz denetimde yalnızca yeni sürüm varsa bir şey gösterilir. */
    fun check(silent: Boolean = false) = task(silent) {
        val release = updater.check()
        _state.value = UpdateState(
            release = release,
            message = if (release == null && !silent) "Uygulama güncel." else null
        )
    }

    fun install() {
        val release = _state.value.release ?: return
        task(silent = false) {
            updater.install(updater.download(release))
            _state.value = UpdateState()
        }
    }

    fun dismiss() {
        _state.value = UpdateState()
    }

    private fun task(silent: Boolean, block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true)
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val text = (e as? UpdateException)?.message ?: "Güncelleme tamamlanamadı."
                _state.value = UpdateState(message = if (silent) null else text)
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }
}

@Composable
fun UpdateDialogs(vm: UpdateViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val release = state.release
    if (release != null) {
        AlertDialog(
            onDismissRequest = { if (!state.busy) vm.dismiss() },
            title = { Text("Yeni sürüm: ${release.name}") },
            text = { Text(if (state.busy) "İndiriliyor…" else "Verileriniz korunarak güncellenir.") },
            confirmButton = {
                TextButton(enabled = !state.busy, onClick = vm::install) { Text("Güncelle") }
            },
            dismissButton = {
                TextButton(enabled = !state.busy, onClick = vm::dismiss) { Text("Sonra") }
            }
        )
    } else {
        state.message?.let { message ->
            AlertDialog(
                onDismissRequest = vm::dismiss,
                text = { Text(message) },
                confirmButton = { TextButton(onClick = vm::dismiss) { Text("Tamam") } }
            )
        }
    }
}

@Composable
fun TokenDialog(vm: UpdateViewModel, onDismiss: () -> Unit) {
    var token by remember { mutableStateOf(vm.token) }
    FormDialog(
        "GitHub anahtarı",
        canSave = true,
        onSave = {
            vm.token = token
            vm.check()
        },
        onDismiss = onDismiss
    ) {
        Text("Yalnızca depo gizliyse gerekir. Sadece okuma yetkili bir anahtar kullanın.")
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            singleLine = true,
            label = { Text("Anahtar") },
            visualTransformation = PasswordVisualTransformation()
        )
    }
}
