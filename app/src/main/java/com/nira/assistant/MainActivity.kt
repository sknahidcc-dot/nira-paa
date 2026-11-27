package com.nira.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nira.assistant.ui.NiraViewModel
import com.nira.assistant.ui.navigation.NiraNavHost
import com.nira.assistant.ui.theme.NiraBlack
import com.nira.assistant.ui.theme.NiraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NiraTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = NiraBlack) {
                    val vm: NiraViewModel = viewModel()
                    NiraNavHost(viewModel = vm)
                }
            }
        }
    }
}
