package com.example.stormpilot.features.ai.ui.chat

import android.hardware.camera2.CameraManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stormpilot.core.StormAiAction
import com.example.stormpilot.core.isAppInDarkMode
import com.example.stormpilot.features.common.ui.StormAiBolt
import com.example.stormpilot.features.common.ui.frostedGlass
import com.example.stormpilot.features.common.ui.frostedGlassRim
import com.example.stormpilot.features.navigation.ui.components.rememberStormAiVoiceInput
import com.example.stormpilot.features.shared.viewmodels.GenAIViewModel
import com.example.stormpilot.ui.theme.extendedColors
import dev.chrisbanes.haze.HazeState
import java.time.LocalTime
import kotlinx.coroutines.launch

private enum class ChatMode(
    val label: String,
    val placeholder: String,
    val requestContext: String,
) {
    Info("Info", "Ask about weather or alerts", "Focus on explaining the weather, alerts, or conditions."),
    Route("Route", "Where are you headed?", "Help plan or evaluate a route with current weather in mind."),
}

private enum class ChatMenuAction(val label: String, val icon: ImageVector) {
    AddPhotos("Add photos", Icons.Outlined.PhotoLibrary),
    TakePhoto("Take photo", Icons.Outlined.PhotoCamera),
    Clear("Clear", Icons.Outlined.DeleteOutline),
}

@Composable
fun ChatPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    viewModel: GenAIViewModel,
    onActions: (List<StormAiAction>) -> Unit = {},
    username: String = "",
) {
    val context = LocalContext.current
    var draftPhotos by rememberSaveable { mutableStateOf(arrayListOf<Uri>()) }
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
        var inputText by rememberSaveable { mutableStateOf("") }
        var mode by rememberSaveable { mutableStateOf(ChatMode.Info) }
        var showClearConfirmation by remember { mutableStateOf(false) }

        fun send(prompt: String) {
            val message = prompt.trim()
            val photos = draftPhotos.toList()
            if (message.isEmpty() && photos.isEmpty()) return
            draftPhotos = arrayListOf()
            focusManager.clearFocus()
            viewModel.sendMessage(message, onActions, requestContext = mode.requestContext, photos = photos)
        }

        val micInteractions = remember { MutableInteractionSource() }
        val voiceInput = rememberStormAiVoiceInput(micInteractions) { transcript -> send(transcript) }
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
                .padding(top = 12.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(start = 4.dp),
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

            if (messages.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EmptyChatState(username)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(end = 4.dp, top = 4.dp),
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
                Spacer(Modifier.height(12.dp))
            }

            ChatModeSelector(backdrop = chatBackdrop, selected = mode, onSelect = { mode = it })
            Spacer(Modifier.height(14.dp))
            ChatComposer(
                backdrop = chatBackdrop,
                hasMessages = hasMessages,
                text = inputText,
                onTextChange = { inputText = it },
                mode = mode,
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
                        ChatMenuAction.Clear -> showClearConfirmation = true
                    }
                },
                onSend = {
                    val prompt = inputText
                    inputText = ""
                    send(prompt)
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
                        inputText = ""
                        showClearConfirmation = false
                    }) { Text(ChatMenuAction.Clear.label) }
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
private fun ChatModeSelector(backdrop: HazeState, selected: ChatMode, onSelect: (ChatMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val darkMode = isAppInDarkMode()
    val selectedPillColor = if (darkMode) {
        colors.primaryContainer
    } else {
        lerp(colors.primaryContainer, MaterialTheme.extendedColors.theme.vibrantPrimary, 0.2f)
    }
    val routeProgress by animateFloatAsState(
        targetValue = if (selected == ChatMode.Route) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "StormAI chat mode",
    )
    val infoProgress = 1f - routeProgress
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
                .background(selectedPillColor, CircleShape),
        )
        Row {
            ChatMode.entries.forEach { mode ->
                val isInfo = mode == ChatMode.Info
                Box(
                    modifier = Modifier
                        .width(optionWidth)
                        .heightIn(min = optionHeight)
                        .clip(CircleShape)
                        .selectable(selected = mode == selected, role = Role.Tab, onClick = { onSelect(mode) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = lerp(
                            colors.onSurfaceVariant,
                            colors.onPrimaryContainer,
                            if (isInfo) infoProgress else routeProgress,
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
    mode: ChatMode,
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
    val shape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (darkMode) 6.dp else 0.dp, shape, clip = false)
            .frostedGlass(backdrop, shape)
            .drawBehind { drawRect(lighterSurface.copy(alpha = surfaceTintAlpha)) }
            .border(1.dp, frostedGlassRim(), shape),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            if (photos.isNotEmpty()) {
                ChatPhotoStrip(photos, modifier = Modifier.padding(4.dp), onRemove = onRemovePhoto)
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = textStyle.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                minLines = 1,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        if (text.isEmpty()) {
                            Text(mode.placeholder, style = textStyle, color = colors.onSurfaceVariant)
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
                ChatOptionsMenu(backdrop, onMenuAction)
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onMicClick,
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
                    enabled = text.isNotBlank() || photos.isNotEmpty(),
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

@Composable
private fun ChatOptionsMenu(backdrop: HazeState, onSelect: (ChatMenuAction) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    var expanded by remember { mutableStateOf(false) }
    val openProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "Chat options toggle",
    )
    val buttonLabel = if (expanded) "Close chat options" else "Chat options"

    Box {
        IconButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.semantics { contentDescription = buttonLabel },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.MoreHoriz,
                    contentDescription = null,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = 100f * openProgress
                        alpha = 1f - openProgress
                    },
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = -80f * (1f - openProgress)
                        alpha = openProgress
                    },
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 176.dp)
                .frostedGlass(backdrop, shape),
            shape = shape,
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = if (isAppInDarkMode()) 6.dp else 0.dp,
            border = BorderStroke(1.dp, frostedGlassRim()),
        ) {
            ChatMenuAction.entries.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    contentPadding = PaddingValues(start = 20.dp, end = 12.dp),
                    leadingIcon = {
                        Icon(
                            action.icon,
                            contentDescription = null,
                            tint = if (action == ChatMenuAction.Clear) colors.error else colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(action)
                    },
                )
            }
        }
    }
}
