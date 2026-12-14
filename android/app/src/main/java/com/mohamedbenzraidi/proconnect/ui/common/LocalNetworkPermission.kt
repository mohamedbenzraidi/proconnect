package com.mohamedbenzraidi.proconnect.ui.common

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.mohamedbenzraidi.proconnect.BuildConfig

/**
 * Debug uniquement. Depuis Android 17, une app qui cible l'API 37 ne peut joindre le réseau local
 * (10.0.2.2 depuis l'émulateur, IP du PC depuis un téléphone) qu'avec la permission ACCESS_LOCAL_NETWORK.
 * La version release parle à un backend public et n'en a pas besoin (permission déclarée dans src/debug).
 */
@Composable
fun RequestLocalNetworkPermissionInDebug() {
    if (!BuildConfig.DEBUG || Build.VERSION.SDK_INT < 37) return

    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(permission)
        }
    }
}
