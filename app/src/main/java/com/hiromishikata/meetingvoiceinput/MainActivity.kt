package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.SpeechRecognizer
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateScheduler
import com.hiromishikata.meetingvoiceinput.domain.DailyUpdateSchedule

class MainActivity : AppCompatActivity() {
    private lateinit var preferences: UpdatePreferences
    private lateinit var permissionStatus: TextView
    private lateinit var accessibilityStatus: TextView
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { requestUnknownAppSourcesPermissionIfNeeded(); updatePermissionStatus() }
    private val microphonePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS); updatePermissionStatus() }

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); useDarkStatusBarIcons(); preferences = UpdatePreferences(this); val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 32) }; ViewCompat.setOnApplyWindowInsetsListener(layout) { view, insets -> val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()); val padding = com.hiromishikata.meetingvoiceinput.domain.MainContentPaddingCalculator.calculate(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom); view.setPadding(padding.leftPx, padding.topPx, padding.rightPx, padding.bottomPx); insets }; layout.addView(TextView(this).apply { text = "Meeting Voice Input Settings" }); permissionStatus = TextView(this); layout.addView(permissionStatus); layout.addView(Button(this).apply { text = "Allow microphone, notifications and unknown app installs"; setOnClickListener { microphonePermission.launch(Manifest.permission.RECORD_AUDIO) } }); layout.addView(Button(this).apply { text = "Open accessibility settings"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }); accessibilityStatus = TextView(this); layout.addView(accessibilityStatus); layout.addView(TextView(this).apply { text = "Japanese recognition: ${if (android.os.Build.VERSION.SDK_INT >= 34) if (SpeechRecognizer.isRecognitionAvailable(this@MainActivity)) "Supported" else "Not supported" else "Unknown"}" }); val time = EditText(this).apply { hint = "Update check time UTC (HH:MM)"; setText(preferences.updateCheckTimeUtc) }; layout.addView(time); val token = EditText(this).apply { hint = "Update token (optional)"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }; layout.addView(token); val error = TextView(this); layout.addView(error); layout.addView(Button(this).apply { text = "Save settings"; setOnClickListener { val value = time.text.toString(); if (!DailyUpdateSchedule.isValidCheckTimeUtc(value)) { error.text = "Update check time must use HH:MM format (00:00-23:59)"; return@setOnClickListener }; error.text = ""; preferences.updateCheckTimeUtc = value; if (token.text.isNotEmpty()) preferences.updateToken = token.text.toString(); UpdateScheduler.schedule(this@MainActivity) } }); setContentView(layout); ViewCompat.requestApplyInsets(layout); updatePermissionStatus(); updateAccessibilityStatus(); UpdateScheduler.schedule(this) }
    override fun onResume() { super.onResume(); if (::permissionStatus.isInitialized) updatePermissionStatus(); if (::accessibilityStatus.isInitialized) updateAccessibilityStatus() }
    private fun updatePermissionStatus() { permissionStatus.text = "Microphone permission: ${if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) "Allowed" else "Not allowed"}\nNotification permission: ${if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) "Allowed" else "Not allowed"}\nUnknown app installs: ${if (packageManager.canRequestPackageInstalls()) "Allowed" else "Not allowed"}" }
    private fun updateAccessibilityStatus() { accessibilityStatus.text = "Accessibility service: ${if (isServiceEnabled()) "Enabled" else "Disabled"}" }
    private fun requestUnknownAppSourcesPermissionIfNeeded() { if (!packageManager.canRequestPackageInstalls()) startActivity(com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstallIntents.unknownAppSourcesSettingsIntent(packageName)) }
    private fun isServiceEnabled(): Boolean {
        val serviceComponent = ComponentName(this, "${packageName}.adapter.accessibility.DictationAccessibilityService").flattenToString()
        return Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(":")
            ?.any { it == serviceComponent } == true
    }
}
