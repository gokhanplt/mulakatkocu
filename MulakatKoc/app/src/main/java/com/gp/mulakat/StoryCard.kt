package com.gp.mulakat

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Animasyonlu anlatımın bir sahnesi: büyük emoji + renkli altyazı. */
data class StoryScene(val emoji: String, val text: String, val tone: String)

private fun toneColor(t: String) = when (t) {
    "red" -> Color(0xFFFF7A85)
    "green" -> Color(0xFF4FD8A8)
    "yellow" -> Color(0xFFFFD45C)
    else -> Color(0xFF8CC4FF)
}

private const val SCENE_MS = 3200

/**
 * Hikâye tarzı kart: sahneler sırayla otomatik oynar, sağa dokununca ileri, sola dokununca geri.
 * Üstte her sahne için dolan ilerleme çubukları var.
 */
@Composable
fun StoryCard(scenes: List<StoryScene>, key: String) {
    if (scenes.isEmpty()) return
    var index by remember(key) { mutableIntStateOf(0) }
    var paused by remember(key) { mutableStateOf(false) }
    val finished = index >= scenes.size
    val progress = remember(key) { Animatable(0f) }

    LaunchedEffect(key, index, paused) {
        if (finished || paused) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(SCENE_MS, easing = LinearEasing))
        index++
    }

    // Arka plan baloncukları yavaşça süzülür
    val inf = rememberInfiniteTransition(label = "bg")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(6000), RepeatMode.Reverse), label = "drift")

    Box(
        Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF26307A), Color(0xFF151B4D))))
    ) {
        Box(Modifier.offset((-40 + drift * 30).dp, (40 + drift * 20).dp).size(150.dp).background(Color(0x22FFFFFF), CircleShape))
        Box(Modifier.align(Alignment.BottomEnd).offset((30 - drift * 25).dp, 30.dp).size(190.dp).background(Color(0x1AFFFFFF), CircleShape))

        // İlerleme çubukları
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            scenes.indices.forEach { i ->
                val p = when { i < index -> 1f; i == index -> progress.value; else -> 0f }
                Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x44FFFFFF))) {
                    Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(Color.White))
                }
            }
        }

        if (finished) {
            Column(Modifier.fillMaxSize().clickable { index = 0 }, horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text("🔁", fontSize = 48.sp)
                Text("Tekrar izle", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally { it * dir / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it * dir / 3 } + fadeOut())
                },
                label = "scene", modifier = Modifier.fillMaxSize()
            ) { i ->
                SceneView(scenes[i.coerceIn(scenes.indices)])
            }
            // Dokunma alanları: sol = geri, sağ = ileri, basılı tut = durdur
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                    if (index > 0) index-- else index = 0
                })
                Box(Modifier.weight(2f).fillMaxHeight().clickable(indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { index++ })
            }
            androidx.compose.material3.Icon(
                if (paused) androidx.compose.material.icons.Icons.Default.PlayArrow else androidx.compose.material.icons.Icons.Default.Pause,
                contentDescription = if (paused) "Oynat" else "Durdur", tint = Color.White.copy(alpha = .8f),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 10.dp).size(28.dp)
                    .clip(CircleShape).background(Color(0x33000000)).clickable { paused = !paused }.padding(3.dp))
        }
    }
}

@Composable
private fun SceneView(s: StoryScene) {
    // Emoji: yaylanarak büyür, sonra hafifçe sallanır
    val pop = remember { Animatable(0.3f) }
    LaunchedEffect(s) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    val inf = rememberInfiniteTransition(label = "wobble")
    val wobble by inf.animateFloat(-6f, 6f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "w")
    val bob by inf.animateFloat(0f, -8f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")

    // Altyazı: biraz gecikmeyle aşağıdan kayarak gelir
    var showText by remember { mutableStateOf(false) }
    LaunchedEffect(s) { delay(250); showText = true }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(s.emoji, fontSize = 88.sp, modifier = Modifier.offset(y = bob.dp).scale(pop.value).rotate(wobble))
        Spacer(Modifier.height(22.dp))
        AnimatedVisibility(showText, enter = slideInVertically { it } + fadeIn(tween(300))) {
            Text(
                s.text, color = Color(0xFF1A1A2E), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, lineHeight = 22.sp,
                modifier = Modifier.background(toneColor(s.tone), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}
