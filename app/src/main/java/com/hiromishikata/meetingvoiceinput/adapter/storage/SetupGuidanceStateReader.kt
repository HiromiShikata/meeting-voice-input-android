package com.hiromishikata.meetingvoiceinput.adapter.storage

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.speech.SpeechRecognizer
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen
import com.hiromishikata.meetingvoiceinput.domain.PendingUpdatePlanner
import com.hiromishikata.meetingvoiceinput.domain.SetupGuidanceState

class SetupGuidanceStateReader(private val context: Context) {
    fun read(): SetupGuidanceState {
        val preferences = SetupGuidancePreferences(context)
        return SetupGuidanceState(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context),
            microphoneAllowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
            notificationsAllowed = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
            unknownSourcesAllowed = context.packageManager.canRequestPackageInstalls(),
            accessibilityEnabled = isServiceEnabled(),
            lastOsScreen = preferences.lastOsScreen,
            updateReadyToInstall = pendingUpdateFileName() != null,
            microphoneDeniedPermanently = preferences.microphoneDeniedPermanently,
            notificationsDeniedPermanently = preferences.notificationsDeniedPermanently,
            speechTestPassed = preferences.speechTestPassed,
        )
    }

    fun pendingUpdateFileName(): String? {
        val installedVersionCode = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
        return PendingUpdatePlanner.newestPendingApkName(
            installedVersionCode,
            context.filesDir.resolve("updates").list()?.toList().orEmpty(),
        )
    }

    private fun isServiceEnabled(): Boolean {
        val serviceComponent = ComponentName(
            context,
            "${context.packageName}.adapter.accessibility.DictationAccessibilityService",
        ).flattenToString()
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(":")
            ?.any { it == serviceComponent } == true
    }
}
