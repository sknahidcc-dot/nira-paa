package com.nira.assistant.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.nira.assistant.data.model.AgentStatus
import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.ui.NiraViewModel
import com.nira.assistant.ui.components.NiraOrb
import com.nira.assistant.ui.theme.NiraAmber
import com.nira.assistant.ui.theme.NiraBlack
import com.nira.assistant.ui.theme.NiraBorder
import com.nira.assistant.ui.theme.NiraEmerald
import com.nira.assistant.ui.theme.NiraSurface
import com.nira.assistant.ui.theme.NiraTextMuted
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onboardingCompleted: Boolean,
    onNavigateNext: (Boolean) -> Unit
) {
    LaunchedEffect(onboardingCompleted) {
        delay(900)
        onNavigateNext(onboardingCompleted)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NiraBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            NiraOrb(status = AgentStatus.THINKING, size = 104.dp)
            Text("NIRA", style = MaterialTheme.typography.headlineMedium)
            Text(
                "ব্যক্তিগত স্বয়ংক্রিয় AI সহকারী",
                style = MaterialTheme.typography.bodyMedium,
                color = NiraTextMuted
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    viewModel: NiraViewModel,
    onFinish: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val testResults by viewModel.testResults.collectAsState()

    var step by remember { mutableIntStateOf(1) }
    var geminiKey by remember { mutableStateOf(viewModel.getSavedKey(AiProviderType.GEMINI)) }
    var groqKey by remember { mutableStateOf(viewModel.getSavedKey(AiProviderType.GROQ)) }
    var openAiKey by remember { mutableStateOf(viewModel.getSavedKey(AiProviderType.OPENAI)) }
    var openAiOptIn by remember { mutableStateOf(false) }
    var showSecret by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NiraBlack)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ধাপ $step / ৬", style = MaterialTheme.typography.labelMedium, color = NiraEmerald)
            TextButton(onClick = {
                viewModel.completeOnboarding()
                onFinish()
            }) {
                Text("পরে সেট করব", color = NiraTextMuted)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = NiraSurface),
            border = BorderStroke(1.dp, NiraBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    1 -> {
                        Text("১. Google Gemini API Key যোগ করুন", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "NIRA-র ডিফল্ট ও ফ্রি-টিয়ার বান্ধব প্রধান AI হিসেবে Gemini ব্যবহার করা হয়। আপনার নিজের Key এখানে দিন—এটি ফোনের Keystore-এ এনক্রিপ্টেড হয়ে থাকবে।",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        ApiKeyField(
                            value = geminiKey,
                            onValueChange = { geminiKey = it },
                            label = "Gemini API Key",
                            showSecret = showSecret,
                            onToggleSecret = { showSecret = !showSecret }
                        )
                    }
                    2 -> {
                        Text("২. Groq API Key যোগ করুন (বিকল্প)", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Gemini-এর দৈনিক ফ্রি সীমা শেষ হলে বা দ্রুত উত্তরের জন্য বিকল্প ফ্রি প্রোভাইডার হিসেবে Groq Key যোগ করে রাখতে পারেন।",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        ApiKeyField(
                            value = groqKey,
                            onValueChange = { groqKey = it },
                            label = "Groq API Key",
                            showSecret = showSecret,
                            onToggleSecret = { showSecret = !showSecret }
                        )
                    }
                    3 -> {
                        Text("৩. OpenAI API Key (ঐচ্ছিক)", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "সতর্কতা: OpenAI ব্যবহারে খরচ হতে পারে। তাই এটি ডিফল্টভাবে বন্ধ থাকে। কেবল নিজ দায়িত্বে চালু করলেই এটি ব্যবহার হবে।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NiraAmber
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("OpenAI সক্রিয় করুন", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = openAiOptIn, onCheckedChange = {
                                openAiOptIn = it
                                viewModel.setOpenAiEnabled(it)
                            })
                        }
                        if (openAiOptIn) {
                            ApiKeyField(
                                value = openAiKey,
                                onValueChange = { openAiKey = it },
                                label = "OpenAI API Key",
                                showSecret = showSecret,
                                onToggleSecret = { showSecret = !showSecret }
                            )
                        }
                    }
                    4 -> {
                        Text("৪. ডিফল্ট AI Provider বেছে নিন", style = MaterialTheme.typography.titleLarge)
                        AiProviderType.entries.forEach { provider ->
                            val enabled = provider != AiProviderType.OPENAI || openAiOptIn
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.activeProvider == provider,
                                    enabled = enabled,
                                    onClick = { viewModel.setDefaultProvider(provider) }
                                )
                                Column {
                                    Text(provider.bengaliName, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "মডেল: ${provider.defaultModel}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                    5 -> {
                        val selected = settings.activeProvider
                        val keyToTest = when (selected) {
                            AiProviderType.GEMINI -> geminiKey
                            AiProviderType.GROQ -> groqKey
                            AiProviderType.OPENAI -> openAiKey
                        }
                        Text("৫. সংযোগ পরীক্ষা করুন", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "নির্বাচিত প্রোভাইডার (${selected.displayName}) ঠিকমতো কাজ করছে কিনা এখনই যাচাই করুন।",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = {
                                viewModel.saveProviderConfig(selected, keyToTest, selected.defaultModel)
                                viewModel.testProviderConnection(selected, keyToTest, selected.defaultModel)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NiraEmerald, contentColor = NiraBlack)
                        ) {
                            Text("Test Connection")
                        }
                        testResults[selected]?.let { res ->
                            Text(
                                res.messageBn,
                                color = if (res.success) NiraEmerald else NiraAmber,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    6 -> {
                        Text("৬. NIRA প্রস্তুত!", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "আপনার সব স্মৃতি ও কথোপকথন কেবল এই ফোনেই সংরক্ষিত থাকবে—কোনো ক্লাউড অ্যাকাউন্ট বা সার্ভারে নয়। আপনি যেকোনো সময় Settings থেকে Key পরিবর্তন করতে পারবেন।",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (step > 1) {
                OutlinedButton(onClick = { step-- }) {
                    Text("পেছনে")
                }
            } else {
                Spacer(modifier = Modifier)
            }

            Button(
                onClick = {
                    when (step) {
                        1 -> viewModel.saveProviderConfig(AiProviderType.GEMINI, geminiKey, AiProviderType.GEMINI.defaultModel)
                        2 -> viewModel.saveProviderConfig(AiProviderType.GROQ, groqKey, AiProviderType.GROQ.defaultModel)
                        3 -> if (openAiOptIn) viewModel.saveProviderConfig(AiProviderType.OPENAI, openAiKey, AiProviderType.OPENAI.defaultModel)
                    }
                    if (step < 6) {
                        step++
                    } else {
                        viewModel.completeOnboarding()
                        onFinish()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NiraEmerald, contentColor = NiraBlack)
            ) {
                Text(if (step < 6) "পরবর্তী" else "শুরু করুন")
            }
        }
    }
}

@Composable
fun ApiKeyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    showSecret: Boolean,
    onToggleSecret: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleSecret) {
                Icon(
                    imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "Key দেখান বা লুকান"
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}
