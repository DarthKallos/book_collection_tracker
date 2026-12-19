package com.example.shelfie.update

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shelfie.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Lives as long as the activity, so the check runs once each time the app
 * is opened, not again on every screen rotation.
 */
class UpdateViewModel : ViewModel() {
    private val _update = MutableStateFlow<UpdateInfo?>(null)
    val update: StateFlow<UpdateInfo?> = _update

    init {
        viewModelScope.launch { _update.value = UpdateChecker.check() }
    }

    fun dismiss() { _update.value = null }

    /** Manual check from Settings. Returns true if a newer version was found (the dialog then shows). */
    suspend fun checkNow(): Boolean {
        val found = UpdateChecker.check()
        _update.value = found
        return found != null
    }
}

@Composable
fun UpdatePrompt(vm: UpdateViewModel) {
    val info by vm.update.collectAsState()
    val update = info ?: return
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = vm::dismiss,
        title = { Text("Update available") },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text("Version ${update.version} is out. You have ${BuildConfig.VERSION_NAME}.")
                if (update.notes.isNotBlank()) {
                    Text(
                        update.notes,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(min = 0.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.dismiss()
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)))
                }
            }) { Text("Download") }
        },
        dismissButton = { TextButton(onClick = vm::dismiss) { Text("Later") } },
    )
}
