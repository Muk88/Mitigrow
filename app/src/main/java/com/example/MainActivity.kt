package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.configureAppCheck
import com.example.reminders.EcoReminderReceiver
import com.example.ui.MitiGrowApp
import com.example.ui.theme.MitiGrowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        EcoReminderReceiver.ensureNotificationChannel(this)
        enableEdgeToEdge()

        setContent {
            MitiGrowTheme {
                MitiGrowApp()
            }
        }
    }
}
