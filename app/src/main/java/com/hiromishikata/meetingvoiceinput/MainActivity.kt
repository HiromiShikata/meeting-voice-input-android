package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.SpeechRecognizer
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstallIntents
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateScheduler
import com.hiromishikata.meetingvoiceinput.domain.DailyUpdateSchedule
import com.hiromishikata.meetingvoiceinput.domain.MainContentPaddingCalculator
import com.hiromishikata.meetingvoiceinput.domain.UpdateCheckFeedbackPlanner
import com.hiromishikata.meetingvoiceinput.domain.UpdateCheckWorkState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class MainActivity : AppCompatActivity() {
    private lateinit var preferences: UpdatePreferences
    private lateinit var versionStatus: TextView
    private lateinit var updateCheckStatus: TextView
    private lateinit var updateCheckFeedback: TextView
    private lateinit var permissionStatus: TextView
    private lateinit var permissionFeedback: TextView
    private lateinit var accessibilityStatus: TextView
    private lateinit var accessibilityGuide: LinearLayout
    private lateinit var settingsFeedback: TextView
    private var observedUpdateCheck: LiveData<WorkInfo?>? = null
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionFeedback.text = "Notifications: ${allowedText(granted)}."
        requestUnknownAppSourcesPermissionIfNeeded()
        updatePermissionStatus()
    }
    private val microphonePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionFeedback.text = "Microphone: ${allowedText(granted)}."
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        updatePermissionStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useStatusBarIconsForTheme()
        preferences = UpdatePreferences(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        val scroll = ScrollView(this).apply { addView(content) }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val padding = MainContentPaddingCalculator.calculate(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            view.setPadding(padding.leftPx, padding.topPx, padding.rightPx, padding.bottomPx)
            insets
        }

        content.addView(textView("Meeting Voice Input Settings"))
        versionStatus = textView()
        content.addView(versionStatus)

        permissionStatus = textView()
        content.addView(permissionStatus)
        content.addView(button("Allow microphone, notifications and unknown app installs") { onAllowPermissionsPressed() })
        permissionFeedback = textView()
        content.addView(permissionFeedback)

        accessibilityStatus = textView()
        content.addView(accessibilityStatus)
        accessibilityGuide = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(textView(ACCESSIBILITY_STEPS))
            addView(button("Open accessibility settings") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
            addView(button("Open app info") {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            })
        }
        content.addView(accessibilityGuide)
        content.addView(textView("Speech recognizer: ${if (SpeechRecognizer.isRecognitionAvailable(this)) "Available" else "Not available"}"))

        updateCheckStatus = textView()
        content.addView(updateCheckStatus)
        content.addView(button("Check for updates now") { startUpdateCheckNow() })
        updateCheckFeedback = textView()
        content.addView(updateCheckFeedback)

        val time = EditText(this).apply { hint = "Update check time UTC (HH:MM)"; setText(preferences.updateCheckTimeUtc) }
        content.addView(time)
        val token = EditText(this).apply { hint = "Update token (optional)"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        content.addView(token)
        content.addView(button("Save settings") { saveSettings(time, token) })
        settingsFeedback = textView()
        content.addView(settingsFeedback)

        setContentView(scroll)
        ViewCompat.requestApplyInsets(scroll)
        refreshStatus()
        UpdateScheduler.schedule(this)
    }

    override fun onResume() {
        super.onResume()
        if (::permissionStatus.isInitialized) refreshStatus()
    }

    private fun refreshStatus() {
        updateVersionStatus()
        updatePermissionStatus()
        updateAccessibilityStatus()
        updateCheckStatus.text = updateCheckText()
    }

    private fun textView(initial: String = ""): TextView = TextView(this).apply { text = initial }

    private fun button(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
    }

    private fun allowedText(allowed: Boolean): String = if (allowed) "Allowed" else "Not allowed"

    private fun isMicrophoneAllowed(): Boolean = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun isNotificationAllowed(): Boolean = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun updateVersionStatus() {
        val info = packageManager.getPackageInfo(packageName, 0)
        versionStatus.text = "Installed version: ${info.versionName} (versionCode ${info.longVersionCode})"
    }

    private fun updatePermissionStatus() {
        permissionStatus.text = "Microphone permission: ${allowedText(isMicrophoneAllowed())}\n" +
            "Notification permission: ${allowedText(isNotificationAllowed())}\n" +
            "Unknown app installs: ${allowedText(packageManager.canRequestPackageInstalls())}"
    }

    private fun onAllowPermissionsPressed() {
        val allowed = mutableListOf<String>()
        val missing = mutableListOf<String>()
        if (isMicrophoneAllowed()) allowed += "microphone" else missing += "microphone"
        if (isNotificationAllowed()) allowed += "notifications" else missing += "notifications"
        if (packageManager.canRequestPackageInstalls()) allowed += "unknown app installs" else missing += "unknown app installs"
        if (missing.isEmpty()) {
            permissionFeedback.text = "Already allowed: ${allowed.joinToString(", ")}."
            return
        }
        val alreadyAllowed = if (allowed.isEmpty()) "" else "Already allowed: ${allowed.joinToString(", ")}. "
        permissionFeedback.text = "${alreadyAllowed}Asking for: ${missing.joinToString(", ")}."
        when {
            !isMicrophoneAllowed() -> microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            !isNotificationAllowed() -> notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> requestUnknownAppSourcesPermissionIfNeeded()
        }
    }

    private fun updateAccessibilityStatus() {
        val enabled = isServiceEnabled()
        accessibilityStatus.text = "Accessibility service: ${if (enabled) "Enabled" else "Disabled"}"
        accessibilityGuide.visibility = if (enabled) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun requestUnknownAppSourcesPermissionIfNeeded() {
        if (!packageManager.canRequestPackageInstalls()) startActivity(UpdateInstallIntents.unknownAppSourcesSettingsIntent(packageName))
    }

    private fun startUpdateCheckNow() {
        val id = UpdateScheduler.scheduleImmediateCheck(this)
        updateCheckFeedback.text = "Update check started."
        observedUpdateCheck?.removeObservers(this)
        val liveData = WorkManager.getInstance(this).getWorkInfoByIdLiveData(id)
        observedUpdateCheck = liveData
        liveData.observe(this, Observer<WorkInfo?> { info ->
            if (info == null) return@Observer
            updateCheckFeedback.post {
                val plan = UpdateCheckFeedbackPlanner.plan(
                    state = info.state.toUpdateCheckWorkState(),
                    runAttemptCount = info.runAttemptCount,
                    networkAvailable = hasNetworkWithInternetCapability(),
                )
                updateCheckFeedback.text = plan.text
                if (plan.refreshStatus) updateCheckStatus.text = updateCheckText()
            }
        })
    }

    private fun hasNetworkWithInternetCapability(): Boolean {
        val connectivityManager = getSystemService(ConnectivityManager::class.java)
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        return connectivityManager.getNetworkCapabilities(activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun WorkInfo.State.toUpdateCheckWorkState(): UpdateCheckWorkState = when {
        this == WorkInfo.State.RUNNING -> UpdateCheckWorkState.RUNNING
        this == WorkInfo.State.SUCCEEDED -> UpdateCheckWorkState.SUCCEEDED
        this == WorkInfo.State.FAILED -> UpdateCheckWorkState.FAILED
        this == WorkInfo.State.CANCELLED -> UpdateCheckWorkState.CANCELLED
        this == WorkInfo.State.BLOCKED -> UpdateCheckWorkState.BLOCKED
        else -> UpdateCheckWorkState.ENQUEUED
    }

    private fun updateCheckText(): String {
        val lastMillis = preferences.lastUpdateCheckMillis
        if (lastMillis == 0L) return "Last update check: not run yet."
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(java.util.Date(lastMillis))
        return "Last update check: $time\nResult: ${preferences.lastUpdateCheckResult.ifEmpty { "unknown" }}"
    }

    private fun saveSettings(time: EditText, token: EditText) {
        val value = time.text.toString()
        if (!DailyUpdateSchedule.isValidCheckTimeUtc(value)) {
            settingsFeedback.text = "Not saved. Update check time must use HH:MM format (00:00-23:59)."
            return
        }
        preferences.updateCheckTimeUtc = value
        val tokenEntered = token.text.isNotEmpty()
        if (tokenEntered) preferences.updateToken = token.text.toString()
        UpdateScheduler.schedule(this)
        settingsFeedback.text = "Saved. Update check time: $value UTC." + if (tokenEntered) " Update token saved." else ""
    }

    private fun isServiceEnabled(): Boolean {
        val serviceComponent = ComponentName(this, "${packageName}.adapter.accessibility.DictationAccessibilityService").flattenToString()
        return Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(":")
            ?.any { it == serviceComponent } == true
    }

    companion object {
        private const val ACCESSIBILITY_STEPS = "The accessibility service is off. Turn it on:\n" +
            "1. Tap Open accessibility settings and tap Meeting Voice Input under Downloaded apps. If App was denied access appears, tap Close. If it does not appear, turn on Use Meeting Voice Input, tap Allow, and you are done.\n" +
            "2. Tap Open app info, tap the menu at the top right, choose Allow restricted settings, and confirm with your fingerprint or PIN.\n" +
            "3. Tap Open accessibility settings, tap Meeting Voice Input, turn on Use Meeting Voice Input, and tap Allow."
    }
}
