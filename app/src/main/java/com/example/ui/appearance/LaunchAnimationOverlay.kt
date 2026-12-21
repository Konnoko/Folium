package com.example.ui.appearance

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fixed minimalist matte launch animation ("Brote botánico") with the iOS Square Folium icon.
 */
@Composable
fun LaunchAnimationOverlay(
    visible: Boolean,
    isDarkMode: Boolean,
    onFinished: () -> Unit
) {
    if (!visible) return

    val paperBg = MaterialTheme.colorScheme.background
    val inkColor = MaterialTheme.colorScheme.onBackground
    val iconBadgeBorder = if (isDarkMode) Color(0xFF2D2D2D) else Color(0xFFDAD6CE)
    val badgeShape = RoundedCornerShape(percent = 24)

    val progress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }
    val bloomScale = remember { Animatable(0.74f) }

    LaunchedEffect(Unit) {
        progress.snapTo(0f)
        exitProgress.snapTo(0f)
        bloomScale.snapTo(0.74f)

        launch {
            bloomScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        delay(220)
        exitProgress.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        onFinished()
    }

    val fadeOut = 1f - exitProgress.value
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .alpha(fadeOut)
            .background(paperBg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.folio_icon_line_branch),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(84.dp)
                    .scale(bloomScale.value)
                    .alpha(progress.value)
                    .clip(badgeShape)
                    .border(1.dp, iconBadgeBorder, badgeShape)
            )
            Text(
                text = "Folium",
                style = MaterialTheme.typography.displaySmall,
                color = inkColor,
                modifier = Modifier.alpha(progress.value)
            )
            Box(
                modifier = Modifier
                    .width((48f * progress.value).dp)
                    .height(1.5.dp)
                    .background(inkColor.copy(alpha = 0.7f))
            )
        }
    }
}
