/*
 * UrbanChat extras.
 */

package io.element.android.libraries.urbanextras.ui

import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.urbanextras.storage.StorageCategory
import io.element.android.libraries.urbanextras.storage.StorageUsage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A row that shows how much space UrbanChat uses and opens the list of what takes it, each with a button to clear it. */
@Composable
fun StorageSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var categories by remember { mutableStateOf<List<StorageCategory>?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var toClear by remember { mutableStateOf<StorageCategory?>(null) }

    suspend fun refresh() {
        categories = withContext(Dispatchers.IO) { StorageUsage.scan(context) }
    }
    LaunchedEffect(Unit) { refresh() }

    val total = categories?.sumOf { it.bytes }
    ListItem(
        content = { Text(text = "Storage") },
        supportingContent = {
            Text(text = if (total == null) "Calculating…" else Formatter.formatFileSize(context, total) + " used by UrbanChat. Tap to clear parts of it.")
        },
        onClick = { showDialog = true },
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = "Storage", color = ElementTheme.colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val list = categories
                    if (list == null) {
                        Text(text = "Calculating…", color = ElementTheme.colors.textSecondary)
                    } else {
                        list.forEach { category ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = category.label, color = ElementTheme.colors.textPrimary)
                                    Text(
                                        text = Formatter.formatFileSize(context, category.bytes) +
                                            if (category.count > 0) " · ${category.count} files" else "",
                                        style = ElementTheme.typography.fontBodySmRegular,
                                        color = ElementTheme.colors.textSecondary,
                                    )
                                }
                                // The stickers are the person's own collection: they are removed one by one in the sticker tray.
                                if (category.kind != StorageCategory.Kind.Stickers && category.bytes > 0) {
                                    TextButton(onClick = { toClear = category }) { Text("Clear") }
                                }
                            }
                        }
                        Text(
                            text = "Photos and videos you received can be downloaded again by opening them. Photos and videos you sent stay in the chat on the server.",
                            style = ElementTheme.typography.fontBodySmRegular,
                            color = ElementTheme.colors.textSecondary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDialog = false }) { Text("Close") } },
        )
    }

    toClear?.let { category ->
        AlertDialog(
            onDismissRequest = { toClear = null },
            title = { Text(text = "Clear ${category.label.substringBefore(" (").lowercase()}?", color = ElementTheme.colors.textPrimary) },
            text = {
                Text(
                    text = "${Formatter.formatFileSize(context, category.bytes)} will be deleted from this phone. This cannot be undone.",
                    color = ElementTheme.colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    toClear = null
                    scope.launch {
                        val failed = withContext(Dispatchers.IO) { StorageUsage.clear(context, category.kind) }
                        if (failed > 0) Toast.makeText(context, "$failed files could not be removed", Toast.LENGTH_LONG).show()
                        refresh()
                    }
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { toClear = null }) { Text("Cancel") } },
        )
    }
}
