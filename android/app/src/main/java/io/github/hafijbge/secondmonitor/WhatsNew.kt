package io.github.hafijbge.secondmonitor

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray

private class Release(val version: String, val date: String, val changes: List<Pair<String, String>>)

/**
 * "What's new": the last four releases from assets/changelog.json. It opens once after an update and any
 * time from Settings. The newest release's changes carry a red NEW tag for three days.
 */
object WhatsNew {
    private const val SHOWN = 4
    private const val NEW_FOR = 3 * 24 * 3600_000L

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("whats_new", Context.MODE_PRIVATE)

    /** True once for every version. */
    fun due(context: Context): Boolean {
        val version = appVersion(context)
        if (prefs(context).getString("seen", "") == version) return false
        prefs(context).edit().putString("seen", version).putLong("seen_at", System.currentTimeMillis()).apply()
        return true
    }

    fun tagged(context: Context): Boolean = System.currentTimeMillis() - prefs(context).getLong("seen_at", 0) in 0 until NEW_FOR

    private fun releases(context: Context): List<Release> = runCatching {
        val all = JSONArray(context.assets.open("changelog.json").bufferedReader().use { it.readText() })
        List(minOf(all.length(), SHOWN)) { i ->
            val r = all.getJSONObject(i)
            val changes = r.getJSONArray("changes")
            Release(r.getString("version"), r.getString("date"), List(changes.length()) { n ->
                changes.getJSONArray(n).let { it.getString(0) to it.getString(1) }
            })
        }
    }.getOrDefault(emptyList())

    @Composable
    fun Sheet(onClose: () -> Unit) {
        val context = LocalContext.current
        val list = remember { releases(context) }
        val tags = remember { tagged(context) }
        AlertDialog(
            onDismissRequest = onClose,
            confirmButton = { Button(onClick = onClose) { Text("Got it") } },
            title = { Text("What's new") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    list.forEachIndexed { i, r -> ReleaseCard(r, i == 0, tags && i == 0) }
                }
            },
        )
    }

    @Composable
    private fun ReleaseCard(release: Release, latest: Boolean, tags: Boolean) {
        var open by remember { mutableStateOf(latest) }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable { open = !open }.padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(release.version, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(release.date, style = MaterialTheme.typography.bodySmall)
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (open) "Close" else "Open")
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    release.changes.forEach { (kind, text) ->
                        Column {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (tags) Tag("NEW", Color(0xFFE53935))
                                Tag(kind, kindColor(kind))
                            }
                            Text(text, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Tag(text: String, color: Color) {
        Text(
            text,
            Modifier.clip(RoundedCornerShape(7.dp)).background(color).padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
    }

    private fun kindColor(kind: String) = when (kind) {
        "New" -> Color(0xFF2E7D32)
        "Fixed" -> Color(0xFFB45F06)
        "Removed" -> Color(0xFF6E6E78)
        else -> Color(0xFF1967D2)
    }
}
