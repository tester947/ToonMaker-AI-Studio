package com.toonmaker.feature.profile

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.toonmaker.core.ui.components.GradientButton
import com.toonmaker.core.ui.components.SectionHeader
import com.toonmaker.core.ui.components.ToonCard
import com.toonmaker.core.ui.theme.ToonColors
import com.toonmaker.feature.billing.PremiumPlan

@Composable
fun ProfileRoute(viewModel: ProfileViewModel = hiltViewModel()) {
    val premium by viewModel.isPremium.collectAsStateWithLifecycle()
    val offer by viewModel.offer.collectAsStateWithLifecycle()
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val consent by viewModel.adConsent.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        Modifier.fillMaxSize().background(ToonColors.Night).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineSmall)

        ToonCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Filled.WorkspacePremium, null, tint = ToonColors.Gold)
                    Text(
                        if (premium) "Premium" else "Free plan",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                if (premium) {
                    Text("Thanks for supporting ToonMaker. Ads are off and all features are unlocked.", color = ToonColors.TextSecondary)
                    OutlinedButton(onClick = { context.openUrl(manageUrl(context)) }) { Text("Manage subscription") }
                } else {
                    Text("Premium · ${offer?.formattedPrice ?: PremiumPlan.DISPLAY_PRICE}", color = ToonColors.Gold)
                    Text("Monthly only. No annual plan. Cancel any time in Google Play.", style = MaterialTheme.typography.labelMedium, color = ToonColors.TextSecondary)
                    PremiumPlan.benefits.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    GradientButton(
                        "Go Premium",
                        onClick = { context.findActivity()?.let(viewModel::subscribe) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                message?.let {
                    Text(it, color = ToonColors.Gold)
                    TextButton(onClick = viewModel::dismissMessage) { Text("OK") }
                }
            }
        }

        SectionHeader("Storage")
        ToonCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val u = usage
                if (u == null) {
                    Text("Calculating…")
                } else {
                    Text("Exports: ${Formatter.formatShortFileSize(context, u.exportsBytes)}")
                    Text("Cache: ${Formatter.formatShortFileSize(context, u.cacheBytes)}")
                    Text("AI models: ${Formatter.formatShortFileSize(context, u.modelsBytes)}")
                    Text("Free space: ${Formatter.formatShortFileSize(context, u.freeBytes)}", color = ToonColors.TextSecondary)
                }
                OutlinedButton(onClick = viewModel::clearCache) { Text("Clear cache") }
                Text("Clearing the cache never deletes your original videos, music or projects.", style = MaterialTheme.typography.labelSmall, color = ToonColors.TextSecondary)
            }
        }

        SectionHeader("Model downloads")
        ToonCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "AI models are optional and run fully on your phone. They are large, so they are never part of the app download.",
                    color = ToonColors.TextSecondary,
                )
                models.forEach { row ->
                    Column {
                        Text(row.info.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(row.info.description, style = MaterialTheme.typography.bodyMedium, color = ToonColors.TextSecondary)
                        Text(
                            "Download ~${row.info.downloadSizeMb} MB · needs ~${row.info.ramMb} MB RAM · ${if (row.installed) "Installed" else "Not downloaded"}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        if (row.installed) {
                            TextButton(onClick = { viewModel.deleteModel(row.info) }) { Text("Remove") }
                        } else {
                            Text("Downloads open in a later update.", style = MaterialTheme.typography.labelSmall, color = ToonColors.Gold)
                        }
                    }
                }
            }
        }

        SectionHeader("Privacy")
        ToonCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show ads from Google AdMob", modifier = Modifier.weight(1f))
                    Switch(checked = consent, onCheckedChange = viewModel::setAdConsent, enabled = !premium)
                }
                Text(
                    "Free features are supported by ads. AdMob may collect device identifiers and usage data to show ads. " +
                        "Ads never appear over the editor, preview or export. Your videos and AI processing stay on your device.",
                    style = MaterialTheme.typography.labelMedium,
                    color = ToonColors.TextSecondary,
                )
            }
        }

        SectionHeader("Settings")
        ToonCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Language: English")
                Text("More languages (Telugu, Hindi, Tamil, Bengali) are planned.", style = MaterialTheme.typography.labelMedium, color = ToonColors.TextSecondary)
            }
        }

        SectionHeader("Help and support")
        ToonCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Getting started: tap New Project, import two videos and an MP3, set the music volume, preview, then Export.")
                Text("Basic editing works offline and without the AI.", color = ToonColors.TextSecondary)
            }
        }
    }
}

private fun manageUrl(context: Context) =
    "https://play.google.com/store/account/subscriptions?sku=${PremiumPlan.PRODUCT_ID}&package=${context.packageName}"

private fun Context.openUrl(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
