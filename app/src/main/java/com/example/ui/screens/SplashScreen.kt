package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.KineticVynceEmblem
import com.example.ui.components.MotionGraphicBackdrop
import com.example.ui.components.VynceMint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SPLASH_LETTERS = listOf("V", "y", "n", "c", "e")

@Composable
fun SplashScreen() {
    val letters = SPLASH_LETTERS
    val letterProgress = remember { letters.map { Animatable(0f) } }
    val taglineProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(340)
        letters.forEachIndexed { idx, _ ->
            launch {
                delay(idx * 55L)
                letterProgress[idx].animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.66f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
        launch {
            delay(680)
            taglineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        MotionGraphicBackdrop(intense = true)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            KineticVynceEmblem()

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    letters.forEachIndexed { idx, ch ->
                        Text(
                            text = ch,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = if (idx == 0) VynceMint else Color.White,
                            modifier = Modifier.graphicsLayer {
                                val t = letterProgress[idx].value
                                alpha = t.coerceIn(0f, 1f)
                                translationY = (1f - t) * 26f
                                scaleX = 0.78f + 0.22f * t
                                scaleY = 0.78f + 0.22f * t
                            }
                        )
                    }
                }

                Text(
                    text = "Personal wealth, simplified.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF9CB4CE),
                    modifier = Modifier.graphicsLayer {
                        val t = taglineProgress.value
                        alpha = t.coerceIn(0f, 1f)
                        translationY = (1f - t) * 12f
                    }
                )
            }
        }
    }
}
