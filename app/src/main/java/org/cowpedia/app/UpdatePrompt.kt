package org.cowpedia.app

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider

@Composable
fun UpdatePrompt() {
    val c = LocalContext.current
    val prefs = remember(c) { ReleaseUpdates.prefs(c) }
    var code by remember { mutableIntStateOf(prefs.getInt(ReleaseUpdates.ready, 0)) }
    var dismissed by rememberSaveable { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == ReleaseUpdates.ready) code = p.getInt(key, 0)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        code = prefs.getInt(ReleaseUpdates.ready, 0)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    fun install() {
        val file = ReleaseUpdates.apk(c, code)
        if (!ReleaseUpdates.trusted(c, file, code)) {
            prefs.edit().remove(ReleaseUpdates.ready).remove("checkedAt").apply()
            ReleaseUpdates.schedule(c)
            return
        }
        val uri = FileProvider.getUriForFile(c, c.packageName + ".updates", file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { c.startActivity(intent) } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(c, R.string.update_unavailable, Toast.LENGTH_LONG).show()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Build.VERSION.SDK_INT >= 26 && c.packageManager.canRequestPackageInstalls() && code > 0) install()
    }
    @Suppress("DEPRECATION")
    val installed = remember(c) { androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(
        c.packageManager.getPackageInfo(c.packageName, 0)) }
    if (code > installed && code != dismissed) AlertDialog(
        onDismissRequest = { dismissed = code },
        title = { Text(stringResource(R.string.update_ready)) },
        text = { Text(stringResource(R.string.update_details, code)) },
        confirmButton = { TextButton(onClick = {
            if (Build.VERSION.SDK_INT >= 26 && !c.packageManager.canRequestPackageInstalls()) {
                try { permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.packageName))) }
                catch (_: android.content.ActivityNotFoundException) {
                    Toast.makeText(c, R.string.update_unavailable, Toast.LENGTH_LONG).show()
                }
            } else install()
        }) { Text(stringResource(R.string.update_install)) } },
        dismissButton = { TextButton({ dismissed = code }) { Text(stringResource(R.string.update_later)) } }
    )
}
