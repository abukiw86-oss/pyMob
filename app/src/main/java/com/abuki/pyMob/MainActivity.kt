package com.abuki.pyMob

import android.Manifest
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.abuki.pyMob.ui.IdeScreen
import com.abuki.pyMob.ui.theme.PyMobTheme
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

class MainActivity : ComponentActivity() {
    private val ideViewModel: IdeViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* Imports and external opens use SAF, so a denial is not fatal. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Lets the editor be inspected from chrome://inspect in debug builds.
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            PyMobTheme {
                IdeScreen(ideViewModel)
            }
        }
        requestStorageAccess()
        handleOpenIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenIntent(intent)
    }

    /**
     * A file manager or another app can hand PyMob a `.py` document through
     * ACTION_VIEW/EDIT or a share sheet. The ViewModel copies it into the
     * local "Opened Files" project while the temporary URI grant is valid.
     */
    private fun handleOpenIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (
            action != Intent.ACTION_VIEW &&
            action != Intent.ACTION_EDIT &&
            action != Intent.ACTION_SEND
        ) {
            return
        }
        @Suppress("DEPRECATION")
        val stream: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM)
        val uri = intent.data ?: stream ?: return
        ideViewModel.openExternalFile(uri)
    }

    private fun requestStorageAccess() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            val read = Manifest.permission.READ_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, read) != PackageManager.PERMISSION_GRANTED) {
                needed += read
            }
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            val write = Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, write) != PackageManager.PERMISSION_GRANTED) {
                needed += write
            }
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }
}
