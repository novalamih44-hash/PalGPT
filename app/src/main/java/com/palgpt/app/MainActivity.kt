package com.palgpt.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.palgpt.app.data.Store
import com.palgpt.app.ui.ChatScreen
import com.palgpt.app.ui.ChatViewModel
import com.palgpt.app.ui.theme.PALGPTTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Root() }
    }
}

@Composable
fun Root() {
    val ctx = LocalContext.current.applicationContext
    val vm: ChatViewModel = viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(ctx, Store(ctx)) as T
        }
    })
    PALGPTTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            ChatScreen(vm)
        }
    }
}
