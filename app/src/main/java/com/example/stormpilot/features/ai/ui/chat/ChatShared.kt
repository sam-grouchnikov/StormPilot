package com.example.stormpilot.features.ai.ui.chat

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val text: String?,
    val isUser: Boolean,
    val isLoading: Boolean = false,
    val photos: List<Uri> = emptyList(),
)

@Composable
fun ChatBubble(
    message: ChatMessage,
    animateEntrance: Boolean = true,
    animateReply: Boolean = true,
    onAnimatedContentChanged: () -> Unit
) {
    val isUser = message.isUser
    val alignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    val colors = MaterialTheme.colorScheme
    val bubbleColor = if (isUser) colors.primaryContainer else colors.surfaceContainer
    val bubbleOpacity by animateFloatAsState(
        targetValue = if (message.isLoading) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "Chat bubble background",
    )

    var visible by rememberSaveable(message.id) { mutableStateOf(!animateEntrance) }

    LaunchedEffect(message.id) {
        visible = true
        onAnimatedContentChanged()
    }

    val shape = if (isUser) RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    else RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = alignment
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                    slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = tween(360, easing = FastOutSlowInEasing)
                    ),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 4 })
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(shape)
                    .drawBehind { drawRect(bubbleColor, alpha = bubbleOpacity) }
                    .padding(start = 16.dp, top = 13.dp, bottom = 13.dp),
            ) {
                when {
                    message.isLoading -> ThinkingIndicator()
                    isUser -> Column(
                        modifier = Modifier.padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (message.photos.isNotEmpty()) ChatPhotoStrip(message.photos)
                        if (!message.text.isNullOrBlank()) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                            )
                        }
                    }
                    else -> AnimatedAssistantText(
                        text = message.text.orEmpty(),
                        animate = animateReply,
                        onLineShown = onAnimatedContentChanged,
                    )
                }
            }
        }
    }
}
