package com.example.ishitr_t_mobile_android.ui.common

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme

@Composable
internal fun InvitationContactsButton(onGranted: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) onGranted()
    }
    TextButton(modifier = modifier, onClick = {
        val permission = Manifest.permission.READ_CONTACTS
        if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            denied = false
            onGranted()
        } else {
            launcher.launch(permission)
        }
    }) {
        Text("Показать доступных из контактов", color = AppTheme.colorScheme.primary)
    }
    if (denied) {
        Text("Нет доступа к контактам. Введите номер вручную.", style = AppTheme.typography.memberSubtitle)
    }
}
