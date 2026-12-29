package de.meinstundenplan.app.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.R
import kotlinx.coroutines.delay

@Composable
fun FirstSchoolIntro(animate: Boolean, onAnimationComplete: () -> Unit, onSave: suspend (String, String, String, String, Int, String, Boolean) -> Unit) {
    var finished by rememberSaveable { mutableStateOf(!animate) }
    val progress = remember { Animatable(if (finished) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!finished) {
            delay(350)
            progress.animateTo(1f, tween(durationMillis = 750, easing = FastOutSlowInEasing))
            finished = true
            onAnimationComplete()
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (finished) {
                FirstSchool(onSave)
            } else {
                val large = minOf(192.dp, maxWidth - 48.dp)
                val targetSize = 48.dp
                val fraction = progress.value
                val size = large + (targetSize - large) * fraction
                val startX = (maxWidth - large) / 2
                val startY = (maxHeight - large) / 2
                val topInset = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
                val x = startX + (24.dp - startX) * fraction
                val y = startY + (topInset + 24.dp - startY) * fraction
                Image(
                    painter = painterResource(R.mipmap.ic_launcher), contentDescription = "Mein Stundenplan",
                    modifier = Modifier.offset(x = x, y = y).size(size).clip(RoundedCornerShape(20))
                )
            }
        }
    }
}
