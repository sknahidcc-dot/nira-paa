package com.nira.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nira.assistant.data.model.AgentStatus
import com.nira.assistant.data.model.ChatMessage
import com.nira.assistant.ui.NiraViewModel
import com.nira.assistant.ui.components.NiraOrb
import com.nira.assistant.ui.theme.NiraAmber
import com.nira.assistant.ui.theme.NiraBlack
import com.nira.assistant.ui.theme.NiraBorder
import com.nira.assistant.ui.theme.NiraEmerald
import com.nira.assistant.ui.theme.NiraSurface
import com.nira.assistant.ui.theme.NiraSurfaceElevated
import com.nira.assistant.ui.theme.NiraTextMuted
import com.nira.assistant.ui.theme.NiraTextPrimary

@Composable
fun MainAssistantScreen(
    viewModel: NiraViewModel,
    onOpenHistory: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val status by viewModel.agentStatus.collectAsState()
    val partialTranscript by viewModel.speechManager.partialTranscript.collectAsState()
    val voiceError by viewModel.speechManager.voiceError.collectAsState()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var permissionMissingMessage by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted) {
            permissionMissingMessage = null
            viewModel.startVoiceListening()
        } else {
            permissionMissingMessage = "মাইক্রোফোন Permission দেওয়া হয়নি। ভয়েস ইনপুটের জন্য অনুমতি প্রয়োজন।"
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    pendingConfirmation?.let { conf ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissConfirmation() },
            title = { Text(conf.titleBn) },
            text = { Text(conf.descriptionBn) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingAction() }) {
                    Text(conf.confirmLabelBn, color = NiraEmerald)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissConfirmation() }) {
                    Text("বাতিল", color = NiraTextMuted)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NiraBlack)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("NIRA", style = MaterialTheme.typography.titleLarge)
                Text(
                    "প্রোভাইডার: ${settings.activeProvider.displayName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NiraEmerald
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.startNewConversation() }) {
                    Icon(Icons.Rounded.Add, contentDescription = "নতুন কথোপকথন", tint = NiraTextPrimary)
                }
                IconButton(onClick = onOpenHistory) {
                    Icon(Icons.Rounded.History, contentDescription = "ইতিহাস", tint = NiraTextPrimary)
                }
                IconButton(onClick = onOpenMemory) {
                    Icon(Icons.Rounded.Memory, contentDescription = "মেমোরি", tint = NiraTextPrimary)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "সেটিংস", tint = NiraTextPrimary)
                }
            }
        }

        HorizontalDivider(color = NiraBorder)

        // Orb & Real Status Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NiraOrb(status = status, size = 82.dp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (partialTranscript.isNotBlank()) "\"$partialTranscript\"" else status.labelBn,
                style = MaterialTheme.typography.bodyMedium,
                color = if (status == AgentStatus.IDLE) NiraTextMuted else NiraEmerald,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val errText = voiceError ?: permissionMissingMessage
            if (!errText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(errText, style = MaterialTheme.typography.labelMedium, color = NiraAmber)
            }
        }

        // Conversation List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NiraSurface),
                        border = BorderStroke(1.dp, NiraBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("স্বাগতম! আমি নীরা।", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "আপনি বাংলায় বা ইংরেজিতে স্বাভাবিকভাবে কথা বলতে পারেন। যেমন: \"নীরা, আজকের খবরগুলো বলো তো।\"",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    MessageBubble(
                        message = msg,
                        onOpenSource = { url -> viewModel.openExternalUrl(url) }
                    )
                }
            }
        }

        // Input Bar + Voice Control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NiraSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isVoiceActive = status == AgentStatus.LISTENING || status == AgentStatus.SPEAKING
            FilledIconButton(
                onClick = {
                    if (isVoiceActive) {
                        viewModel.stopVoiceSession()
                    } else {
                        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        val hasMic = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            viewModel.startVoiceListening()
                        } else {
                            permissionLauncher.launch(perms.toTypedArray())
                        }
                    }
                },
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isVoiceActive) NiraAmber else NiraEmerald,
                    contentColor = NiraBlack
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isVoiceActive) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isVoiceActive) "থামুন" else "কথা বলুন"
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("নীরাকে কিছু বলুন বা লিখুন...", maxLines = 1) },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.weight(1f)
            )

            FilledIconButton(
                onClick = {
                    val trimmed = inputText.trim()
                    if (trimmed.isNotEmpty()) {
                        inputText = ""
                        viewModel.sendUserMessage(trimmed)
                    }
                },
                enabled = inputText.isNotBlank(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = NiraSurfaceElevated,
                    contentColor = NiraEmerald
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "পাঠান")
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    onOpenSource: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (message.isUser) NiraSurfaceElevated else NiraSurface
            ),
            border = BorderStroke(
                1.dp,
                if (message.isUser) NiraEmerald.copy(alpha = 0.45f) else NiraBorder
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (message.isUser) "আপনি" else "NIRA",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (message.isUser) NiraEmerald else NiraTextMuted
                )
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = NiraTextPrimary
                )
                if (!message.actionNote.isNullOrBlank()) {
                    Text(
                        text = message.actionNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = NiraEmerald
                    )
                }
                if (message.sources.isNotEmpty()) {
                    HorizontalDivider(color = NiraBorder)
                    Text("সূত্রসমূহ:", style = MaterialTheme.typography.labelMedium)
                    message.sources.take(5).forEach { src ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSource(src.url) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Link,
                                contentDescription = null,
                                tint = NiraEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = src.title.ifBlank { src.url },
                                style = MaterialTheme.typography.bodyMedium,
                                color = NiraEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
