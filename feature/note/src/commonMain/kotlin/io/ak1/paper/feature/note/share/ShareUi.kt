@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.note.share

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_share
import io.ak1.paper.domain.collab.CollabBackend
import io.ak1.paper.domain.collab.Collaborator
import io.ak1.paper.domain.share.PublicLink
import io.ak1.paper.domain.share.ShareBackend
import io.ak1.paper.domain.share.ShareLink
import io.ak1.paper.domain.share.ShareRole
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The editor's Share entry point. Renders nothing unless a real [ShareBackend]
 * is bound (open-source ships the no-op, so this stays invisible). Drop into the
 * editor's top-bar actions.
 */
@Composable
fun ShareAffordance(noteId: String) {
    val shareBackend = koinInject<ShareBackend>()
    val available by shareBackend.available.collectAsState()
    if (!available) return

    var showSheet by remember { mutableStateOf(false) }
    PaperIconButton(icon = Res.drawable.ic_share, contentDescription = "Share") { showSheet = true }
    if (showSheet) ShareSheet(noteId, shareBackend) { showSheet = false }
}

@Composable
private fun ShareSheet(noteId: String, backend: ShareBackend, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var role by remember { mutableStateOf(ShareRole.VIEWER) }
    var link by remember { mutableStateOf<ShareLink?>(null) }
    var publicLink by remember { mutableStateOf<PublicLink?>(null) }
    LaunchedEffect(noteId) { publicLink = backend.publicLink(noteId) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Share note", style = MaterialTheme.typography.titleLarge)
            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RolePill("Can view", role == ShareRole.VIEWER) { role = ShareRole.VIEWER }
                RolePill("Can edit", role == ShareRole.EDITOR) { role = ShareRole.EDITOR }
            }
            Text(
                text = link?.url ?: "Create a link to share this note.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Action("Create link") { scope.launch { link = backend.share(noteId, role) } }
                link?.let { l -> Action("Copy") { clipboard.setText(AnnotatedString(l.url)) } }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 18.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Text("Publish to web", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Anyone with the link can read this note in a browser — no account or app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            val published = publicLink?.published == true
            if (published) {
                Text(
                    text = publicLink!!.url,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (published) {
                    Action("Copy") { clipboard.setText(AnnotatedString(publicLink!!.url)) }
                    Action("Unpublish") {
                        scope.launch { backend.unpublish(noteId); publicLink = null }
                    }
                } else {
                    Action("Publish") { scope.launch { publicLink = backend.publish(noteId) } }
                }
            }
        }
    }
}

@Composable
private fun RolePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun Action(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

/**
 * Live-collaborator avatars for [noteId]. Nothing is shown unless a real
 * [CollabBackend] returns a session (always null in open-source).
 */
@Composable
fun CollaboratorPresence(noteId: String) {
    val collab = koinInject<CollabBackend>()
    val session = remember(noteId, collab) { collab.session(noteId) } ?: return
    val people by session.collaborators.collectAsState()
    Row {
        people.take(4).forEachIndexed { index, person ->
            Box(Modifier.offset(x = (index * -8).dp)) { Avatar(person) }
        }
    }
}

@Composable
private fun Avatar(person: Collaborator) {
    val hue = ((person.colorSeed % 360) + 360) % 360
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color.hsl(hue.toFloat(), 0.5f, 0.55f))
            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = person.name.firstOrNull()?.uppercase() ?: "?",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}
