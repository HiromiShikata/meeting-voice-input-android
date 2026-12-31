package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidanceStateReader
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstallIntents
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateScheduler
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen
import com.hiromishikata.meetingvoiceinput.domain.MainContentPaddingCalculator
import com.hiromishikata.meetingvoiceinput.domain.PendingUpdatePlanner
import com.hiromishikata.meetingvoiceinput.domain.SetupGuidancePlanner
import com.hiromishikata.meetingvoiceinput.domain.SetupGuidanceStep

class MainActivity : AppCompatActivity() {
    private lateinit var preferences: SetupGuidancePreferences
    private lateinit var title: TextView
    private lateinit var instruction: TextView
    private lateinit var actionButton: Button
    private lateinit var speechTestInput: EditText
    private lateinit var result: TextView
    private lateinit var legacyStatus: TextView
    private lateinit var settingsLink: TextView
    private lateinit var content: LinearLayout
    private lateinit var stateReader: SetupGuidanceStateReader
    private var unknownSourcesWatcher: AppOpsManager.OnOpChangedListener? = null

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
        stateReader = SetupGuidanceStateReader(this)
        content = LinearLayout(this).apply {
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
        speechTestInput = EditText(this).apply {
            showSoftInputOnFocus = false
            setText(preferences.speechTestText)
        }
        result = textView()
        legacyStatus = textView().apply { visibility = View.GONE }
        settingsLink = textView("Settings")
        content.addView(title)
        content.addView(instruction)
        content.addView(actionButton)
        content.addView(result)
        content.addView(legacyStatus)
        content.addView(settingsLink)
        setContentView(scroll)
        ViewCompat.requestApplyInsets(scroll)
        settingsLink.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        speechTestInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(editable: Editable?) {
                preferences.speechTestText = editable?.toString().orEmpty()
                if (!editable.isNullOrBlank()) {
                    preferences.speechTestPassed = true
                    renderCurrentStep()
                }
            }

            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit
        })
        UpdateScheduler.schedule(this)
        renderCurrentStep()
    }

    override fun onResume() {
        super.onResume()
        if (::title.isInitialized) renderCurrentStep()
    }

    override fun onDestroy() {
        stopUnknownSourcesWatcher()
        super.onDestroy()
    }

    private fun textView(initial: String = ""): TextView = TextView(this).apply { text = initial }

    private fun renderCurrentStep() {
        val state = stateReader.read()
        val accessibilityEnabled = state.accessibilityEnabled
        if (accessibilityEnabled) preferences.lastOsScreen = LastOsScreen.NONE
        val step = SetupGuidancePlanner.nextStep(state.copy(lastOsScreen = preferences.lastOsScreen))
        val pendingFileName = stateReader.pendingUpdateFileName()
        render(step, pendingFileName)
    }

    private fun render(step: SetupGuidanceStep, pendingFileName: String?) {
        val display = when (step) {
            SetupGuidanceStep.SPEECH_UNAVAILABLE -> Display("Speech recognition is unavailable", "This phone cannot recognize speech, so voice input cannot work.", "Check again") { renderCurrentStep() }
            SetupGuidanceStep.ALLOW_MICROPHONE -> Display("Allow microphone", "The app needs the microphone to hear your voice.", "Allow microphone") { microphonePermission.launch(Manifest.permission.RECORD_AUDIO) }
            SetupGuidanceStep.ALLOW_NOTIFICATIONS -> Display("Allow notifications", "Update notices appear as notifications.", "Allow notifications") { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
            SetupGuidanceStep.OPEN_UNKNOWN_SOURCES_SETTINGS -> Display("On the next screen, tap", "", "Open settings") {
                preferences.lastOsScreen = LastOsScreen.UNKNOWN_SOURCES_SETTINGS
                watchUnknownSourcesPermission()
                startActivity(UpdateInstallIntents.unknownAppSourcesSettingsIntent(packageName))
            }
            SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS -> Display("On the next screen, tap", "Access denied? Tap Close, then press Back.", "Open accessibility settings") {
                preferences.lastOsScreen = LastOsScreen.ACCESSIBILITY_SETTINGS
                preferences.awaitingAccessibilityEnable = true
                startActivity(accessibilitySettingsIntent())
            }
            SetupGuidanceStep.OPEN_APP_INFO_RESTRICTED_SETTINGS -> Display("On the next screen, tap", "Then press Back.", "Open app info") {
                preferences.lastOsScreen = LastOsScreen.APP_INFO
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
            SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS -> Display("On the next screen, tap", "Allow Microphone and Notifications, then press Back.", "Open app info") {
                preferences.lastOsScreen = LastOsScreen.APP_INFO
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
            SetupGuidanceStep.INSTALL_UPDATE -> {
                val versionCode = pendingFileName?.let(PendingUpdatePlanner::versionCodeOf) ?: 0
                Display("Update ready", "Version $versionCode is ready to install.", "Install update") { installPendingUpdate(pendingFileName) }
            }
            SetupGuidanceStep.SPEECH_TEST -> Display("Try voice input", "Tap the 🎙 button at the right edge to dictate one sentence.", null) { }
            SetupGuidanceStep.SPEECH_TEST_DONE -> Display("Voice input works", "Tap 🎙 in any app to dictate, and tap 🔴 to stop.", null) { }
        }
        title.text = display.title
        instruction.text = display.instruction
        instruction.visibility = if (display.instruction.isEmpty()) View.GONE else View.VISIBLE
        instruction.maxLines = 1
        legacyStatus.text = when (step) {
            SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS -> "Turn on voice input"
            SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS -> "Allow permissions"
            else -> ""
        }
        actionButton.text = display.button.orEmpty()
        actionButton.setOnClickListener { display.action() }
        val osStep = step.takeIf {
            it == SetupGuidanceStep.OPEN_UNKNOWN_SOURCES_SETTINGS ||
                it == SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS ||
                it == SetupGuidanceStep.OPEN_APP_INFO_RESTRICTED_SETTINGS ||
                it == SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS
        }
        content.findViewWithTag<View>(OS_TARGET_TAG)?.let(content::removeView)
        if (osStep != null) content.addView(OsTargetPresentation(this).build(osStep), content.indexOfChild(instruction))
        val isSpeechTest = step == SetupGuidanceStep.SPEECH_TEST
        val showSpeechTestInput = isSpeechTest || (step == SetupGuidanceStep.SPEECH_TEST_DONE && speechTestInput.text.isNotBlank())
        if (showSpeechTestInput && speechTestInput.parent == null) {
            content.addView(speechTestInput, content.indexOfChild(actionButton))
        } else if (!showSpeechTestInput && speechTestInput.parent != null) {
            speechTestInput.visibility = View.GONE
            content.removeView(speechTestInput)
        }
        if (showSpeechTestInput) speechTestInput.visibility = View.VISIBLE
        actionButton.visibility = if (display.button == null) View.GONE else View.VISIBLE
        if (isSpeechTest) speechTestInput.requestFocus()
        result.text = if (step == SetupGuidanceStep.SPEECH_TEST) result.text else ""
        result.visibility = if (step == SetupGuidanceStep.SPEECH_TEST) View.VISIBLE else View.GONE
        settingsLink.visibility = if (step == SetupGuidanceStep.SPEECH_TEST_DONE) View.VISIBLE else View.GONE
    }

    private fun installPendingUpdate(fileName: String?) {
        if (fileName == null) return
        val file = filesDir.resolve("updates").resolve(fileName)
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        startActivity(UpdateInstallIntents.installActivity(this, uri))
    }

    private fun accessibilitySettingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        val service = ComponentName(packageName, "$packageName.adapter.accessibility.DictationAccessibilityService").flattenToString()
        putExtra(":settings:fragment_args_key", service)
        putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", service) })
    }

    private fun watchUnknownSourcesPermission() {
        stopUnknownSourcesWatcher()
        val operation = AppOpsManager.permissionToOp(Manifest.permission.REQUEST_INSTALL_PACKAGES) ?: return
        val appOps = getSystemService(AppOpsManager::class.java)
        val watcher = AppOpsManager.OnOpChangedListener { changedOperation, changedPackage ->
            if (changedOperation != operation || changedPackage != packageName) return@OnOpChangedListener
            if (!packageManager.canRequestPackageInstalls()) return@OnOpChangedListener
            stopUnknownSourcesWatcher()
            if (preferences.speechTestPassed) return@OnOpChangedListener
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        unknownSourcesWatcher = watcher
        appOps.startWatchingMode(operation, packageName, watcher)
    }

    private fun stopUnknownSourcesWatcher() {
        unknownSourcesWatcher?.let { watcher ->
            getSystemService(AppOpsManager::class.java).stopWatchingMode(watcher)
            unknownSourcesWatcher = null
        }
    }

    private class OsTargetPresentation(private val activity: MainActivity) {
        fun build(step: SetupGuidanceStep): View = LinearLayout(activity).apply {
            tag = OS_TARGET_TAG
            orientation = LinearLayout.VERTICAL
            isClickable = false
            isFocusable = false
            setPadding(activity.dp(16), activity.dp(12), activity.dp(16), activity.dp(12))
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(activity.dp(1), activity.themeColor(android.R.attr.colorControlNormal))
                cornerRadius = activity.dp(4).toFloat()
            }
            when (step) {
                SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS -> addView(activity.osRow(true, "Meeting Voice Input"))
                SetupGuidanceStep.OPEN_APP_INFO_RESTRICTED_SETTINGS -> {
                    addView(activity.osRow(false, "⋮", true))
                    addView(activity.osTextRow("Allow restricted settings"))
                }
                SetupGuidanceStep.OPEN_UNKNOWN_SOURCES_SETTINGS -> {
                    addView(activity.osSwitchRow("Allow from this source"))
                }
                SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS -> addView(activity.osTextRow("Permissions"))
                else -> Unit
            }
        }
    }

    private fun osRow(withIcon: Boolean, label: String, alignEnd: Boolean = false): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        isClickable = false
        if (withIcon) addView(ImageView(this@MainActivity).apply {
            setImageDrawable(applicationInfo.loadIcon(packageManager))
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) }
        })
        if (alignEnd) addView(Space(this@MainActivity), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(osText(label), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun osTextRow(label: String): TextView = osText(label).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun osSwitchRow(label: String): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        isClickable = false
        addView(osText(label), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(LinearLayout(this@MainActivity).apply {
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(dp(2), themeColor(android.R.attr.colorControlNormal))
                cornerRadius = dp(16).toFloat()
            }
            isClickable = false
            isFocusable = false
            addView(View(this@MainActivity).apply {
                background = GradientDrawable().apply {
                    setColor(themeColor(android.R.attr.colorControlNormal))
                    shape = GradientDrawable.OVAL
                }
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
            })
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(32))
        })
    }

    private fun osText(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 24f
        setTextColor(themeColor(android.R.attr.textColorPrimary))
        isClickable = false
        isFocusable = false
    }

    private fun themeColor(attribute: Int): Int {
        val value = TypedValue()
        theme.resolveAttribute(attribute, value, true)
        return if (value.resourceId != 0) getColor(value.resourceId) else value.data
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private data class Display(val title: String, val instruction: String, val button: String?, val action: () -> Unit)

    companion object {
        private const val OS_TARGET_TAG = "osTarget"
    }
}
