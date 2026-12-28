package com.mohamedbenzraidi.proconnect.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.ConversationDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.Avatar
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.ui.jobs.EmptyState

/** Onglet Messages : une ligne par personne, la discussion la plus récente en haut. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    viewModel: MessagesViewModel,
    onOpenChat: (userId: String, name: String) -> Unit,
    onOpenNetwork: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarOverDarkContent(overDark = false)
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text("Messages", style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        PullToRefreshBox(state.isRefreshing, viewModel::refresh, Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize()) {
                state.loadError?.let { item { ErrorBanner(it, Modifier.padding(24.dp)) } }
                if (state.conversations.isEmpty() && state.loadError == null) {
                    item {
                        EmptyState("Pas encore de message", "Écrivez à une personne depuis son profil : la discussion apparaîtra ici.") {
                            TextButton(onClick = onOpenNetwork) { Text("Trouver une personne") }
                        }
                    }
                }
                items(state.conversations, key = { it.userId }) { conversation ->
                    val name = "${conversation.firstName} ${conversation.lastName}"
                    ConversationRow(conversation, name, onClick = { onOpenChat(conversation.userId, name) })
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(conversation: ConversationDto, name: String, onClick: () -> Unit) {
    val unread = conversation.unreadCount > 0
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(conversation.userId, name)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                    conversationTime(conversation.lastMessageAt)?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 12.dp),
                            color = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        conversation.lastMessage.orEmpty().replace('\n', ' '),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (unread) FontWeight(600) else FontWeight(400)),
                        color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (unread) {
                        Badge(Modifier.padding(start = 12.dp), containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary) { Text(unreadLabel(conversation.unreadCount)) }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

fun unreadLabel(count: Long): String = if (count > 99) "99+" else "$count"
