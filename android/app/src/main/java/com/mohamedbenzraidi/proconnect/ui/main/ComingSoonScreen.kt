package com.mohamedbenzraidi.proconnect.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent

/** Onglet pas encore construit : dit ce qu'on y trouvera, sans rien simuler. */
@Composable
fun ComingSoonScreen(title: String, description: String, icon: ImageVector, modifier: Modifier = Modifier) {
    StatusBarOverDarkContent(overDark = false)
    Column(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 40.dp).size(40.dp))
        Text(description, style = MaterialTheme.typography.bodyLarge)
        Text("Cette partie arrive dans une prochaine version de l'app.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
