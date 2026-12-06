package io.github.unknownkade.notificationstorage.ui.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import java.text.DateFormat
import java.util.Date
import org.json.JSONException
import org.json.JSONObject

/**
 * An entry's stored fields and raw `Notification.extras` (spec section 8.3), in a bottom sheet
 * that slides up partway over the list and can be dragged up to full height. Text is
 * selectable so it can be copied, for researching per-app deep-link adapters.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(
    entry: NotificationEntity?,
    hasLiveIntent: Boolean,
    onDismiss: () -> Unit,
    onOpen: (NotificationEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
        ) {
            Text(
                entry?.let { it.appLabel.ifBlank { it.packageName } } ?: "Detail",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (entry != null) TextButton(onClick = { onOpen(entry) }) { Text("Open") }
        }
        HorizontalDivider()
        if (entry == null) {
            Text("This entry no longer exists.", modifier = Modifier.padding(16.dp))
            return@ModalBottomSheet
        }
        val prettyExtras = remember(entry.rawExtrasJson) { prettyJson(entry.rawExtrasJson) }
        SelectionContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Fields", style = MaterialTheme.typography.titleSmall)
                Text(
                    fieldsText(entry, hasLiveIntent),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
                if (entry.messagesJson != null) {
                    Text("Messages", style = MaterialTheme.typography.titleSmall)
                    Text(
                        prettyJson(entry.messagesJson),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Text("Raw extras", style = MaterialTheme.typography.titleSmall)
                Text(
                    prettyExtras,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    softWrap = false,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                )
            }
        }
    }
}

private fun fieldsText(entry: NotificationEntity, hasLiveIntent: Boolean): String = listOf(
    "id" to entry.id,
    "sbnKey" to entry.sbnKey,
    "packageName" to entry.packageName,
    "appLabel" to entry.appLabel,
    "postTime" to "${entry.postTime} (${DateFormat.getDateTimeInstance().format(Date(entry.postTime))})",
    "channelId" to entry.channelId,
    "category" to entry.category,
    "title" to entry.title,
    "text" to entry.text,
    "bigText" to entry.bigText,
    "subText" to entry.subText,
    "iconPath" to entry.iconPath,
    "contentHash" to entry.contentHash,
    "isRead" to entry.isRead,
    "isFavorite" to entry.isFavorite,
    "folderId" to entry.folderId,
    "extractedUrl" to entry.extractedUrl,
    "lastOpenStrategy" to entry.lastOpenStrategy,
    "livePendingIntent" to if (hasLiveIntent) "cached" else "not cached",
).joinToString("\n") { (name, value) -> "$name: $value" }

private fun prettyJson(json: String): String = try {
    JSONObject(json).toString(2)
} catch (e: JSONException) {
    try {
        org.json.JSONArray(json).toString(2)
    } catch (e: JSONException) {
        json
    }
}
