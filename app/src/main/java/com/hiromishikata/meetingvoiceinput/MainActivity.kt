package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstallIntents
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateScheduler
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen
import com.hiromishikata.meetingvoiceinput.domain.MainContentPaddingCalculator
import com.hiromishikata.meetingvoiceinput.domain.PendingUpdatePlanner
import com.hiromishikata.meetingvoiceinput.domain.SetupGuidancePlanner
import com.hiromishikata.meetingvoiceinput.domain.SetupGuidanceState
import com.hiromishikata.meetingvoiceinput.domain.SetupGuidanceStep
import com.hiromishikata.meetingvoiceinput.domain.SpeechErrorMessagePlanner

class MainActivity : AppCompatActivity() {
    private lateinit var preferences: SetupGuidancePreferences
    private lateinit var title: TextView
    private lateinit var instruction: TextView
    private lateinit var actionButton: Button
    private lateinit var result: TextView
    private lateinit var settingsLink: TextView
    private var speechRecognizer: SpeechRecognizer? = null

    private val microphonePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        preferences.microphoneDeniedPermanently = !granted && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
        if (granted) preferences.microphoneDeniedPermanently = false
        renderCurrentStep()
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        preferences.notificationsDeniedPermanently = !granted && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        if (granted) preferences.notificationsDeniedPermanently = false
        renderCurrentStep()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useStatusBarIconsForTheme()
        preferences = SetupGuidancePreferences(this)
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
        title = textView().apply { textSize = 24f }
        instruction = textView().apply { textSize = 18f }
        actionButton = Button(this)
        result = textView()
        settingsLink = textView("Settings")
        content.addView(title)
        content.addView(instruction)
        content.addView(actionButton)
        content.addView(result)
        content.addView(settingsLink)
        setContentView(scroll)
        ViewCompat.requestApplyInsets(scroll)
        settingsLink.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        UpdateScheduler.schedule(this)
        renderCurrentStep()
    }

    override fun onResume() {
        super.onResume()
        if (::title.isInitialized) renderCurrentStep()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        super.onDestroy()
    }

    private fun textView(initial: String = ""): TextView = TextView(this).apply { text = initial }

    private fun renderCurrentStep() {
        val accessibilityEnabled = isServiceEnabled()
        if (accessibilityEnabled) preferences.lastOsScreen = LastOsScreen.NONE
        val pendingFileName = pendingUpdateFileName()
        val step = SetupGuidancePlanner.nextStep(
            SetupGuidanceState(
                speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(this),
                microphoneAllowed = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                notificationsAllowed = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
                unknownSourcesAllowed = packageManager.canRequestPackageInstalls(),
                accessibilityEnabled = accessibilityEnabled,
                lastOsScreen = preferences.lastOsScreen,
                updateReadyToInstall = pendingFileName != null,
                microphoneDeniedPermanently = preferences.microphoneDeniedPermanently,
                notificationsDeniedPermanently = preferences.notificationsDeniedPermanently,
            ),
        )
        render(step, pendingFileName)
    }

    private fun render(step: SetupGuidanceStep, pendingFileName: String?) {
        val display = when (step) {
            SetupGuidanceStep.SPEECH_UNAVAILABLE -> Display("Speech recognition is unavailable", "This phone cannot recognize speech, so voice input cannot work.", "Check again") { renderCurrentStep() }
            SetupGuidanceStep.ALLOW_MICROPHONE -> Display("Allow microphone", "The app needs the microphone to hear your voice.", "Allow microphone") { microphonePermission.launch(Manifest.permission.RECORD_AUDIO) }
            SetupGuidanceStep.ALLOW_NOTIFICATIONS -> Display("Allow notifications", "Update notices appear as notifications.", "Allow notifications") { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
            SetupGuidanceStep.OPEN_UNKNOWN_SOURCES_SETTINGS -> Display("Allow updates from this app", "Next screen: turn on Allow from this source.", "Open settings") {
                preferences.lastOsScreen = LastOsScreen.UNKNOWN_SOURCES_SETTINGS
                startActivity(UpdateInstallIntents.unknownAppSourcesSettingsIntent(packageName))
            }
            SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS -> Display("Turn on voice input", "Next screen: tap Meeting Voice Input, then turn on Use Meeting Voice Input.", "Open accessibility settings") {
                preferences.lastOsScreen = LastOsScreen.ACCESSIBILITY_SETTINGS
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            SetupGuidanceStep.OPEN_APP_INFO_RESTRICTED_SETTINGS -> Display("Allow restricted settings", "Next screen: tap the menu at the top right, then tap Allow restricted settings.", "Open app info") {
                preferences.lastOsScreen = LastOsScreen.APP_INFO
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
            SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS -> Display("Allow permissions", "Next screen: tap Permissions, then allow Microphone and Notifications.", "Open app info") {
                preferences.lastOsScreen = LastOsScreen.APP_INFO
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
            SetupGuidanceStep.INSTALL_UPDATE -> {
                val versionCode = pendingFileName?.let(PendingUpdatePlanner::versionCodeOf) ?: 0
                Display("Update ready", "Version $versionCode is ready to install.", "Install update") { installPendingUpdate(pendingFileName) }
            }
            SetupGuidanceStep.SPEECH_TEST -> Display("Try voice input", "Tap Speak, then say one sentence.", "Speak") { startSpeechRecognition() }
        }
        title.text = display.title
        instruction.text = display.instruction
        actionButton.text = display.button
        actionButton.setOnClickListener { display.action() }
        result.text = if (step == SetupGuidanceStep.SPEECH_TEST) result.text else ""
        settingsLink.visibility = if (step == SetupGuidanceStep.SPEECH_TEST) View.VISIBLE else View.GONE
    }

    private fun pendingUpdateFileName(): String? {
        val installedVersionCode = packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()
        val updateDirectory = filesDir.resolve("updates")
        return PendingUpdatePlanner.newestPendingApkName(installedVersionCode, updateDirectory.list()?.toList().orEmpty())
    }

    private fun installPendingUpdate(fileName: String?) {
        if (fileName == null) return
        val file = filesDir.resolve("updates").resolve(fileName)
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        startActivity(UpdateInstallIntents.installActivity(this, uri))
    }

    private fun startSpeechRecognition() {
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    result.text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onError(error: Int) {
                    showSpeechError(error)
                }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            })
        }
    }

    internal fun showSpeechError(errorCode: Int) {
        Log.e("MainActivity", "Speech test failed with error code $errorCode")
        result.text = SpeechErrorMessagePlanner.messageFor(SpeechErrorMessagePlanner.failureFor(errorCode))
    }

    private fun isServiceEnabled(): Boolean {
        val serviceComponent = ComponentName(this, "${packageName}.adapter.accessibility.DictationAccessibilityService").flattenToString()
        return Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(":")
            ?.any { it == serviceComponent } == true
    }

    private data class Display(val title: String, val instruction: String, val button: String, val action: () -> Unit)
}
