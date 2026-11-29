package dev.clipy.nutnut

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.clipy.nutnut.service.AgentForegroundService
import dev.clipy.nutnut.ui.NutNutRoot

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withTraditionalChinese())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF000080.toInt()),
            navigationBarStyle = SystemBarStyle.light(0xFFC0C0C0.toInt(), 0xFFC0C0C0.toInt()),
        )
        publishSession(intent)
        setContent { NutNutRoot() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        publishSession(intent)
    }

    private fun publishSession(intent: Intent?) {
        val id = intent?.getStringExtra(AgentForegroundService.EXTRA_SESSION_ID) ?: return
        intent.removeExtra(AgentForegroundService.EXTRA_SESSION_ID)
        (application as NutNutApp).container.openSession.value = id
    }
}
