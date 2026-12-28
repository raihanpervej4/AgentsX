package com.raihan.aiagent

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.raihan.aiagent.ui.RaihanRootApp
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.state.MainViewModelFactory
import com.raihan.aiagent.ui.theme.RaihanTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as RaihanApp
        viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(app.container)
        )[MainViewModel::class.java]

        handleDeepLink(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            RaihanTheme(themeMode = settings.themeMode) {
                RaihanRootApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "raihanai" && data.host == "oauth" && data.path?.startsWith("/github") == true) {
            val code = data.getQueryParameter("code")
            if (!code.isNullOrBlank()) {
                viewModel.completeGitHubOAuth(code)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            (application as RaihanApp).container.voiceManager.release()
        }
    }
}
