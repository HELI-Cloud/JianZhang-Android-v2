package com.jianzhang.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            JianZhangRoot()
        }
    }

    override fun onStop() {
        super.onStop()
        LedgerWidgets.refresh(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_QUICK_EXPENSE) {
            NavigationRequests.request("quick_expense")
            return
        }
        val data = intent?.data ?: return
        if (data.scheme != getString(R.string.open_scheme) || !data.isHierarchical) return
        data.getQueryParameter("target")?.takeIf { it.isNotBlank() }?.let(NavigationRequests::request)
    }

    companion object {
        const val ACTION_QUICK_EXPENSE = "com.jianzhang.app.action.QUICK_EXPENSE"
    }
}