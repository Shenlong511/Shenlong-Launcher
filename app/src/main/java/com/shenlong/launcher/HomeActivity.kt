package com.shenlong.launcher

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.app.ActivityManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class HomeActivity : ComponentActivity(), HomeActions {

    private lateinit var state: LauncherState
    private var bgView: BackgroundView? = null
    private val main = Handler(Looper.getMainLooper())
    private var receiverRegistered = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            reloadApps()
        }
    }

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onFilePicked(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = LauncherState(Prefs(this))
        val actions: HomeActions = this
        setContent { HomeScreen(state, actions) }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiverRegistered = true
        reloadApps()
    }

    override fun onStop() {
        if (receiverRegistered) {
            unregisterReceiver(packageReceiver)
            receiverRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        state.refreshNetwork(this)
        bgView?.resume()
    }

    override fun onPause() {
        bgView?.pause()
        super.onPause()
    }

    private fun reloadApps() {
        Thread {
            val list = AppRepo.load(this)
            main.post {
                if (isFinishing || isDestroyed) return@post
                state.apps = list
            }
        }.start()
    }

    // ---------------- HomeActions ----------------

    override fun registerBackground(view: BackgroundView) {
        bgView = view
    }

    override fun launch(app: AppEntry) {
        try {
            val i = Intent(Intent.ACTION_MAIN).apply {
                component = app.component
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            startActivity(i)
            state.addRecent(app.pkg)
        } catch (_: Exception) {
            toast(getString(R.string.cannot_open))
        }
    }

    override fun appInfo(app: AppEntry) =
        safeStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")))

    override fun uninstall(app: AppEntry) =
        safeStart(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")))

    override fun pickFile() {
        try {
            picker.launch(arrayOf("image/*", "video/*"))
        } catch (_: ActivityNotFoundException) {
            // Muchos Android TV / TV Box no traen selector de archivos
            toast(getString(R.string.no_picker))
        }
    }

    private fun onFilePicked(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
            // algunos proveedores no permiten permiso persistente
        }
        val type = contentResolver.getType(uri) ?: ""
        state.setBackground(
            if (type.startsWith("video")) Prefs.BG_VIDEO else Prefs.BG_IMAGE,
            uri.toString()
        )
    }

    override fun freeMemory() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var count = 0
        for (ai in packageManager.getInstalledApplications(0)) {
            if (ai.packageName == packageName) continue
            if (ai.flags and ApplicationInfo.FLAG_SYSTEM != 0) continue
            try {
                am.killBackgroundProcesses(ai.packageName)
                count++
            } catch (_: Exception) {
            }
        }
        toast(getString(R.string.killed, count))
    }

    override fun openDefaultLauncherSettings() = safeStart(Intent(Settings.ACTION_HOME_SETTINGS))
    override fun openWifiSettings() = safeStart(Intent(Settings.ACTION_WIFI_SETTINGS))
    override fun openSystemSettings() = safeStart(Intent(Settings.ACTION_SETTINGS))

    private fun safeStart(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.cannot_open))
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
