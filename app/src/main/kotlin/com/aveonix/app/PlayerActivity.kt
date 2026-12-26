package com.aveonix.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aveonix.app.ui.actions.PlayerOverlay
import androidx.lifecycle.Lifecycle
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.AveonixTheme
import com.aveonix.app.ui.video.VideoScreen

/**
 * The full-screen video player, in a task of its own. Picture-in-Picture then takes only
 * the player, and the rest of the app stays in Recents.
 */
class PlayerActivity : ComponentActivity() {
    private var handedOver = false
    private var inPictureInPicture by mutableStateOf(false)

    companion object {
        /** The main screen's model, so both screens drive the same player. */
        var shared: AveonixViewModel? = null
        /** True while the player covers the app, so that this does not count as leaving it. */
        var showing = false
            private set
        var pip = false
            private set
        /** Moves the main screen behind the home screen, so Picture-in-Picture never sits over our own app. */
        var sendAppBack: (() -> Unit)? = null
        /** Brings the main window forward when asked from the full screen player. */
        fun sendAppFront(context: android.content.Context) {
            if (showing) context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            )
        }

        /** Android reports the mode late, after the main screen may already have woken. */
        fun enteredPictureInPicture() {
            pip = true
            showing = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val model = shared
        if (model == null) {
            finishAndRemoveTask()
            return
        }
        enableEdgeToEdge()
        showing = true
        addOnPictureInPictureModeChangedListener { inPictureInPicture = it.isInPictureInPictureMode }
        addOnPictureInPictureModeChangedListener {
            pip = it.isInPictureInPictureMode
            showing = !pip
            // Leaving the small window while stopped means it was dismissed.
            if (!pip && !model.video.floating && lifecycle.currentState == Lifecycle.State.CREATED) {
                model.video.close()
                finishAndRemoveTask()
            }
        }
        setContent {
            AveonixTheme(true, true) {
                CompositionLocalProvider(LocalReducedMotion provides model.reduceMotion) {
                    val video = model.video
                    LaunchedEffect(video.current == null, video.floating, model.lock.locked) {
                        if (video.current == null || model.lock.locked) finishAndRemoveTask()
                        else if (video.floating) {
                            // Not a "user is leaving" moment, so it must not start Picture-in-Picture.
                            startActivity(Intent(this@PlayerActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION))
                            handedOver = true
                            finishAndRemoveTask()
                        }
                    }
                    if (!video.floating) {
                        VideoScreen(model)
                        // Too small for questions once it is Picture-in-Picture.
                        if (!inPictureInPicture) PlayerOverlay(model)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        showing = !isInPictureInPictureMode
    }

    override fun onPause() {
        if (isInPictureInPictureMode) enteredPictureInPicture()
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        showing = false
        if (!isFinishing) shared?.lock?.leave()
    }

    override fun onDestroy() {
        // Swiped away from Recents: stop the video with it.
        if (isFinishing && !handedOver) shared?.video?.let { if (!it.floating) it.close() }
        pip = false
        showing = false
        super.onDestroy()
    }
}
