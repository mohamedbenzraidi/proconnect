package com.mohamedbenzraidi.proconnect.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.MessageDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.Avatar
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent

/** Discussion avec une personne. */
@Composable
fun ChatScreen(
    viewModel: MessagesViewModel,
    peerId: String,
    peerName: String,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarOverDarkContent(overDark = false)
    val state by viewModel.uiState.collectAsState()
    val thread = state.threads[peerId] ?: ChatThread(isLoading = true)
    DisposableEffect(peerId) {
        viewModel.open(peerId)
        onDispose { viewModel.close(peerId) }
    }

    Column(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
    ) {
        Row(Modifier.statusBarsPadding().fillMaxWidth().padding(start = 8.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour") }
            Row(Modifier.weight(1f).clickable(onClickLabel = "Voir le profil", onClick = onOpenProfile),
                verticalAlignment = Alignment.CenterVertically) {
                Avatar(peerId, peerName)
                Text(peerName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                thread.messages.isNotEmpty() -> MessageList(thread.messages, state.userId)
                thread.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                thread.loadError != null -> Column(Modifier.padding(24.dp)) {
                    ErrorBanner(thread.loadError)
                    TextButton(onClick = { viewModel.open(peerId) }) { Text("Réessayer") }
                }
                else -> Text("Présentez-vous et dites pourquoi vous écrivez.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            }
        }
        MessageInput(
            thread.draft, "Votre message", isSending = thread.isSending,
            error = thread.sendError?.let { "Message non envoyé. $it" },
            onType = { viewModel.type(peerId, it) }, onSend = { viewModel.send(peerId) },
        )
    }
}

@Composable
private fun MessageList(messages: List<MessageDto>, userId: String) {
    val listState = rememberLazyListState()
    val newestFirst = messages.asReversed()
    // Un nouveau message ramène en bas si on y était déjà, ou si on vient de l'écrire.
    LaunchedEffect(newestFirst.first().id) {
        if (listState.firstVisibleItemIndex <= 2 || newestFirst.first().senderId == userId) listState.animateScrollToItem(0)
    }

    SelectionContainer {
        LazyColumn(Modifier.fillMaxSize(), state = listState, reverseLayout = true, contentPadding = PaddingValues(16.dp)) {
            itemsIndexed(newestFirst, key = { _, message -> message.id }) { index, message ->
                val older = newestFirst.getOrNull(index + 1)
                val newer = newestFirst.getOrNull(index - 1)
                val day = localTime(message.createdAt)?.toLocalDate()
                val startsDay = day != null && day != localTime(older?.createdAt)?.toLocalDate()
                // L'heure n'apparaît qu'une fois par groupe de messages de la même minute.
                val endsGroup = newer == null || newer.senderId != message.senderId ||
                    hourLabel(newer.createdAt) != hourLabel(message.createdAt)
                Column(Modifier.fillMaxWidth().padding(bottom = if (endsGroup) 12.dp else 3.dp)) {
                    if (startsDay) {
                        Text(dayLabel(day), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp))
                    }
                    Bubble(message, isMine = message.senderId == userId, showTime = endsGroup)
                }
            }
        }
    }
}

@Composable
private fun Bubble(message: MessageDto, isMine: Boolean, showTime: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Text(message.content, style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        if (showTime) {
            Text(hourLabel(message.createdAt), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
        }
    }
}

@Composable
internal fun MessageInput(
    draft: String,
    placeholder: String,
    isSending: Boolean,
    error: String?,
    onType: (String) -> Unit,
    onSend: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onType,
                    placeholder = { Text(placeholder) },
                    maxLines = 5,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f),
                )
                FilledIconButton(onClick = onSend, enabled = draft.isNotBlank() && !isSending,
                    shape = MaterialTheme.shapes.medium, modifier = Modifier.size(56.dp)) {
                    if (isSending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Envoyer")
                }
            }
        }
    }
}
