package com.toonmaker.feature.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonmaker.core.animation.catalog.StarterCatalog
import com.toonmaker.core.animation.model.CharacterCategory
import com.toonmaker.core.animation.model.CharacterDefinition
import com.toonmaker.core.ui.components.EmptyState
import com.toonmaker.core.ui.components.PremiumBadge
import com.toonmaker.core.ui.components.ToonCard
import com.toonmaker.core.ui.theme.ToonColors
import com.toonmaker.feature.ads.BannerAdSlot

private enum class AssetTab(val label: String) {
    CHARACTERS("Characters"), BACKGROUNDS("Backgrounds"), PROPS("Props"), MUSIC("Music"), SFX("Sound effects"), TEMPLATES("Templates")
}

@Composable
fun AssetsRoute(initialTab: String? = null) {
    var tab by rememberSaveable { mutableStateOf(if (initialTab == "templates") AssetTab.TEMPLATES else AssetTab.CHARACTERS) }
    Column(Modifier.fillMaxSize().background(ToonColors.Night)) {
        Text("Assets", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp))
        ScrollableTabRow(selectedTabIndex = tab.ordinal, containerColor = ToonColors.Night, edgePadding = 12.dp) {
            AssetTab.entries.forEach { t -> Tab(selected = tab == t, onClick = { tab = t }, text = { Text(t.label) }) }
        }
        Column(Modifier.weight(1f)) {
            when (tab) {
                AssetTab.CHARACTERS -> CharacterLibrary()
                AssetTab.BACKGROUNDS -> EmptyState("Backgrounds are coming", "Forests, schools, homes and more arrive with the animation studio.", icon = Icons.Filled.Landscape)
                AssetTab.PROPS -> EmptyState("Props are coming", "Tables, cars, phones and other objects arrive with the animation studio.", icon = Icons.Filled.Dashboard)
                AssetTab.MUSIC, AssetTab.SFX -> EmptyState(
                    "Use your own audio",
                    "Import MP3 or WAV files in the editor. A licensed music and sound library will be added later.",
                    icon = Icons.Filled.LibraryMusic,
                )
                AssetTab.TEMPLATES -> Templates()
            }
        }
        BannerAdSlot()
    }
}

@Composable
private fun CharacterLibrary() {
    var category by rememberSaveable { mutableStateOf<CharacterCategory?>(null) }
    var selected by remember { mutableStateOf<CharacterDefinition?>(null) }
    val characters = StarterCatalog.characters.filter { category == null || it.category == category }

    Row(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
        CharacterCategory.entries.forEach { c ->
            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.displayName) })
        }
    }
    if (characters.isEmpty()) {
        EmptyState("Nothing here yet", "More characters are added in every update.")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(96.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(characters, key = { it.id }) { c ->
            ToonCard(onClick = { selected = c }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(c.emoji, fontSize = 40.sp)
                    Text(c.displayName, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    if (c.premium) PremiumBadge()
                }
            }
        }
    }

    selected?.let { c ->
        val actions = StarterCatalog.actionsFor(c)
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("${c.emoji} ${c.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Category: ${c.category.displayName}")
                    Text("Actions: " + actions.joinToString { it.displayName })
                    Text("Expressions: " + c.expressions.joinToString { it.name.lowercase() })
                    if (c.premium) Text("Included with Premium (₹55/month)", color = ToonColors.Gold)
                    Text(
                        "Character art and rigs arrive with the animation studio. You can already ask the AI to use this character.",
                        color = ToonColors.TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun Templates() {
    val templates = listOf(
        "Story" to "A short cartoon story with intro, scenes and ending titles.",
        "Explainer" to "Talking character explains a topic, with subtitles.",
        "Kids" to "Bright characters, simple dance and song.",
        "Ads" to "30-second product video with music and captions.",
    )
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        templates.forEach { (name, description) ->
            ToonCard(Modifier.fillMaxWidth()) {
                Column {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(description, color = ToonColors.TextSecondary)
                    Text("Coming soon", color = ToonColors.Gold, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
