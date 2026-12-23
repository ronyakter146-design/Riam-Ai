package com.riam.ai

import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF6A12FF))) {
                val vm: ChatViewModel = viewModel()
                var screen by rememberSaveable { mutableStateOf("home") }
                BackHandler(screen != "home") { screen = "home" }
                val go: (String) -> Unit = { screen = it }
                when (screen) {
                    "model" -> ModelScreen(vm, go)
                    "chat" -> ChatScreen(vm, go)
                    else -> HomeScreen(vm, go)
                }
            }
        }
    }
}
