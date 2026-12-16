package com.toonmaker.feature.animation

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonmaker.core.animation.catalog.StarterCatalog
import com.toonmaker.core.ui.components.ToonCard
import com.toonmaker.core.ui.theme.ToonColors

/**
 * Animation Studio preview. Move, rotate, scale and flip work on a placeholder character so
 * the controls can be tried; actions, expressions, lip-sync, costumes and keyframes need the
 * 2D animation runtime (roadmap phase 3) and are listed but disabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimationStudioRoute(onBack: () -> Unit) {
    var characterId by remember { mutableStateOf(StarterCatalog.characters.first().id) }
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var flipped by remember { mutableStateOf(false) }
    val character = StarterCatalog.character(characterId) ?: StarterCatalog.characters.first()

    Scaffold(
        containerColor = ToonColors.Night,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ToonColors.Night),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Animation Studio") },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(ToonColors.BackgroundGradient),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    character.emoji,
                    fontSize = 72.sp,
                    modifier = Modifier.graphicsLayer {
                        translationX = x * size.width
                        translationY = y * size.height
                        rotationZ = rotation
                        scaleX = scale * if (flipped) -1f else 1f
                        scaleY = scale
                    },
                )
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StarterCatalog.characters.forEach { c ->
                    FilterChip(selected = c.id == characterId, onClick = { characterId = c.id }, label = { Text("${c.emoji} ${c.displayName}") })
                }
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                LabeledSlider("Move left/right", x, -1.5f..1.5f) { x = it }
                LabeledSlider("Move up/down", y, -1.5f..1.5f) { y = it }
                LabeledSlider("Rotate", rotation, -180f..180f) { rotation = it }
                LabeledSlider("Scale", scale, 0.3f..3f) { scale = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { flipped = !flipped }) { Icon(Icons.Filled.Flip, "Flip") }
                    Text("Flip")
                }
            }
            ToonCard(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Coming with the animation runtime", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Actions for ${character.displayName}: " + StarterCatalog.actionsFor(character).joinToString { it.displayName },
                        color = ToonColors.TextSecondary,
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Expression", "Action", "Dialogue", "Lip-sync", "Costume", "Background", "Prop", "Keyframe", "Preview").forEach {
                            AssistChip(onClick = {}, enabled = false, label = { Text(it) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = ToonColors.TextSecondary)
    Slider(value = value, onValueChange = onChange, valueRange = range)
}
