package com.example.feeder.utils

import android.app.Activity
import android.app.Dialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.feeder.BuildConfig
import com.example.feeder.R
import com.example.feeder.databinding.DialogAppUpdateBinding
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import java.io.File


object AppUpdateChecker {

    private const val TAG = "AppUpdateChecker"
    private const val APK_NAME = "PhiTech_App_update.apk"
    private const val FETCH_TIMEOUT_SECONDS = 10L
    private const val FALLBACK_TIMEOUT_MS = 10500L
    private const val RECHECK_THROTTLE_MS = 30_000L

    private const val KEY_LATEST_VERSION_CODE = "latest_version_code"
    private const val KEY_LATEST_VERSION_NAME = "latest_version_name"
    private const val KEY_APK_URL = "apk_url"
    private const val KEY_FORCE_UPDATE = "force_update"
    private const val KEY_RELEASE_NOTES = "release_notes"

    private var updateDialog: Dialog? = null
    private var skippedVersion: Long = 0
    private var downloadId: Long = -1
    private var activeReceiver: BroadcastReceiver? = null
    private var lastFetchAttemptMs: Long = 0L


    @JvmStatic
    @JvmOverloads
    fun check(activity: Activity, onProceed: (() -> Unit)? = null) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (updateDialog?.isShowing == true) return

        if (!ensureFirebaseInitialized(activity)) {
            Log.w(TAG, "FirebaseApp is not initialized (missing google-services.json). Skipping update check.")
            onProceed?.invoke()
            return
        }

        val now = System.currentTimeMillis()
        if (onProceed == null && lastFetchAttemptMs > 0L && (now - lastFetchAttemptMs) < RECHECK_THROTTLE_MS) {
            return
        }
        lastFetchAttemptMs = now

        val remoteConfig = FirebaseRemoteConfig.getInstance()
        val configSettings = FirebaseRemoteConfigSettings.Builder()

            .setMinimumFetchIntervalInSeconds(0L)
            .setFetchTimeoutInSeconds(FETCH_TIMEOUT_SECONDS)
            .build()

        val handler = Handler(Looper.getMainLooper())
        var handled = false

        if (activity is AppCompatActivity) {
            activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    handled = true
                    handler.removeCallbacksAndMessages(null)
                    unregisterActiveReceiver(activity.applicationContext)
                    dismissUpdateDialog()
                    owner.lifecycle.removeObserver(this)
                }
            })
        }

        val finishCheck: () -> Unit = {
            if (!handled && !activity.isFinishing && !activity.isDestroyed) {
                handled = true
                handler.removeCallbacksAndMessages(null)
                evaluateRemoteConfig(activity, remoteConfig, onProceed)
            }
        }

        if (!CheckInternetConnection.isNetworkAvailable(activity)) {
            remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)
                .addOnCompleteListener(activity) {
                    finishCheck()
                }
            return
        }

        handler.postDelayed({
            Log.w(TAG, "Remote Config fetch timed out; falling back to cached/default values.")
            finishCheck()
        }, FALLBACK_TIMEOUT_MS)

        Tasks.whenAllComplete(
            remoteConfig.setConfigSettingsAsync(configSettings),
            remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)
        ).addOnCompleteListener(activity) {
            if (handled) return@addOnCompleteListener
            remoteConfig.fetchAndActivate().addOnCompleteListener(activity) { task ->
                if (!task.isSuccessful) {
                    Log.w(TAG, "Remote Config fetch failed; using cached/default values.", task.exception)
                }
                finishCheck()
            }
        }
    }

    private fun ensureFirebaseInitialized(activity: Activity): Boolean {
        if (FirebaseApp.getApps(activity).isNotEmpty()) return true
        return FirebaseApp.initializeApp(activity) != null
    }

    private fun evaluateRemoteConfig(
        activity: Activity,
        remoteConfig: FirebaseRemoteConfig,
        onProceed: (() -> Unit)?
    ) {
        val latestCode = remoteConfig.getLong(KEY_LATEST_VERSION_CODE)
        val apkUrl = remoteConfig.getString(KEY_APK_URL).trim()
        val forceUpdate = remoteConfig.getBoolean(KEY_FORCE_UPDATE)

        Log.d(
            TAG,
            "installed=${BuildConfig.VERSION_CODE} (${BuildConfig.VERSION_NAME}), latest=$latestCode, force=$forceUpdate, hasUrl=${apkUrl.isNotEmpty()}"
        )

        if (latestCode <= BuildConfig.VERSION_CODE || apkUrl.isEmpty()) {
            onProceed?.invoke()
            return
        }
        if (!forceUpdate && skippedVersion == latestCode) {
            onProceed?.invoke()
            return
        }
        if (activity.isFinishing || activity.isDestroyed) return
        if (updateDialog?.isShowing == true) return

        showUpdateDialog(
            activity = activity,
            latestCode = latestCode,
            versionName = remoteConfig.getString(KEY_LATEST_VERSION_NAME).trim(),
            notes = remoteConfig.getString(KEY_RELEASE_NOTES).trim(),
            apkUrl = apkUrl,
            forceUpdate = forceUpdate,
            onProceed = onProceed
        )
    }

    private fun showUpdateDialog(
        activity: Activity,
        latestCode: Long,
        versionName: String,
        notes: String,
        apkUrl: String,
        forceUpdate: Boolean,
        onProceed: (() -> Unit)?
    ) {
        val binding = DialogAppUpdateBinding.inflate(activity.layoutInflater)
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(binding.root)
        dialog.setCancelable(!forceUpdate)

        val displayVersion = versionName.ifEmpty { latestCode.toString() }
        binding.updateVersionTv.text = "Version $displayVersion  (installed ${BuildConfig.VERSION_NAME})"

        if (notes.isEmpty()) {
            binding.updateNotesTv.visibility = View.GONE
        } else {
            binding.updateNotesTv.visibility = View.VISIBLE
            binding.updateNotesTv.text = notes.replace("\\n", "\n")
        }

        binding.updateLaterBtn.visibility = if (forceUpdate) View.GONE else View.VISIBLE
        binding.updateLaterBtn.setOnClickListener {
            skippedVersion = latestCode
            dismissUpdateDialog()
            onProceed?.invoke()
        }

        dialog.setOnCancelListener {
            if (!forceUpdate) {
                skippedVersion = latestCode
                updateDialog = null
                onProceed?.invoke()
            }
        }

        binding.updateNowBtn.setOnClickListener {
            binding.updateNowBtn.isEnabled = false
            binding.updateNowBtn.text = "Downloading..."
            binding.updateLaterBtn.isEnabled = false
            downloadApk(activity, binding, apkUrl, displayVersion, forceUpdate, onProceed)
        }

        updateDialog = dialog
        dialog.show()

        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val metrics = activity.resources.displayMetrics
            val maxWidth = (340 * metrics.density).toInt()
            val screenWidth = (metrics.widthPixels * 0.90f).toInt()
            window.setLayout(minOf(maxWidth, screenWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun downloadApk(
        activity: Activity,
        binding: DialogAppUpdateBinding,
        apkUrl: String,
        versionName: String,
        forceUpdate: Boolean,
        onProceed: (() -> Unit)?
    ) {
        val appContext = activity.applicationContext
        val downloadsDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val apkFile = File(downloadsDir, APK_NAME)
        if (apkFile.exists()) apkFile.delete()

        val downloadManager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (downloadManager == null) {
            resetUpdateButtons(binding, forceUpdate)
            Toast.makeText(appContext, "Download service unavailable", Toast.LENGTH_LONG).show()
            return
        }

        try {
            val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
                setTitle("PhiTech update $versionName")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                setMimeType("application/vnd.android.package-archive")
                setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, APK_NAME)
            }
            downloadId = downloadManager.enqueue(request)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enqueue APK download", e)
            resetUpdateButtons(binding, forceUpdate)
            Toast.makeText(appContext, "Unable to start update download", Toast.LENGTH_LONG).show()
            return
        }

        unregisterActiveReceiver(appContext)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != downloadId) return
                unregisterActiveReceiver(appContext)

                if (apkFile.exists() && apkFile.length() > 0) {
                    val launchedInstaller = installApk(appContext, apkFile)
                    if (launchedInstaller) {
                        dismissUpdateDialog()
                        if (!forceUpdate) {
                            onProceed?.invoke()
                        }
                    } else if (!activity.isFinishing && !activity.isDestroyed) {
                        resetUpdateButtons(binding, forceUpdate)
                    }
                } else {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        resetUpdateButtons(binding, forceUpdate)
                    }
                    Toast.makeText(appContext, "Update download failed, please try again", Toast.LENGTH_LONG).show()
                }
            }
        }
        activeReceiver = receiver
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    private fun resetUpdateButtons(binding: DialogAppUpdateBinding, forceUpdate: Boolean) {
        binding.updateNowBtn.isEnabled = true
        binding.updateNowBtn.text = "Update"
        binding.updateLaterBtn.isEnabled = !forceUpdate
    }

    private fun installApk(context: Context, apkFile: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(
                context,
                "Allow install from this app, then tap Update again",
                Toast.LENGTH_LONG
            ).show()
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settings)
            return false
        }

        val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(install)
        return true
    }

    private fun unregisterActiveReceiver(appContext: Context) {
        activeReceiver?.let { receiver ->
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: IllegalArgumentException) {
                // Receiver already unregistered
            }
            activeReceiver = null
        }
    }

    private fun dismissUpdateDialog() {
        updateDialog?.takeIf { it.isShowing }?.dismiss()
        updateDialog = null
    }
}
