package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.runtime.AgentRuntimeBridge
import com.example.ui.SwarmApp
import com.example.ui.theme.SwarmPilotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        AgentRuntimeBridge.loadPersistedTheme(this)

        enableEdgeToEdge()
        setContent {
            val activeTheme by AgentRuntimeBridge.selectedTheme.collectAsStateWithLifecycle()
            SwarmPilotTheme(themeOption = activeTheme) {
                SwarmApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}
