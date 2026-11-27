package com.nira.assistant.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nira.assistant.data.model.MemoryCategory
import com.nira.assistant.data.model.MemoryItem
import com.nira.assistant.ui.NiraViewModel
import com.nira.assistant.ui.theme.NiraBlack
import com.nira.assistant.ui.theme.NiraBorder
import com.nira.assistant.ui.theme.NiraEmerald
import com.nira.assistant.ui.theme.NiraRed
import com.nira.assistant.ui.theme.NiraSurface
import com.nira.assistant.ui.theme.NiraTextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: NiraViewModel,
    onBack: () -> Unit,
    onConversationOpened: () -> Unit
) {
    val conversations by viewModel.conversations.collectAsState()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsState()
    val formatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale("bn", "BD")) }

    pendingConfirmation?.let { conf ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissConfirmation() },
            title = { Text(conf.titleBn) },
            text = { Text(conf.descriptionBn) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingAction() }) {
                    Text(conf.confirmLabelBn, color = NiraRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissConfirmation() }) {
                    Text("বাতিল", color = NiraTextMuted)
                }
            }
        )
    }

    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("কথোপকথনের ইতিহাস") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
                    }
                },
                actions = {
                    if (conversations.isNotEmpty()) {
                        TextButton(onClick = { viewModel.requestClearHistoryConfirmation() }) {
                            Text("সব মুছুন", color = NiraRed)
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (conversations.isEmpty()) {
                item {
                    Text(
                        "এখনো কোনো কথোপকথন সংরক্ষিত নেই।",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(conversations, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NiraSurface),
                        border = BorderStroke(1.dp, NiraBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.selectConversation(item.id)
                                onConversationOpened()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    formatter.format(Date(item.updatedAt)),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            IconButton(onClick = { viewModel.deleteConversation(item.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "মুছুন", tint = NiraTextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(
    viewModel: NiraViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val memories by viewModel.memories.collectAsState()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsState()
    val banner by viewModel.bannerMessage.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<MemoryItem?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportLocalData { jsonText ->
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                viewModel.importLocalData(content)
            }
        }
    }

    pendingConfirmation?.let { conf ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissConfirmation() },
            title = { Text(conf.titleBn) },
            text = { Text(conf.descriptionBn) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingAction() }) {
                    Text(conf.confirmLabelBn, color = NiraRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissConfirmation() }) {
                    Text("বাতিল", color = NiraTextMuted)
                }
            }
        )
    }

    editingItem?.let { item ->
        MemoryEditorDialog(
            initial = item,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                viewModel.addOrUpdateMemory(updated)
                editingItem = null
            }
        )
    }

    val filtered = remember(memories, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) memories else memories.filter {
            it.content.lowercase().contains(q) || it.keywords.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("স্থানীয় মেমোরি (${memories.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        editingItem = MemoryItem(category = MemoryCategory.FACT, content = "", keywords = "")
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "নতুন মেমোরি", tint = NiraEmerald)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!banner.isNullOrBlank()) {
                Text(banner ?: "", color = NiraEmerald, style = MaterialTheme.typography.bodyMedium)
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("মেমোরি খুঁজুন (অফলাইনেও কাজ করে)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("nira-backup.json") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Export JSON")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Import JSON")
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            "কোনো মেমোরি পাওয়া যায়নি। NIRA কথোপকথনের মাধ্যমে প্রয়োজনীয় তথ্য মনে রাখবে অথবা '+' চেপে যোগ করুন।",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { mem ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = NiraSurface),
                            border = BorderStroke(1.dp, NiraBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(mem.category.labelBn, style = MaterialTheme.typography.labelMedium, color = NiraEmerald)
                                    Text(mem.content, style = MaterialTheme.typography.bodyLarge)
                                    if (mem.keywords.isNotBlank()) {
                                        Text("ট্যাগ: ${mem.keywords}", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                IconButton(onClick = { editingItem = mem }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "সম্পাদনা", tint = NiraTextMuted)
                                }
                                IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "মুছুন", tint = NiraTextMuted)
                                }
                            }
                        }
                    }
                }
            }

            if (memories.isNotEmpty()) {
                OutlinedButton(
                    onClick = { viewModel.requestClearAllMemoryConfirmation() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("সব স্থানীয় মেমোরি মুছুন", color = NiraRed)
                }
            }
        }
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryItem,
    onDismiss: () -> Unit,
    onSave: (MemoryItem) -> Unit
) {
    var content by remember { mutableStateOf(initial.content) }
    var keywords by remember { mutableStateOf(initial.keywords) }
    var category by remember { mutableStateOf(initial.category) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "নতুন মেমোরি যোগ করুন" else "মেমোরি সম্পাদনা") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(MemoryCategory.FACT, MemoryCategory.PREFERENCE, MemoryCategory.PROJECT).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.labelBn, maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("তথ্য") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("কীওয়ার্ড (কমা দিয়ে)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        onSave(initial.copy(category = category, content = content, keywords = keywords))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NiraEmerald, contentColor = NiraBlack)
            ) {
                Text("সংরক্ষণ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = NiraTextMuted)
            }
        }
    )
}
