package com.example.khuraak.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.khuraak.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Taglines; one is picked at random each time the app opens. */
val TAGLINES = listOf(
    "Eat smart. Train strong.",
    "Nutrition, made personal.",
    "Every meal, measured.",
    "Fuel your goals.",
)

/**
 * Opening animation (about 1.2 s): the katori from the system splash screen settles, "Khuraak"
 * rises in, then the tagline fades in. Tap anywhere to skip.
 */
@Composable
fun IntroScreen(onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tagline = remember { TAGLINES.random() }
    val iconScale = remember { Animatable(1.15f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleShift = remember { Animatable(28f) }
    val tagAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { iconScale.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
        delay(150)
        launch { titleAlpha.animateTo(1f, tween(400)) }
        launch { titleShift.animateTo(0f, tween(450, easing = FastOutSlowInEasing)) }
        delay(350)
        tagAlpha.animateTo(1f, tween(350))
        delay(400)
        onDone()
    }

    Box(
        Modifier.fillMaxSize().background(colors.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            // Same katori on a saffron circle as the system splash screen, so the hand-off looks seamless.
            Box(
                Modifier.size(112.dp).graphicsLayer { scaleX = iconScale.value; scaleY = iconScale.value }
                    .clip(CircleShape).background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, Modifier.size(150.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "Khuraak",
                style = MaterialTheme.typography.displayMedium,
                color = colors.onBackground,
                modifier = Modifier.graphicsLayer { alpha = titleAlpha.value; translationY = titleShift.value * density },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tagline,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
                modifier = Modifier.graphicsLayer { alpha = tagAlpha.value },
            )
        }
    }
}
