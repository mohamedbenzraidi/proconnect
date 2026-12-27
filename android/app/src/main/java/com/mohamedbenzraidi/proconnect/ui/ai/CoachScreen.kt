package com.mohamedbenzraidi.proconnect.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.ui.messages.MessageInput

private val STARTERS = listOf(
    "Comment me présenter en deux minutes à un entretien ?",
    "Que mettre dans mon profil si je n'ai pas encore d'expérience ?",
    "Comment relancer un recruteur qui ne répond pas ?",
)

/** Discussion avec le coach. Elle reste en mémoire jusqu'à la fermeture de l'app ou la déconnexion. */
@Composable
fun CoachScreen(viewModel: AiViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    StatusBarOverDarkContent(overDark = false)
    val coach = viewModel.uiState.collectAsState().value.coach
    val listState = rememberLazyListState()
    // La nouvelle question se place en haut de l'écran : sa réponse, souvent longue, se lit depuis le début.
    LaunchedEffect(coach.pending, coach.exchanges.size) {
        val last = coach.exchanges.size - if (coach.pending == null) 1 else 0
        if (last >= 0) listState.animateScrollToItem(last)
    }

    Column(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
    ) {
        Row(Modifier.statusBarsPadding().padding(start = 8.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour") }
            Text("Coach carrière", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SelectionContainer(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 16.dp)) {
                if (coach.exchanges.isEmpty() && coach.pending == null) {
                    item { Introduction(onPick = viewModel::ask) }
                }
                itemsIndexed(coach.exchanges) { _, exchange ->
                    Column {
                        Question(exchange.question)
                        Text(formatAnswer(exchange.reply), style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp))
                    }
                }
                coach.pending?.let { question ->
                    item {
                        Column {
                            Question(question)
                            AiWaiting("Le coach prépare sa réponse. Cela peut prendre une minute.",
                                Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
                        }
                    }
                }
            }
        }
        MessageInput(coach.draft, "Votre question", isSending = coach.pending != null, error = coach.error,
            onType = viewModel::type, onSend = { viewModel.ask() })
    }
}

@Composable
private fun Introduction(onPick: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp)) {
        Text("Entretien, candidature, premier poste : posez votre question.", style = MaterialTheme.typography.bodyLarge)
        Text("Les réponses viennent de Gemini, de Google, et peuvent contenir des erreurs. N'écrivez rien de confidentiel.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
        STARTERS.forEach { question ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(question, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().clickable { onPick(question) }.padding(vertical = 14.dp))
        }
    }
}

@Composable
private fun Question(text: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.CenterEnd) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.widthIn(max = 300.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}
