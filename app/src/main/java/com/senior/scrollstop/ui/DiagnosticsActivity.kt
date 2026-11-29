package com.senior.scrollstop.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senior.scrollstop.data.BlockerStore
import com.senior.scrollstop.data.Premium
import com.senior.scrollstop.data.ShortFormFeatures
import com.senior.scrollstop.service.BlockerAccessibilityService
import com.senior.scrollstop.service.Diagnostics

/**
 * Shows what the accessibility service sees and decides, to check Reels/Shorts detection on a
 * real phone. The report can be shared by hand; nothing is sent automatically.
 */
class DiagnosticsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = BlockerStore(this)
        setContent { ScrollStopTheme { DiagnosticsScreen(store, onShare = { share(report(this, store)) }) } }
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "ScrollStop diagnostics")
            .putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, "Share diagnostics"))
    }

    companion object {
        fun intent(context: Context) = Intent(context, DiagnosticsActivity::class.java)

        /** Plain-text report: versions, settings, current status and the event log. No content. */
        fun report(context: Context, store: BlockerStore): String {
            val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
            val versions = ShortFormFeatures.PACKAGES.joinToString(", ") { pkg ->
                val installed = runCatching { context.packageManager.getPackageInfo(pkg, 0).versionName }.getOrNull()
                "$pkg ${installed ?: "not installed"}"
            }
            return buildString {
                appendLine("ScrollStop $version on ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("Apps: $versions")
                appendLine("Accessibility on: ${BlockerAccessibilityService.isEnabled(context)}")
                appendLine("Feeds guarded: ${store.enabledFeatures.joinToString { it.removePrefix("feature:") }.ifEmpty { "none" }}")
                appendLine("Pause: ${store.pauseMode}, hide buttons: ${store.hideFeedTabs}, Premium: ${Premium.isUnlocked(store)}")
                appendLine("Daily limit: ${store.dailyLimit}, strict hours: ${store.strictHours.size}")
                appendLine()
                Diagnostics.describe().forEach(::appendLine)
                appendLine()
                appendLine("Events (newest last):")
                Diagnostics.events().forEach(::appendLine)
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(store: BlockerStore, onShare: () -> Unit) {
    var hud by remember { mutableStateOf(store.showStatusHud) }
    // Redraw whenever the service reports something new.
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val listener = { tick++; Unit }
        Diagnostics.addListener(listener)
        onDispose { Diagnostics.removeListener(listener) }
    }
    val status = remember(tick) { Diagnostics.describe() }
    val events = remember(tick) { Diagnostics.events().reversed() }

    LazyColumn(
        Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Diagnostics", style = MaterialTheme.typography.headlineLarge) }
        item {
            Text(
                "Checks that ScrollStop spots Reels and Shorts on your phone. Turn on the live status, open " +
                    "Instagram or YouTube, and watch the strip at the top. Nothing here leaves your phone unless you share it.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(
                Modifier.fillMaxWidth().clickable {
                    hud = !hud
                    store.showStatusHud = hud
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Show live status on screen", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "A small strip over other apps. It appears once you switch apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = hud, onCheckedChange = {
                    hud = it
                    store.showStatusHud = it
                })
            }
        }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                status.forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 13.sp) }
            }
        }
        item { Button(onClick = onShare) { Text("Share report") } }
        item { Text("Recent events", style = MaterialTheme.typography.titleLarge) }
        if (events.isEmpty()) {
            item {
                Text(
                    "Nothing yet. Open Instagram Reels or YouTube Shorts, then come back.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(events) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
