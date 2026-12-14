package com.mohamedbenzraidi.proconnect.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.ui.theme.Zellige
import com.mohamedbenzraidi.proconnect.ui.theme.ZelligePattern

/** Bandeau vert des écrans de connexion : nom de l'app, phrase d'accroche, retour éventuel. */
@Composable
fun AuthHeader(
    tagline: String?,
    height: Dp,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    StatusBarOverDarkContent(overDark = true)
    Box(modifier.fillMaxWidth().background(Zellige)) {
        ZelligePattern(Modifier.matchParentSize())
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(height)) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour", tint = Color.White)
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 24.dp, vertical = 24.dp)) {
            Text("proconnect", style = MaterialTheme.typography.displaySmall, color = Color.White)
            if (tagline != null) {
                Text(
                    tagline,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        }
    }
}
