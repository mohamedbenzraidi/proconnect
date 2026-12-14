package com.mohamedbenzraidi.proconnect.ui.common

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Couleur des icônes de la barre d'état pour l'écran affiché : claires sur le bandeau vert,
 * sombres sur le fond papier (en thème clair). Chaque écran déclare le sien : pas de remise à zéro
 * en sortant, sinon l'écran qui part écraserait le réglage de celui qui arrive.
 */
@Composable
fun StatusBarOverDarkContent(overDark: Boolean) {
    val view = LocalView.current
    val dark = isSystemInDarkTheme()
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !overDark && !dark
    }
}
