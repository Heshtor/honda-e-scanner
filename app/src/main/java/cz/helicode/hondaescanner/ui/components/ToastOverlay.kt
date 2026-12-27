package cz.helicode.hondaescanner.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.ToastEvent
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import kotlinx.coroutines.delay

@Composable
fun BrandedToastOverlay(
    toastEvent: ToastEvent?,
    modifier: Modifier = Modifier
) {
    val colors = HondaTheme.colors
    var lastEvent by remember { mutableStateOf<ToastEvent?>(null) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(toastEvent?.id) {
        if (toastEvent != null) {
            lastEvent = toastEvent
            isVisible = true
            delay(if (toastEvent.isLong) 3500L else 2200L)
            if (lastEvent?.id == toastEvent.id) {
                isVisible = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 84.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = isVisible && lastEvent != null,
            enter = fadeIn(animationSpec = tween(durationMillis = 180)),
            exit = fadeOut(animationSpec = tween(durationMillis = 200))
        ) {
            val event = lastEvent ?: return@AnimatedVisibility
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.card,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.mipmap.logo),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = event.message,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.widthIn(max = 260.dp)
                    )
                }
            }
        }
    }
}
