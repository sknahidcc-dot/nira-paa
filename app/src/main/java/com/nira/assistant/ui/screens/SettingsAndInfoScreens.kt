package com.nira.assistant.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.ui.NiraViewModel
import com.nira.assistant.ui.theme.NiraAmber
import com.nira.assistant.ui.theme.NiraBlack
import com.nira.assistant.ui.theme.NiraBorder
import com.nira.assistant.ui.theme.NiraEmerald
import com.nira.assistant.ui.theme.NiraRed
import com.nira.assistant.ui.theme.NiraSurface
import com.nira.assistant.ui.theme.NiraTextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAbout: () -> Unit
) {
    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("সেটিংস") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsMenuCard("AI Provider সেটিংস", "Gemini, Groq এবং OpenAI API Key ও মডেল পরিচালনা", onOpenProviders)
            SettingsMenuCard("ভয়েস ও ভাষা সেটিংস", "বাংলা কণ্ঠস্বর, স্পিচ স্পিড ও কনটিনিউয়াস সেশন", onOpenVoice)
            SettingsMenuCard("Permissions গাইড", "মাইক্রোফোন, নোটিফিকেশন ও ব্রাউজার Accessibility অনুমতি", onOpenPermissions)
            SettingsMenuCard("Privacy ও নিরাপত্তা", "অন-ডিভাইস Keystore ও ক্লাউড-মুক্ত মেমোরি ব্যাখ্যা", onOpenPrivacy)
            SettingsMenuCard("NIRA সম্পর্কে", "সংস্করণ, অফলাইন সক্ষমতা ও Redmi Note অপটিমাইজেশন", onOpenAbout)
        }
    }
}

@Composable
private fun SettingsMenuCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NiraSurface),
        border = BorderStroke(1.dp, NiraBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderSettingsScreen(
    viewModel: NiraViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val statuses by viewModel.providerStatuses.collectAsState()
    val testResults by viewModel.testResults.collectAsState()
    val banner by viewModel.bannerMessage.collectAsState()

    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("AI Provider সেটিংস") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!banner.isNullOrBlank()) {
                Text(banner ?: "", color = NiraEmerald, style = MaterialTheme.typography.bodyMedium)
            }

            statuses.forEach { st ->
                var apiKey by remember(st.type) { mutableStateOf(viewModel.getSavedKey(st.type)) }
                var modelId by remember(st.type) { mutableStateOf(st.modelId) }
                var showSecret by remember { mutableStateOf(false) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = NiraSurface),
                    border = BorderStroke(
                        1.dp,
                        if (settings.activeProvider == st.type) NiraEmerald else NiraBorder
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = settings.activeProvider == st.type,
                                    enabled = st.enabled,
                                    onClick = { viewModel.setDefaultProvider(st.type) }
                                )
                                Column {
                                    Text(st.type.bengaliName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (st.hasKey) "Key সংরক্ষিত আছে" else "Key সেট করা নেই",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (st.hasKey) NiraEmerald else NiraTextMuted
                                    )
                                }
                            }
                        }

                        if (st.type == AiProviderType.OPENAI) {
                            Text(
                                "সতর্কতা: OpenAI-এ খরচ হতে পারে। এটি কখনোই স্বয়ংক্রিয়ভাবে চালু হবে না।",
                                style = MaterialTheme.typography.labelMedium,
                                color = NiraAmber
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("OpenAI ব্যবহারের অনুমতি দিন", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = st.enabled,
                                    onCheckedChange = { viewModel.setOpenAiEnabled(it) }
                                )
                            }
                        }

                        ApiKeyField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = "${st.type.displayName} API Key",
                            showSecret = showSecret,
                            onToggleSecret = { showSecret = !showSecret }
                        )

                        OutlinedTextField(
                            value = modelId,
                            onValueChange = { modelId = it },
                            label = { Text("Model Identifier") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.saveProviderConfig(st.type, apiKey, modelId) },
                                colors = ButtonDefaults.buttonColors(containerColor = NiraEmerald, contentColor = NiraBlack)
                            ) {
                                Text("Save")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveProviderConfig(st.type, apiKey, modelId)
                                    viewModel.testProviderConnection(st.type, apiKey, modelId)
                                }
                            ) {
                                Text("Test Connection")
                            }
                            if (st.hasKey) {
                                TextButton(onClick = {
                                    apiKey = ""
                                    viewModel.removeProviderKey(st.type)
                                }) {
                                    Text("মুছুন", color = NiraRed)
                                }
                            }
                        }

                        testResults[st.type]?.let { res ->
                            Text(
                                res.messageBn,
                                color = if (res.success) NiraEmerald else NiraAmber,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsScreen(
    viewModel: NiraViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val voices by viewModel.speechManager.availableVoices.collectAsState()

    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("ভয়েস সেটিংস") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = NiraSurface),
                border = BorderStroke(1.dp, NiraBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("উত্তর পড়ে শোনান (TTS)", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.autoSpeakReplies,
                            onCheckedChange = { viewModel.updateAutoSpeak(it) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("কনটিনিউয়াস ভয়েস সেশন", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "সেশন চলাকালে দৃশ্যমান নোটিফিকেশন দেখা যাবে এবং যেকোনো সময় বন্ধ করা যাবে।",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Switch(
                            checked = settings.continuousVoiceSession,
                            onCheckedChange = { viewModel.updateContinuousVoice(it) }
                        )
                    }

                    HorizontalDivider(color = NiraBorder)

                    Text("কথা বলার গতি (${String.format("%.2fx", settings.speechRate)})", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = settings.speechRate,
                        onValueChange = { viewModel.updateSpeechRate(it) },
                        valueRange = 0.65f..1.5f
                    )

                    Text("কণ্ঠের সুর (${String.format("%.2f", settings.speechPitch)})", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = settings.speechPitch,
                        onValueChange = { viewModel.updateSpeechPitch(it) },
                        valueRange = 0.75f..1.35f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.updatePreferredLanguage("bn-BD") }) {
                            Text(if (settings.preferredLanguage == "bn-BD") "বাংলা (সক্রিয়)" else "বাংলা")
                        }
                        OutlinedButton(onClick = { viewModel.updatePreferredLanguage("en-US") }) {
                            Text(if (settings.preferredLanguage == "en-US") "English (সক্রিয়)" else "English")
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.speechManager.speak(
                                text = "নমস্কার, আমি নীরা। আপনার কাজ সহজ করতে আমি প্রস্তুত।",
                                rate = settings.speechRate,
                                pitch = settings.speechPitch,
                                preferredVoiceName = settings.preferredVoiceName
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NiraEmerald, contentColor = NiraBlack)
                    ) {
                        Text("কণ্ঠ পরীক্ষা করুন")
                    }
                }
            }

            if (voices.isNotEmpty()) {
                Text("ডিভাইসে উপলব্ধ ভয়েস", style = MaterialTheme.typography.titleMedium)
                voices.take(12).forEach { v ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updatePreferredVoice(v.name) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.preferredVoiceName == v.name,
                            onClick = { viewModel.updatePreferredVoice(v.name) }
                        )
                        Column {
                            Text(v.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${v.localeTag}${if (v.isFemaleHint) " · নারী কণ্ঠ" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NiraEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsGuideScreen(
    viewModel: NiraViewModel,
    onBack: () -> Unit
) {
    val accessibilityEnabled = viewModel.isAccessibilityEnabled()

    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("Permissions গাইড") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuideCard(
                title = "১. মাইক্রোফোন (Microphone)",
                body = "কেবল আপনি যখন ভয়েস বাটনে চাপ দেন তখনই NIRA আপনার কথা শোনার জন্য মাইক্রোফোন অনুমতি চায়। পটভূমিতে লুকিয়ে কখনো শোনে না।"
            )
            GuideCard(
                title = "২. নোটিফিকেশন ও ফোরগ্রাউন্ড সেবা",
                body = "কনটিনিউয়াস ভয়েস সেশন চালু থাকলে অ্যান্ড্রয়েডের নিয়ম অনুযায়ী একটি দৃশ্যমান নোটিফিকেশন দেখায়, যাতে আপনি যেকোনো সময় বন্ধ করতে পারেন।"
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = NiraSurface),
                border = BorderStroke(1.dp, NiraBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("৩. ব্রাউজার রিডিং (Accessibility Service — ঐচ্ছিক)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "অবস্থা: ${if (accessibilityEnabled) "চালু আছে" else "বন্ধ আছে"}",
                        color = if (accessibilityEnabled) NiraEmerald else NiraAmber,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        "আপনার ডিফল্ট ব্রাউজারে খোলা ওয়েবপেজের শিরোনাম ও দৃশ্যমান লেখা পড়তে এটি সাহায্য করে। লগইন ফর্ম, পাসওয়ার্ড বা CAPTCHA কখনো পড়া বা অতিক্রম করা হয় না।",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { viewModel.openAccessibilitySettings() },
                        colors = ButtonDefaults.buttonColors(containerColor = NiraEmerald, contentColor = NiraBlack)
                    ) {
                        Text("Android Accessibility Settings খুলুন")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySecurityScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("Privacy ও নিরাপত্তা") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuideCard(
                title = "সম্পূর্ণ স্থানীয় মেমোরি (No-Cloud)",
                body = "আপনার কথোপকথনের ইতিহাস ও ব্যক্তিগত মেমোরি কেবল আপনার ফোনের অভ্যন্তরীণ Room SQLite ডাটাবেসে সংরক্ষিত থাকে। NIRA কোনো ক্লাউড ডাটাবেস, Firebase, বিজ্ঞাপন SDK বা লুকানো অ্যানালিটিক্স ব্যবহার করে না।"
            )
            GuideCard(
                title = "API Key এনক্রিপশন ও সৎ নিরাপত্তা ব্যাখ্যা",
                body = "আপনার Gemini, Groq বা OpenAI Key ফোনের Android Keystore (AES-256-GCM) দিয়ে এনক্রিপ্ট করে রাখা হয়। তবে যেহেতু কোনো ব্যাকএন্ড সার্ভার নেই এবং সরাসরি ফোন থেকে API কল করা হয়, তাই ফোনটি কম্প্রোমাইজড হলে ক্লায়েন্ট-সাইডে থাকা Key বের হওয়া সম্পূর্ণ অসম্ভব করা যায় না। কেবল আপনার প্রম্পট ও প্রাসঙ্গিক নির্বাচিত মেমোরি নির্বাচিত AI প্রোভাইডারের কাছে পাঠানো হয়।"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = NiraBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NiraBlack),
                title = { Text("NIRA সম্পর্কে") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরুন")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuideCard(
                title = "NIRA — Personal AI Assistant (v1.0.0)",
                body = "Redmi Note (Android 12, ৪ জিবি র‍্যাম) ফোনের জন্য হালকা, দ্রুত ও বাংলা-প্রথম নকশায় নির্মিত।"
            )
            GuideCard(
                title = "অফলাইন ও অনলাইন সক্ষমতা",
                body = "অফলাইনে: সংরক্ষিত মেমোরি খোঁজা, ইতিহাস পড়া, মেমোরি সম্পাদনা এবং JSON ব্যাকআপ এক্সপোর্ট/ইমপোর্ট কাজ করে।\nঅনলাইনে: Gemini/Groq/OpenAI উত্তর, সাম্প্রতিক সংবাদ বিশ্লেষণ এবং ডিফল্ট ব্রাউজারে অনুসন্ধান কাজ করে।"
            )
        }
    }
}

@Composable
private fun GuideCard(title: String, body: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NiraSurface),
        border = BorderStroke(1.dp, NiraBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
