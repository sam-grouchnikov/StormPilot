package com.example.stormpilot.features.ai.ui.chat

import android.hardware.camera2.CameraManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stormpilot.core.StormAiAction
import com.example.stormpilot.core.StormAiMode
import com.example.stormpilot.core.isAppInDarkMode
import com.example.stormpilot.features.common.ui.StormAiBolt
import com.example.stormpilot.features.common.ui.frostedGlass
import com.example.stormpilot.features.common.ui.frostedGlassRim
import com.example.stormpilot.features.navigation.ui.components.rememberStormAiVoiceInput
import com.example.stormpilot.features.shared.viewmodels.GenAIViewModel
import com.example.stormpilot.ui.theme.extendedColors
import dev.chrisbanes.haze.HazeState
import java.time.LocalTime
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

private enum class ChatMenuAction(val label: String, val icon: ImageVector) {
    AddPhotos("Add photos", Icons.Outlined.PhotoLibrary),
    TakePhoto("Take photo", Icons.Outlined.PhotoCamera),
    MakeRoute("Make route", Icons.Outlined.Route),
}

@Composable
fun ChatPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    viewModel: GenAIViewModel,
    inputText: String,
    onInputTextChange: (String) -> Unit,
    onActions: (List<StormAiAction>) -> Unit = {},
    username: String = "",
) {
    val context = LocalContext.current
    var draftPhotos by rememberSaveable { mutableStateOf(arrayListOf<Uri>()) }
    var hasRouteAttachment by rememberSaveable { mutableStateOf(false) }
    var pendingCameraPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { photos ->
        draftPhotos = ArrayList((draftPhotos + photos).distinct())
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        pendingCameraPhoto?.let { photo ->
            if (taken) {
                draftPhotos = ArrayList(draftPhotos + photo)
            } else {
                deleteChatCameraPhotos(context, listOf(photo))
            }
        }
        pendingCameraPhoto = null
    }

    val messages = viewModel.chatMessages
    val initialMessageLoadingStates = remember(viewModel, visible) {
        messages.associate { it.id to it.isLoading }
    }
    val hasMessages = messages.isNotEmpty()
    StormAiChatSheet(
        visible = visible,
        hasMessages = hasMessages,
        onDismiss = onDismiss,
    ) { chatBackdrop ->
        val coroutineScope = rememberCoroutineScope()
        val focusManager = LocalFocusManager.current
        val listState = rememberLazyListState()
        var showClearConfirmation by remember { mutableStateOf(false) }

        fun send(prompt: String): Boolean {
            val sent = viewModel.sendMessage(
                prompt,
                onActions,
                photos = draftPhotos.toList(),
                hasRouteAttachment = hasRouteAttachment,
            )
            if (!sent) return false
            draftPhotos = arrayListOf()
            hasRouteAttachment = false
            focusManager.clearFocus()
            return true
        }

        val micInteractions = remember { MutableInteractionSource() }
        val voiceInput = rememberStormAiVoiceInput(micInteractions) { transcript ->
            if (!send(transcript)) {
                onInputTextChange(if (inputText.isBlank()) transcript else "$inputText\n$transcript")
            }
        }
        LaunchedEffect(visible) {
            if (!visible) voiceInput.cancel()
        }
        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val headerTopPadding = 12.dp
            val headerHeight = 56.dp
            val headerBottom = headerTopPadding + headerHeight
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!hasMessages) {
                    Box(
                        Modifier.matchParentSize().padding(top = headerBottom),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyChatState(username)
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .matchParentSize()
                            .padding(end = 4.dp)
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithCache {
                                val topFade = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black),
                                    endY = 40.dp.toPx(),
                                )
                                onDrawWithContent {
                                    drawContent()
                                    drawRect(topFade, blendMode = BlendMode.DstIn)
                                }
                            },
                        contentPadding = PaddingValues(top = headerBottom + 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(items = messages, key = { it.id }) { message ->
                            ChatBubble(
                                message = message,
                                animateEntrance = visible && message.id !in initialMessageLoadingStates,
                                animateReply = visible && initialMessageLoadingStates[message.id] != false,
                                onAnimatedContentChanged = {
                                    if (messages.lastOrNull()?.id == message.id) {
                                        coroutineScope.launch {
                                            withFrameNanos { }
                                            if (messages.lastOrNull()?.id != message.id) return@launch
                                            val layout = listState.layoutInfo
                                            val item = layout.visibleItemsInfo.lastOrNull { it.key == message.id }
                                            if (item == null) {
                                                listState.animateScrollToItem(messages.lastIndex)
                                            } else {
                                                val overflow = item.offset + item.size - layout.viewportEndOffset
                                                if (overflow > 0) listState.scrollBy(overflow.toFloat())
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                val headerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to headerColor.copy(alpha = 1.0f),
                                0.55f to headerColor.copy(alpha = 0.85f),
                                1f to headerColor.copy(alpha = 0f),
                            ),
                        )
                        .padding(top = headerTopPadding, bottom = 12.dp, start = 4.dp)
                        .height(headerHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = StormAiBolt,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.extendedColors.search.stormAiGradientStart,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "StormAI",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    ChatHeaderMenu(chatBackdrop, onClearChat = { showClearConfirmation = true })
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close chat",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (!hasMessages) {
                ChatModeSelector(backdrop = chatBackdrop, selected = viewModel.chatMode, onSelect = viewModel::selectChatMode)
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(12.dp))
            }
            ChatComposer(
                backdrop = chatBackdrop,
                hasMessages = hasMessages,
                text = inputText,
                onTextChange = onInputTextChange,
                isSending = viewModel.isSending,
                mode = if (hasRouteAttachment) StormAiMode.ROUTE else viewModel.chatMode,
                hasRouteAttachment = hasRouteAttachment,
                onRemoveRouteAttachment = { hasRouteAttachment = false },
                photos = draftPhotos,
                onRemovePhoto = { photo ->
                    draftPhotos = ArrayList(draftPhotos - photo)
                    deleteChatCameraPhotos(context, listOf(photo))
                },
                isRecording = voiceInput.isRecording,
                micInteractions = micInteractions,
                onMicClick = {
                    focusManager.clearFocus()
                    voiceInput.activate(hold = false)
                },
                onMenuAction = { action ->
                    when (action) {
                        ChatMenuAction.AddPhotos -> pickPhotos.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                        ChatMenuAction.TakePhoto -> {
                            runCatching {
                                val cameraManager = context.getSystemService(CameraManager::class.java)
                                check(cameraManager?.cameraIdList?.isNotEmpty() == true)
                                val photo = createChatCameraPhoto(context)
                                pendingCameraPhoto = photo
                                takePhoto.launch(photo)
                            }.onFailure {
                                pendingCameraPhoto?.let { deleteChatCameraPhotos(context, listOf(it)) }
                                pendingCameraPhoto = null
                                Toast.makeText(context, "Camera unavailable", Toast.LENGTH_SHORT).show()
                            }
                        }
                        ChatMenuAction.MakeRoute -> hasRouteAttachment = true
                    }
                },
                onSend = {
                    if (send(inputText)) onInputTextChange("")
                },
            )
        }

        if (showClearConfirmation) {
            AlertDialog(
                onDismissRequest = { showClearConfirmation = false },
                title = { Text("Clear chat?") },
                text = { Text("Remove the messages and current draft from this chat?") },
                confirmButton = {
                    TextButton(onClick = {
                        voiceInput.cancel()
                        deleteChatCameraPhotos(context, viewModel.clearChat() + draftPhotos)
                        draftPhotos = arrayListOf()
                        hasRouteAttachment = false
                        onInputTextChange("")
                        showClearConfirmation = false
                    }) { Text("Clear chat") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirmation = false }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
private fun EmptyChatState(username: String) {
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 0..11 -> listOf(
                "Good morning!",
                "Morning! Ready to start?",
                "Rise and shine!",
                "What's on deck today?"
            ).random()

            in 12..17 -> listOf(
                "Good afternoon!",
                "Afternoon! Need a hand?",
                "Ready to dive in?"
            ).random()

            else -> listOf(
                "Good evening!",
                "What's on tonight's agenda?",
                "Winding down or working?"
            ).random()
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        StormAiGreetingIcon(modifier = Modifier.size(70.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (username.isBlank()) greeting else "$greeting, $username",
            modifier = Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ChatModeSelector(backdrop: HazeState, selected: StormAiMode, onSelect: (StormAiMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val darkMode = isAppInDarkMode()
    val selectedPillColor = MaterialTheme.extendedColors.stormAi.chatModeSelectedContainer
    val routeProgress by animateFloatAsState(
        targetValue = if (selected == StormAiMode.ROUTE) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "StormAI chat mode",
    )
    val clampedRouteProgress = routeProgress.coerceIn(0f, 1f)
    val optionWidth = 63.dp
    val optionHeight = 34.dp
    Box(
        modifier = Modifier
            .shadow(if (darkMode) 6.dp else 0.dp, CircleShape, clip = false)
            .frostedGlass(backdrop, CircleShape)
            .border(1.dp, frostedGlassRim(), CircleShape)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        Box(
            Modifier.align(Alignment.CenterStart)
                .offset(x = optionWidth * routeProgress)
                .size(width = optionWidth, height = optionHeight)
                .graphicsLayer {
                    val distanceFromEnd = minOf(clampedRouteProgress, 1f - clampedRouteProgress)
                    val expansion = FastOutSlowInEasing.transform((distanceFromEnd / 0.2f).coerceAtMost(1f))
                    scaleX = 1f + 0.24f * expansion
                    scaleY = 1f + 0.16f * expansion
                }
                .background(selectedPillColor, CircleShape),
        )
        Row {
            StormAiMode.entries.forEach { mode ->
                val isInfo = mode == StormAiMode.INFO
                Box(
                    modifier = Modifier
                        .width(optionWidth)
                        .heightIn(min = optionHeight)
                        .clip(CircleShape)
                        .selectable(selected = mode == selected, role = Role.Tab, onClick = { onSelect(mode) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isInfo) "Info" else "Route",
                        style = MaterialTheme.typography.labelLarge,
                        color = lerp(
                            colors.onSurfaceVariant,
                            colors.onPrimaryContainer,
                            if (isInfo) 1f - clampedRouteProgress else clampedRouteProgress,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatComposer(
    backdrop: HazeState,
    hasMessages: Boolean,
    text: String,
    onTextChange: (String) -> Unit,
    isSending: Boolean,
    mode: StormAiMode,
    hasRouteAttachment: Boolean,
    onRemoveRouteAttachment: () -> Unit,
    photos: List<Uri>,
    onRemovePhoto: (Uri) -> Unit,
    isRecording: Boolean,
    micInteractions: MutableInteractionSource,
    onMicClick: () -> Unit,
    onMenuAction: (ChatMenuAction) -> Unit,
    onSend: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val darkMode = isAppInDarkMode()
    val lighterSurface = if (darkMode) colors.surfaceContainer else colors.surfaceContainerLowest
    val surfaceTintAlpha by animateFloatAsState(
        targetValue = if (hasMessages) 0.75f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "Chat composer surface tint",
    )
    val sendColor = if (darkMode) colors.primary else MaterialTheme.extendedColors.theme.vibrantPrimary
    val textStyle = MaterialTheme.typography.bodyLarge
    val canSend = !isSending && (text.isNotBlank() || (photos.isNotEmpty() && !hasRouteAttachment))
    val cornerRadius = 26.dp
    val shape = RoundedCornerShape(cornerRadius)
    val glowColors = MaterialTheme.extendedColors.search
    val textInteractions = remember { MutableInteractionSource() }
    val glowProgress = remember { Animatable(1f) }
    LaunchedEffect(textInteractions) {
        textInteractions.interactions.filterIsInstance<PressInteraction.Release>().collectLatest {
            glowProgress.snapTo(0f)
            glowProgress.animateTo(1f, tween(durationMillis = 520, easing = LinearEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (darkMode) 6.dp else 0.dp, shape, clip = false)
            .chatComposerGlow(
                cornerRadius,
                glowColors.stormAiGradientStart,
                glowColors.stormAiGradientEnd,
                progress = { glowProgress.value },
            )
            .frostedGlass(backdrop, shape)
            .drawBehind { drawRect(lighterSurface.copy(alpha = surfaceTintAlpha)) }
            .border(1.dp, frostedGlassRim(), shape),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            if (hasRouteAttachment) {
                ChatRouteAttachment(
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    onRemove = onRemoveRouteAttachment,
                )
            }
            if (photos.isNotEmpty()) {
                ChatPhotoStrip(photos, modifier = Modifier.padding(4.dp), onRemove = onRemovePhoto)
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxWidth(),
                interactionSource = textInteractions,
                textStyle = textStyle.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                minLines = 1,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = if (mode == StormAiMode.ROUTE) "Where are you headed?" else "Ask about weather or alerts",
                                style = textStyle,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        innerTextField()
                    }
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChatComposerMenu(backdrop, onMenuAction)
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onMicClick,
                    enabled = !isSending || isRecording,
                    interactionSource = micInteractions,
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Outlined.MicNone,
                        contentDescription = if (isRecording) "Stop recording" else "Record a voice message",
                        tint = if (isRecording) colors.error else colors.onSurfaceVariant,
                    )
                }
                FilledIconButton(
                    onClick = onSend,
                    enabled = canSend,
                    shape = RoundedCornerShape(14.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = sendColor,
                        contentColor = colors.onPrimary,
                        disabledContainerColor = colors.onSurface.copy(alpha = 0.10f),
                        disabledContentColor = colors.onSurfaceVariant,
                    ),
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Send message")
                }
            }
        }
    }
}

private fun Modifier.chatComposerGlow(
    cornerRadius: Dp,
    startColor: Color,
    endColor: Color,
    progress: () -> Float,
): Modifier = drawWithCache {
    val outline = Path().apply {
        addRoundRect(
            RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(cornerRadius.toPx())),
            direction = Path.Direction.Clockwise,
        )
    }
    val measure = PathMeasure().apply { setPath(outline, forceClosed = true) }
    val perimeter = measure.length
    val trailLength = perimeter / 16f
    val trail = Path()
    val halo = Stroke(width = 8.dp.toPx())
    val shadow = Stroke(width = 4.dp.toPx())
    val rim = Stroke(width = 1.5.dp.toPx())

    onDrawWithContent {
        drawContent()
        val fraction = progress()
        if (fraction <= 0f || fraction >= 1f || perimeter <= 0f) return@onDrawWithContent

        val head = fraction * perimeter
        val tail = (head - trailLength + perimeter) % perimeter
        trail.rewind()
        if (tail > head) {
            measure.getSegment(tail, perimeter, trail, startWithMoveTo = true)
            measure.getSegment(0f, head, trail, startWithMoveTo = false)
        } else {
            measure.getSegment(tail, head, trail, startWithMoveTo = true)
        }

        val gradient = Brush.linearGradient(
            0f to startColor.copy(alpha = 0f),
            0.44f to startColor,
            0.8f to endColor,
            1f to endColor.copy(alpha = 0f),
            start = measure.getPosition(tail),
            end = measure.getPosition(head),
        )
        val opacity = minOf(fraction / 0.08f, (1f - fraction) / 0.2f, 1f)
        drawPath(trail, gradient, alpha = opacity * 0.12f, style = halo)
        drawPath(trail, gradient, alpha = opacity * 0.28f, style = shadow)
        drawPath(trail, gradient, alpha = opacity, style = rim)
    }
}

@Composable
private fun ChatComposerMenu(backdrop: HazeState, onSelect: (ChatMenuAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val openProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "Chat attachments and actions toggle",
    )

    Box {
        IconButton(onClick = { expanded = !expanded }) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = if (expanded) "Close add menu" else "Add to chat",
                modifier = Modifier.graphicsLayer { rotationZ = 45f * openProgress },
            )
        }
        ChatDropdownMenu(backdrop, expanded, onDismiss = { expanded = false }) {
            ChatMenuAction.entries.forEach { action ->
                ChatMenuItem(
                    label = action.label,
                    icon = action.icon,
                    onClick = {
                        expanded = false
                        onSelect(action)
                    },
                )
            }
        }
    }
}

@Composable
private fun ChatHeaderMenu(backdrop: HazeState, onClearChat: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expanded = !expanded },
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Icon(
                Icons.Rounded.MoreHoriz,
                contentDescription = "Chat options",
                modifier = Modifier.size(20.dp),
            )
        }
        ChatDropdownMenu(backdrop, expanded, onDismiss = { expanded = false }) {
            ChatMenuItem(
                label = "Clear chat",
                icon = Icons.Outlined.DeleteOutline,
                iconTint = MaterialTheme.colorScheme.error,
                onClick = {
                    expanded = false
                    onClearChat()
                },
            )
        }
    }
}

@Composable
private fun ChatDropdownMenu(
    backdrop: HazeState,
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 176.dp)
            .frostedGlass(backdrop, shape),
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = if (isAppInDarkMode()) 6.dp else 0.dp,
        border = BorderStroke(1.dp, frostedGlassRim()),
        content = content,
    )
}

@Composable
private fun ChatMenuItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        contentPadding = PaddingValues(start = 20.dp, end = 12.dp),
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        },
    )
}
