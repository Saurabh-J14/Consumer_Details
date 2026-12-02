package com.example.feeder.utils

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.feeder.R
import com.google.android.gms.tasks.Tasks
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

/**
 * Checks Firebase Remote Config on startup to prompt optional or mandatory app updates.
 */
object FirebaseUpdateManager {

    private const val TAG = "FirebaseUpdateManager"
    private const val FETCH_TIMEOUT_SECONDS = 5L
    private const val FALLBACK_TIMEOUT_MS = 6500L

    private const val KEY_LATEST_VERSION_CODE = "latest_version_code"
    private const val KEY_MIN_VERSION_CODE = "min_version_code"
    private const val KEY_FORCE_UPDATE = "force_update"
    private const val KEY_LATEST_VERSION_NAME = "latest_version_name"
    private const val KEY_UPDATE_URL = "update_url"
    private const val KEY_UPDATE_TITLE = "update_title"
    private const val KEY_UPDATE_MESSAGE = "update_message"

    /**
     * Fetches Remote Config values and shows an update dialog when a newer version is configured,
     * or invokes [onProceed] immediately if no update is required or Firebase is unavailable.
     */
    fun checkForUpdate(activity: AppCompatActivity, onProceed: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) return

        if (!ensureFirebaseInitialized(activity)) {
            Log.w(TAG, "FirebaseApp is not initialized (missing google-services.json). Skipping update check.")
            onProceed()
            return
        }

        val remoteConfig = FirebaseRemoteConfig.getInstance()
        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(0L)
            .setFetchTimeoutInSeconds(FETCH_TIMEOUT_SECONDS)
            .build()

        val handler = Handler(Looper.getMainLooper())
        var handled = false
        var activeDialog: AlertDialog? = null

        val lifecycleObserver = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                handled = true
                handler.removeCallbacksAndMessages(null)
                activeDialog?.takeIf { it.isShowing }?.dismiss()
                activeDialog = null
                owner.lifecycle.removeObserver(this)
            }
        }
        activity.lifecycle.addObserver(lifecycleObserver)

        val finishCheck: () -> Unit = {
            if (!handled && !activity.isFinishing && !activity.isDestroyed) {
                handled = true
                handler.removeCallbacksAndMessages(null)
                activeDialog = evaluateAndHandleUpdate(activity, remoteConfig, onProceed)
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

    private fun evaluateAndHandleUpdate(
        activity: AppCompatActivity,
        remoteConfig: FirebaseRemoteConfig,
        onProceed: () -> Unit
    ): AlertDialog? {
        if (activity.isFinishing || activity.isDestroyed) return null

        val currentVersionCode = getCurrentVersionCode(activity)
        if (currentVersionCode == null) {
            onProceed()
            return null
        }

        val latestVersionCode = remoteConfig.getLong(KEY_LATEST_VERSION_CODE)
        val minVersionCode = remoteConfig.getLong(KEY_MIN_VERSION_CODE)
        val forceUpdateFlag = remoteConfig.getBoolean(KEY_FORCE_UPDATE)
        val latestVersionName = remoteConfig.getString(KEY_LATEST_VERSION_NAME).trim()
        val updateUrl = remoteConfig.getString(KEY_UPDATE_URL).trim()
        val title = remoteConfig.getString(KEY_UPDATE_TITLE).trim()
            .ifEmpty { "Update Available" }
        val baseMessage = remoteConfig.getString(KEY_UPDATE_MESSAGE).trim()
            .ifEmpty { "A new version of PhiTech is available. Please update to continue." }

        val isForced = currentVersionCode < minVersionCode ||
            (forceUpdateFlag && latestVersionCode > currentVersionCode)
        val hasUpdate = isForced || latestVersionCode > currentVersionCode

        if (!hasUpdate) {
            onProceed()
            return null
        }

        val fullMessage = if (latestVersionName.isNotEmpty() && !baseMessage.contains(latestVersionName)) {
            "$baseMessage\n\nLatest version: $latestVersionName"
        } else {
            baseMessage
        }

        return showUpdateDialog(
            activity = activity,
            title = title,
            message = fullMessage,
            updateUrl = updateUrl,
            isForced = isForced,
            onProceed = onProceed
        )
    }

    private fun getCurrentVersionCode(activity: Activity): Long? {
        return try {
            val packageInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
            PackageInfoCompat.getLongVersionCode(packageInfo)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.e(TAG, "Unable to read installed app versionCode.", e)
            null
        }
    }

    private fun showUpdateDialog(
        activity: AppCompatActivity,
        title: String,
        message: String,
        updateUrl: String,
        isForced: Boolean,
        onProceed: () -> Unit
    ): AlertDialog {
        val builder = MaterialAlertDialogBuilder(activity)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(!isForced)

        if (isForced) {
            // Leave positive listener null so tapping "Update Now" does not dismiss the blocking dialog.
            builder.setPositiveButton("Update Now", null)
            builder.setNegativeButton("Exit") { _, _ ->
                activity.finishAffinity()
            }
        } else {
            builder.setPositiveButton("Update") { dialog, _ ->
                dialog.dismiss()
                openUpdateDestination(activity, updateUrl)
                onProceed()
            }
            builder.setNegativeButton("Later") { dialog, _ ->
                dialog.dismiss()
                onProceed()
            }
            builder.setOnCancelListener {
                onProceed()
            }
        }

        val dialog = builder.create()
        dialog.show()

        if (isForced) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                openUpdateDestination(activity, updateUrl)
            }
        }

        return dialog
    }

    private fun openUpdateDestination(activity: Activity, updateUrl: String) {
        val primaryUri = if (updateUrl.isNotEmpty()) {
            Uri.parse(updateUrl)
        } else {
            Uri.parse("market://details?id=${activity.packageName}")
        }

        if (launchUri(activity, primaryUri)) return

        if (updateUrl.isEmpty()) {
            val webStoreUri = Uri.parse("https://play.google.com/store/apps/details?id=${activity.packageName}")
            if (launchUri(activity, webStoreUri)) return
        }

        Toast.makeText(activity, "No application found to open update link.", Toast.LENGTH_SHORT).show()
    }

    private fun launchUri(activity: Activity, uri: Uri): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            activity.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
