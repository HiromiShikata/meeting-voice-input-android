package com.hiromishikata.meetingvoiceinput

import android.net.ConnectivityManager
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateScheduler
import com.hiromishikata.meetingvoiceinput.domain.DailyUpdateSchedule
import com.hiromishikata.meetingvoiceinput.domain.MainContentPaddingCalculator
import com.hiromishikata.meetingvoiceinput.domain.UpdateCheckFeedbackPlanner
import com.hiromishikata.meetingvoiceinput.domain.UpdateCheckWorkState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class SettingsActivity : AppCompatActivity() {
    private lateinit var preferences: UpdatePreferences
    private lateinit var updateCheckStatus: TextView
    private lateinit var updateCheckFeedback: TextView
    private lateinit var settingsFeedback: TextView
    private var observedUpdateCheck: LiveData<WorkInfo?>? = null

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

        content.addView(textView("Settings"))
        content.addView(textView(installedVersionText()))
        updateCheckStatus = textView()
        content.addView(updateCheckStatus)
        content.addView(button("Check for updates now") { startUpdateCheckNow() })
        updateCheckFeedback = textView()
        content.addView(updateCheckFeedback)

        val time = EditText(this).apply {
            hint = "Update check time UTC (HH:MM)"
            setText(preferences.updateCheckTimeUtc)
        }
        content.addView(time)
        val token = EditText(this).apply {
            hint = "Update token (optional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        content.addView(token)
        content.addView(button("Save settings") { saveSettings(time, token) })
        settingsFeedback = textView()
        content.addView(settingsFeedback)

        setContentView(scroll)
        ViewCompat.requestApplyInsets(scroll)
        updateCheckStatus.text = updateCheckText()
    }

    private fun textView(initial: String = ""): TextView = TextView(this).apply { text = initial }

    private fun button(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
    }

    private fun installedVersionText(): String {
        val info = packageManager.getPackageInfo(packageName, 0)
        return "Installed version: ${info.versionName} (versionCode ${info.longVersionCode})"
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
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(java.util.Date(lastMillis))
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
}
