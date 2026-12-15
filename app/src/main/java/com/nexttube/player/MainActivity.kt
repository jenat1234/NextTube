package com.nexttube.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.nexttube.player.ui.NextTubeApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    private var hasMediaPermission by mutableStateOf(false)
    private var isInPipModeState by mutableStateOf(false)
    private var externalVideoUri by mutableStateOf<Uri?>(null)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasMediaPermission = checkMediaPermission()
        if (hasMediaPermission) {
            (application as NextTubeApplication).container.videoRepository.triggerRefresh()
        }
    }

    private val openVideoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            externalVideoUri = uri
        }
    }

    private val openSubtitleLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            (application as NextTubeApplication).container.playerManager.addExternalSubtitle(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        hasMediaPermission = checkMediaPermission()
        if (!hasMediaPermission) {
            requestMediaPermissions()
        }

        handleIncomingIntent(intent)

        val container = (application as NextTubeApplication).container

        setContent {
            NextTubeApp(
                container = container,
                hasMediaPermission = hasMediaPermission,
                isInPipMode = isInPipModeState,
                externalVideoToPlay = externalVideoUri,
                onConsumeExternalVideo = { externalVideoUri = null },
                onRequestPermission = { requestMediaPermissions() },
                onOpenFilePicker = { openVideoLauncher.launch(arrayOf("video/*")) },
                onPickExternalSubtitle = {
                    openSubtitleLauncher.launch(arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*"))
                },
                onEnterPip = { enterPipIfSupported() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        hasMediaPermission = checkMediaPermission()
        if (hasMediaPermission) {
            (application as NextTubeApplication).container.videoRepository.triggerRefresh()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            externalVideoUri = intent.data
        }
    }

    private fun checkMediaPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestMediaPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_VIDEO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val container = (application as NextTubeApplication).container
        val state = container.playerManager.uiState.value
        val pipEnabled = runBlocking { container.settingsDataStore.settingsFlow.first().background.pipEnabled }
        if (pipEnabled && state.isPlaying && !state.isAudioOnlyMode) {
            enterPipIfSupported()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun enterPipIfSupported() {
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            val state = (application as NextTubeApplication).container.playerManager.uiState.value
            val w = state.videoWidth.takeIf { it > 0 } ?: 16
            val h = state.videoHeight.takeIf { it > 0 } ?: 9
            val ratio = Rational(w, h)
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(ratio)
                .build()
            enterPictureInPictureMode(params)
        }
    }
}
