package com.aveonix.app

import android.net.Uri
import androidx.core.content.IntentCompat
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import com.aveonix.app.data.Preferences
import com.aveonix.app.data.ThemeMode
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.aveonix.app.ui.AveonixApp

class MainActivity : ComponentActivity() {
    private val model: AveonixViewModel by viewModels()

    override fun onDestroy() {
        if (isFinishing) {
            PlayerActivity.shared = null
            PlayerActivity.sendAppBack = null
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent?) {
        Shortcuts.from(intent)?.let { model.shortcut = it }
        if (intent?.action == Intent.ACTION_VIEW) model.incoming = intent.data
        if (intent?.action == Intent.ACTION_SEND) {
            model.shared = listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        }
        if (intent?.action == Intent.ACTION_SEND_MULTIPLE) {
            model.shared = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        }
        if (intent?.action == PlaybackService.OPEN_PLAYER) Player.get(this).let { if (it.current != null) it.openRequest = true }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlayerActivity.shared = model
        PlayerActivity.sendAppBack = { moveTaskToBack(true) }
        enableEdgeToEdge()
        // The window behind the app follows the chosen theme, not the phone's.
        val back = when (Preferences(this).themeMode) {
            ThemeMode.LIGHT -> 0xFFF2F3F7
            ThemeMode.DARK -> 0xFF1E1F28
            ThemeMode.BLACK -> 0xFF000000
        }
        window.setBackgroundDrawable(ColorDrawable(back.toInt()))
        val coldStart = savedInstanceState == null
        if (coldStart) receive(intent)
        Shortcuts.publish(this)
        setContent { AveonixApp(playIntro = coldStart) }
    }
}
