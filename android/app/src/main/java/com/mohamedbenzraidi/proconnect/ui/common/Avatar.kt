package com.mohamedbenzraidi.proconnect.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mohamedbenzraidi.proconnect.BuildConfig

/** Change quand l'utilisateur modifie sa photo : l'adresse des images aussi, donc l'ancienne n'est plus affichée. */
private var photoVersion by mutableIntStateOf(0)

fun refreshPhotos() {
    photoVersion++
}

/** Photo d'un membre par-dessus ses initiales : sans photo ou sans réseau, les initiales restent visibles. */
@Composable
fun Avatar(userId: String, name: String, modifier: Modifier = Modifier, size: Dp = 42.dp) {
    val initials = name.split(' ').filter { it.isNotBlank() }.let { parts ->
        listOfNotNull(parts.firstOrNull(), parts.drop(1).lastOrNull()).joinToString("") { it.take(1).uppercase() }
    }
    Box(
        modifier.size(size).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = if (size > 60.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall)
        AsyncImage(
            model = "${BuildConfig.API_BASE_URL}avatars/$userId?v=$photoVersion",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
