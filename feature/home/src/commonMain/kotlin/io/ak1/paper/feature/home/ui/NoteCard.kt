package io.ak1.paper.feature.home.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.rememberAsyncImagePainter
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_check
import io.ak1.paper.core.ui.generated.resources.ic_refresh
import io.ak1.paper.core.ui.timeAgo
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import org.jetbrains.compose.resources.painterResource

private data class CardModel(
    val title: String,
    val meta: String,
    val checklist: List<Pair<Boolean, String>>,
    val imageUri: String?,
    val bodyPreview: String,
)

private val checkLine = Regex("""^\s*\[([ xX])]\s*(.*)$""")

private fun stripMarkers(line: String): String =
    line.trim().trimStart('#', '>', '-', '*', ' ')
        .replace(checkLine) { it.groupValues[2] }
        .removePrefix("1.").trim()

private fun NoteWithDoodleAndImage.toCardModel(): CardModel {
    val lines = note.description.lines()
    val title = lines.firstOrNull { it.isNotBlank() }?.let(::stripMarkers)?.ifBlank { "Untitled" } ?: "Untitled"
    val checklist = lines.mapNotNull { line ->
        checkLine.find(line)?.let { m -> (m.groupValues[1].lowercase() == "x") to m.groupValues[2].trim() }
    }.filter { it.second.isNotBlank() }.take(4)
    val imageUri = imageList.firstOrNull()?.uri?.takeIf { it.isNotBlank() }
    val bodyPreview = lines.drop(1)
        .filter { it.isNotBlank() && checkLine.find(it) == null }
        .joinToString(" ") { stripMarkers(it) }
        .take(140)
    return CardModel(title, note.updatedOn.timeAgo(), checklist, imageUri, bodyPreview)
}

/**
 * A single note tile. Variant is chosen from the note's own data (no extra
 * state): an image attachment → image card; `[ ]`/`[x]` lines → checklist card;
 * otherwise a text card. Fill colour comes from [colors] (picked by index by the
 * grid). Press gives a spring scale; the whole tile opens the note.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteWithDoodleAndImage,
    colors: CardColors,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    pendingSyncNoteIds: Set<String>? = null,
    modifier: Modifier = Modifier,
) {
    val model = remember(note) { note.toCardModel() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) HomeTokens.PressScale else 1f)

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(HomeTokens.CardCorner))
            .background(colors.container)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(14.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Grabber(colors.controlTint)
            Spacer(Modifier.height(10.dp))
            Text(
                text = model.title,
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = colors.onContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (model.meta.isNotBlank()) {
                Text(
                    text = model.meta,
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = colors.onContainer.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            when {
                model.imageUri != null -> ImageBody(model.imageUri, colors)
                model.checklist.isNotEmpty() -> ChecklistBody(model.checklist, colors)
                else -> TextBody(model.bodyPreview, colors)
            }
        }
        if (pendingSyncNoteIds != null) {
            val synced = note.note.noteId !in pendingSyncNoteIds
            Icon(
                painter = painterResource(if (synced) Res.drawable.ic_check else Res.drawable.ic_refresh),
                contentDescription = if (synced) "Synced" else "Waiting to sync",
                tint = colors.onContainer.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.TopEnd).size(15.dp),
            )
        }
    }
}

@Composable
private fun Grabber(tint: androidx.compose.ui.graphics.Color) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .width(26.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.5f)),
        )
    }
}

@Composable
private fun ChecklistBody(items: List<Pair<Boolean, String>>, colors: CardColors) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (checked, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    // Frosted-light pill so the dark label + checkbox stay high
                    // contrast on any card colour. Alpha is high enough to read as
                    // a distinct lighter chip on the softer pastel fills too.
                    .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (checked) colors.onContainer else androidx.compose.ui.graphics.Color.Transparent)
                        .border(1.5.dp, colors.onContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Text("✓", color = colors.container, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = colors.onContainer.copy(alpha = if (checked) 0.55f else 1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                )
            }
        }
    }
}

@Composable
private fun ImageBody(uri: String, colors: CardColors) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(18.dp))
            .wavyPattern(colors.onContainer.copy(alpha = 0.12f)),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Image(
            painter = rememberAsyncImagePainter(model = uri),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(18.dp)),
        )
    }
}

@Composable
private fun TextBody(preview: String, colors: CardColors) {
    Text(
        text = preview.ifBlank { " " },
        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        color = colors.onContainer.copy(alpha = 0.78f),
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.heightIn(min = 1.dp),
    )
}
