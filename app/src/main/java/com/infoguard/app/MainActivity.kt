package com.infoguard.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import com.infoguard.app.core.ui.theme.InfoGuardTheme

class MainActivity : FragmentActivity() {

    private var pendingDocumentId by mutableStateOf<String?>(null)
    private var sharedImageUri by mutableStateOf<Uri?>(null)
    private var openCapture by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        readIntent(intent)

        setContent {
            InfoGuardTheme {
                InfoGuardApp(
                    openDocumentId = pendingDocumentId,
                    onDocumentOpened = { pendingDocumentId = null },
                    sharedImageUri = sharedImageUri,
                    onSharedConsumed = { sharedImageUri = null },
                    openCapture = openCapture,
                    onCaptureOpened = { openCapture = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        if (intent == null) return
        pendingDocumentId = intent.getStringExtra("documentId")
        openCapture = intent.action == ACTION_SHORTCUT_CAPTURE
        sharedImageUri = if (intent.action == Intent.ACTION_SEND) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            null
        }
    }

    companion object {
        private const val ACTION_SHORTCUT_CAPTURE = "com.infoguard.app.SHORTCUT_CAPTURE"
    }
}
