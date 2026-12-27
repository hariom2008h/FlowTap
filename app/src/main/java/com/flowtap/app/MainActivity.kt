package com.flowtap.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtap.app.ui.FlowTapApp
import com.flowtap.app.ui.FlowViewModel
import com.flowtap.app.ui.theme.FlowTapTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedText = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        } else ""

        setContent {
            val vm: FlowViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            FlowTapTheme(themeMode = state.themeMode) {
                FlowTapApp(viewModel = vm, incomingSharedText = sharedText)
            }
        }
    }
}
