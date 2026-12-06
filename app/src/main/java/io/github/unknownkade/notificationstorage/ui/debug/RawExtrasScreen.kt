package io.github.unknownkade.notificationstorage.ui.debug

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import java.text.DateFormat
import java.util.Date
import org.json.JSONException
import org.json.JSONObject

/**
 * Debug view of one entry's stored fields and raw `Notification.extras` (spec section 8.3),
 * for researching per-app deep-link adapters. Text is selectable so it can be copied.
 */
@Composable
fun RawExtrasScreen(
    entry: NotificationEntity?,
    hasLiveIntent: Boolean,
    onBack: () -> Unit,
    onOpen: (NotificationEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            if (entry != null) TextButton(onClick = { onOpen(entry) }) { Text("Open") }
        }
        HorizontalDivider()
        if (entry == null) {
            Text("This entry no longer exists.", modifier = Modifier.padding(16.dp))
            return@Column
        }
        val prettyExtras = remember(entry.rawExtrasJson) { prettyJson(entry.rawExtrasJson) }
        SelectionContainer {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Fields", style = MaterialTheme.typography.titleMedium)
                Text(
                    fieldsText(entry, hasLiveIntent),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
                if (entry.messagesJson != null) {
                    Text("Messages", style = MaterialTheme.typography.titleMedium)
                    Text(
                        prettyJson(entry.messagesJson),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Text("Raw extras", style = MaterialTheme.typography.titleMedium)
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
