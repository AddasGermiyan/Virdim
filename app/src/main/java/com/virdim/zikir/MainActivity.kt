package com.virdim.zikir

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.data.AppTheme
import com.virdim.zikir.ui.AppNavigation
import com.virdim.zikir.ui.theme.VirdimTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as ZikirApp).container

    /** Uygulama açıkken gece yarısı geçilirse günlük durum tazelenir. */
    private val dayReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = container.repository.refreshDay()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.theme) {
                val style = if (settings.theme == AppTheme.DARK) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            VirdimTheme(settings.theme) {
                AppNavigation(container)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
        }
        ContextCompat.registerReceiver(this, dayReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        container.repository.refreshDay()
    }

    override fun onStop() {
        unregisterReceiver(dayReceiver)
        super.onStop()
    }
}
