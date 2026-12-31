package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.Application
import android.provider.Settings
import android.os.Process
import android.view.WindowManager
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(shadows = [SpeechRecognizerStatusShadow::class])
class MainActivitySetupGuidanceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun initializeWorkManagerAndSetupState() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        SpeechRecognizerStatusShadow.recognitionAvailable = true
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
        SetupGuidancePreferences(context).apply {
            lastOsScreen = LastOsScreen.NONE
            microphoneDeniedPermanently = false
            notificationsDeniedPermanently = false
            speechTestPassed = false
            context.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().putBoolean("awaitingAccessibilityEnable", false).commit()
        }
        context.filesDir.resolve("updates").deleteRecursively()
    }

    @After
    fun cleanPendingUpdates() {
        context.filesDir.resolve("updates").deleteRecursively()
    }

    @Test
    fun declaresAlwaysHiddenSoftInputState() {
        val activityInfo = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            0,
        )

        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN,
            activityInfo.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE,
        )
    }

    @Test
    fun rendersOneActionForEveryStep() {
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        val cases = arrayOf(
            StateCase(false, true, true, true, true, LastOsScreen.NONE, false, "Speech recognition is unavailable", "This phone cannot recognize speech, so voice input cannot work.", "Check again", false),
            StateCase(true, false, true, true, true, LastOsScreen.NONE, false, "Allow microphone", "The app needs the microphone to hear your voice.", "Allow microphone", false),
            StateCase(true, true, false, true, true, LastOsScreen.NONE, false, "Allow notifications", "Update notices appear as notifications.", "Allow notifications", false),
            StateCase(true, true, true, false, true, LastOsScreen.NONE, false, "On the next screen, tap", "", "Open settings", false),
            StateCase(true, true, true, true, false, LastOsScreen.NONE, false, "On the next screen, tap", "Access denied? Tap Close, then press Back.", "Open accessibility settings", false),
            StateCase(true, true, true, true, false, LastOsScreen.ACCESSIBILITY_SETTINGS, false, "On the next screen, tap", "Then press Back.", "Open app info", false),
            StateCase(true, true, true, true, true, LastOsScreen.NONE, true, "Update ready", "Version ${installed + 1} is ready to install.", "Install update", false),
            StateCase(true, true, true, true, true, LastOsScreen.NONE, false, "Try voice input", "Tap the 🎙 button at the right edge to dictate one sentence.", null, false),
        )

        cases.forEach { expected ->
            context.filesDir.resolve("updates").deleteRecursively()
            setState(expected)
            if (expected.updateReady) {
                context.filesDir.resolve("updates").mkdirs()
                context.filesDir.resolve("updates/meeting-voice-input-${installed + 1}.apk").writeBytes(byteArrayOf())
            }
            val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
            val views = findViews(activity.window.decorView)
            assertTrue(views.filterIsInstance<TextView>().any { it.text.toString() == expected.title })
            if (expected.instruction.isEmpty()) {
                val target = views.single { it.visibility == View.VISIBLE && it.tag == "osTarget" }
                val targetViews = findViews(target)
                val textOutsideTarget = views.filterIsInstance<TextView>().filter {
                    it.visibility == View.VISIBLE && it.text.toString().isNotEmpty() && it !in targetViews
                }
                assertTrue(textOutsideTarget.all { it.text.toString() == expected.title || it.text.toString() == expected.button })
            } else {
                assertTrue(views.filterIsInstance<TextView>().any { it.text.toString() == expected.instruction })
            }
            if (expected.button == null) {
                assertEquals(View.GONE, views.filterIsInstance<Button>().single().visibility)
                val editTexts = views.filterIsInstance<EditText>()
                assertEquals(1, editTexts.size)
                assertEquals(View.VISIBLE, editTexts.single().visibility)
                assertTrue(editTexts.single().hasFocus())
            } else {
                assertEquals(expected.button, views.filterIsInstance<Button>().single().text.toString())
                assertTrue(views.none { it is EditText })
            }
            assertEquals(
                expected.settingsVisible,
                views.filterIsInstance<TextView>().any { it.text.toString() == "Settings" && it.visibility == View.VISIBLE },
            )
            activity.finish()
        }
    }

    @Test
    fun followsTheDeniedAccessibilityFlowAfterReturningFromOsScreens() {
        setState(StateCase(true, true, true, true, false, LastOsScreen.NONE, false, "", "", "", false))
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()
        assertEquals("Open accessibility settings", button(activity).text.toString())
        button(activity).performClick()
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(activity).nextStartedActivity.action)
        assertTrue(context.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).getBoolean("awaitingAccessibilityEnable", false))

        controller.pause().resume()
        assertEquals("On the next screen, tap", findViews(activity.window.decorView).filterIsInstance<TextView>().first { it.text.toString() == "On the next screen, tap" }.text.toString())
        assertEquals("Open app info", button(activity).text.toString())
        button(activity).performClick()
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(activity).nextStartedActivity.action)

        controller.pause().resume()
        assertEquals("Open accessibility settings", button(activity).text.toString())
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, serviceComponent())
        controller.resume()
        assertEquals(View.GONE, button(activity).visibility)
    }

    @Test
    fun rendersOsTargetsAndKeepsOtherStepsWithoutTargets() {
        val cases = listOf(
            OsTargetCase(LastOsScreen.NONE, true, true, false, true, "Allow from this source", true, false, ""),
            OsTargetCase(LastOsScreen.NONE, true, true, true, false, "Meeting Voice Input", true, true, "Access denied? Tap Close, then press Back."),
            OsTargetCase(LastOsScreen.ACCESSIBILITY_SETTINGS, true, true, true, false, "Allow restricted settings", true, false, "Then press Back."),
            OsTargetCase(LastOsScreen.NONE, false, true, true, true, "Permissions", true, false, "Allow Microphone and Notifications, then press Back.", true),
            OsTargetCase(LastOsScreen.NONE, true, true, true, true, null, false, false),
        )

        cases.forEach { expected ->
            setState(StateCase(true, expected.microphoneAllowed, expected.notificationsAllowed, expected.unknownSourcesAllowed, expected.accessibilityEnabled, expected.lastOsScreen, false, "", "", "", false))
            SetupGuidancePreferences(context).apply {
                microphoneDeniedPermanently = expected.microphoneDeniedPermanently
                notificationsDeniedPermanently = false
            }
            val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
            val views = findViews(activity.window.decorView)
            val targets = views.filter { it.visibility == View.VISIBLE && it.tag == "osTarget" }

            assertEquals(expected.hasTarget, targets.size == 1)
            if (expected.hasTarget) {
                val target = targets.single()
                val targetViews = findViews(target)
                assertTrue(targetViews.none { it.isClickable })
                assertTrue(targetViews.filter { it.visibility == View.VISIBLE }.filterIsInstance<TextView>().all { it.textSize >= 24f && it.layoutParams.height == ViewGroup.LayoutParams.WRAP_CONTENT })
                assertTrue(targetViews.filterIsInstance<TextView>().any { it.text.toString() == expected.targetText })
                if (expected.hasImage) assertTrue(targetViews.filterIsInstance<ImageView>().any { it.drawable != null })
                assertTrue(views.filterIsInstance<TextView>().none { it.text.toString() == "Turn on voice input" || it.text.toString().matches(Regex("^\\s*\\d+[.)].*")) })
                expected.instruction?.let { instruction ->
                    val instructionView = views.filterIsInstance<TextView>().first { it.text.toString() == instruction }
                    assertTrue(instructionView.maxLines > 1)
                }
            } else {
                assertTrue(views.none { it.visibility == View.VISIBLE && it.tag == "osTarget" })
            }
            activity.finish()
        }
    }

    @Test
    fun accessibilitySettingsIntentCarriesServiceFragmentSelection() {
        setState(StateCase(true, true, true, true, false, LastOsScreen.NONE, false, "", "", "", false))
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        button(activity).performClick()

        val intent = shadowOf(activity).nextStartedActivity
        val component = ComponentName(context, "${context.packageName}.adapter.accessibility.DictationAccessibilityService")
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, intent.action)
        assertEquals(component.flattenToString(), intent.getStringExtra(":settings:fragment_args_key"))
        assertEquals(component.flattenToString(), intent.getBundleExtra(":settings:show_fragment_args")?.getString(":settings:fragment_args_key"))
    }

    @Test
    fun accessibilityOsTargetUsesAccessibilityServiceIcon() {
        setState(StateCase(true, true, true, true, false, LastOsScreen.NONE, false, "", "", "", false))
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val component = ComponentName(context, "${context.packageName}.adapter.accessibility.DictationAccessibilityService")
        val serviceInfo = context.packageManager.getServiceInfo(component, 0)
        val target = findViews(activity.window.decorView).single { it.visibility == View.VISIBLE && it.tag == "osTarget" }
        val imageView = findViews(target).filterIsInstance<ImageView>().single { it.visibility == View.VISIBLE }

        assertTrue(serviceInfo.icon != 0)
        assertEquals(serviceInfo.icon, shadowOf(imageView.drawable).createdFromResId)
    }

    @Test
    fun disallowedUnknownSourcesModeDoesNotReturnToMainActivity() {
        setState(StateCase(true, true, true, false, true, LastOsScreen.NONE, false, "", "", "", false))
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()
        button(activity).performClick()

        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, shadowOf(activity).nextStartedActivity.action)
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        controller.pause().resume()
        assertEquals("Open settings", button(activity).text.toString())
    }

    @Test
    fun returnsToMainActivityWhenUnknownSourcesBecomeAllowed() {
        setState(StateCase(true, true, true, false, true, LastOsScreen.NONE, false, "", "", "", false))
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val operation = AppOpsManager.permissionToOp(Manifest.permission.REQUEST_INSTALL_PACKAGES)!!

        shadowOf(appOps).setMode(operation, Process.myUid(), context.packageName, AppOpsManager.MODE_ERRORED)
        button(activity).performClick()
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, shadowOf(activity).nextStartedActivity.action)
        shadowOf(activity).clearNextStartedActivities()
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        shadowOf(appOps).setMode(operation, Process.myUid(), context.packageName, AppOpsManager.MODE_ALLOWED)

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(MainActivity::class.java.name, started.component?.className)
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            started.flags,
        )
        shadowOf(activity).clearNextStartedActivities()
        shadowOf(appOps).setMode(operation, Process.myUid(), context.packageName, AppOpsManager.MODE_ERRORED)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().resume()
    }

    @Test
    fun doesNotReturnToMainActivityWhenUnknownSourcesRemainDisallowedAfterModeChange() {
        setState(StateCase(true, true, true, false, true, LastOsScreen.NONE, false, "", "", "", false))
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val operation = AppOpsManager.permissionToOp(Manifest.permission.REQUEST_INSTALL_PACKAGES)!!

        button(activity).performClick()
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, shadowOf(activity).nextStartedActivity.action)
        shadowOf(activity).clearNextStartedActivities()
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        shadowOf(appOps).setMode(operation, Process.myUid(), context.packageName, AppOpsManager.MODE_ALLOWED)

        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().resume()
    }

    @Test
    fun doesNotReturnToMainActivityWhenSetupIsCompleteAfterUnknownSourcesChange() {
        setState(StateCase(true, true, true, false, true, LastOsScreen.NONE, false, "", "", "", false))
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val operation = AppOpsManager.permissionToOp(Manifest.permission.REQUEST_INSTALL_PACKAGES)!!

        button(activity).performClick()
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, shadowOf(activity).nextStartedActivity.action)
        shadowOf(activity).clearNextStartedActivities()
        SetupGuidancePreferences(context).speechTestPassed = true
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        shadowOf(appOps).setMode(operation, Process.myUid(), context.packageName, AppOpsManager.MODE_ALLOWED)

        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().resume()
    }

    @Test
    fun settingsLinkOpensSettingsActivityOnTheSpeechTest() {
        setState(StateCase(true, true, true, true, true, LastOsScreen.NONE, false, "", "", "", false))
        val tryActivity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val tryViews = findViews(tryActivity.window.decorView)
        val tryEditText = tryViews.filterIsInstance<EditText>().single()

        assertEquals(View.GONE, tryViews.filterIsInstance<TextView>().first { it.text.toString() == "Settings" }.visibility)
        assertEquals(1, tryViews.count { it is EditText && it.visibility == View.VISIBLE })
        assertTrue(
            tryViews.none {
                it.visibility == View.VISIBLE && it.isClickable && it !== tryEditText
            },
        )

        SetupGuidancePreferences(context).speechTestPassed = true
        tryActivity.finish()
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val doneViews = findViews(activity.window.decorView)
        val settingsLink = doneViews.filterIsInstance<TextView>().first { it.text.toString() == "Settings" }

        assertEquals(View.VISIBLE, settingsLink.visibility)
        settingsLink.performClick()

        assertEquals(SettingsActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)
    }

    @Test
    fun typedSpeechTestTextDoesNotFinishTheStep() {
        setState(StateCase(true, true, true, true, true, LastOsScreen.NONE, false, "", "", "", false))
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()

        val editText = findViews(activity.window.decorView).filterIsInstance<EditText>().single()
        assertFalse(editText.showSoftInputOnFocus)
        assertTrue(editText.hasFocus())
        editText.setText("This is a dictated sentence.")

        val views = findViews(activity.window.decorView)
        assertTrue(views.any { it is TextView && it.text.toString() == "Try voice input" })
        assertTrue(views.none { it is TextView && it.text.toString() == "Voice input works" })
        assertEquals(View.VISIBLE, button(activity).visibility)
        assertEquals(View.VISIBLE, editText.visibility)
        assertEquals("This is a dictated sentence.", editText.text.toString())
        assertFalse(SetupGuidancePreferences(context).speechTestPassed)
    }

    @Test
    fun pastedSpeechTestTextDoesNotFinishTheStep() {
        setState(StateCase(true, true, true, true, true, LastOsScreen.NONE, false, "", "", "", false))
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val editText = findViews(activity.window.decorView).filterIsInstance<EditText>().single()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("text", "Pasted speech test text."))

        assertTrue(editText.onTextContextMenuItem(android.R.id.paste))

        val views = findViews(activity.window.decorView)
        assertTrue(views.any { it is TextView && it.text.toString() == "Try voice input" })
        assertTrue(views.none { it is TextView && it.text.toString() == "Voice input works" })
        assertEquals("Pasted speech test text.", editText.text.toString())
        assertFalse(SetupGuidancePreferences(context).speechTestPassed)
    }

    @Test
    fun blankSpeechTestTextDoesNotFinishTheStep() {
        listOf("", "   ").forEach { text ->
            SetupGuidancePreferences(context).speechTestPassed = false
            setState(StateCase(true, true, true, true, true, LastOsScreen.NONE, false, "", "", "", false))
            val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
            val editText = findViews(activity.window.decorView).filterIsInstance<EditText>().single()
            editText.setText(text)

            assertTrue(findViews(activity.window.decorView).any { it is TextView && it.text.toString() == "Try voice input" })
            assertEquals(View.VISIBLE, editText.visibility)
            assertFalse(SetupGuidancePreferences(context).speechTestPassed)
            activity.finish()
        }
    }

    @Test
    fun speechTestDonePersistsAcrossNewActivity() {
        setState(StateCase(true, true, true, true, true, LastOsScreen.NONE, false, "", "", "", false))
        val firstController = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val firstActivity = firstController.get()
        val editText = findViews(firstActivity.window.decorView).filterIsInstance<EditText>().single()
        editText.setText("A dictated sentence.")
        assertFalse(SetupGuidancePreferences(context).speechTestPassed)
        SetupGuidancePreferences(context).speechTestPassed = true
        firstController.pause().resume()
        assertTrue(findViews(firstActivity.window.decorView).any { it is TextView && it.text.toString() == "Voice input works" })
        firstActivity.finish()

        val secondActivity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val views = findViews(secondActivity.window.decorView)
        assertTrue(views.any { it is TextView && it.text.toString() == "Voice input works" })
        assertTrue(views.any { it is TextView && it.text.toString() == "Tap 🎙 in any app to dictate, and tap 🔴 to stop." })
        assertEquals(View.GONE, button(secondActivity).visibility)
        assertEquals("A dictated sentence.", views.filterIsInstance<EditText>().single { it.visibility == View.VISIBLE }.text.toString())
    }

    @Test
    fun permanentlyDeniedMicrophoneShowsAppInfoPermissionAction() {
        setState(StateCase(true, false, true, true, true, LastOsScreen.NONE, false, "", "", "", false))
        SetupGuidancePreferences(context).microphoneDeniedPermanently = true

        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val views = findViews(activity.window.decorView)

        assertTrue(views.any { it is TextView && it.text.toString() == "On the next screen, tap" })
        val target = views.single { it.visibility == View.VISIBLE && it.tag == "osTarget" }
        assertTrue(findViews(target).filterIsInstance<TextView>().any { it.text.toString() == "Permissions" })
        assertEquals("Open app info", views.filterIsInstance<Button>().single().text.toString())
    }

    @Test
    fun permanentlyDeniedNotificationsShowsAppInfoPermissionAction() {
        setState(StateCase(true, true, false, true, true, LastOsScreen.NONE, false, "", "", "", false))
        SetupGuidancePreferences(context).notificationsDeniedPermanently = true

        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val views = findViews(activity.window.decorView)

        assertTrue(views.any { it is TextView && it.text.toString() == "On the next screen, tap" })
        val target = views.single { it.visibility == View.VISIBLE && it.tag == "osTarget" }
        assertTrue(findViews(target).filterIsInstance<TextView>().any { it.text.toString() == "Permissions" })
        assertEquals("Open app info", views.filterIsInstance<Button>().single().text.toString())
    }

    private fun setState(state: StateCase) {
        SpeechRecognizerStatusShadow.recognitionAvailable = state.speechAvailable
        val application = context.applicationContext as Application
        if (state.microphoneAllowed) shadowOf(application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        else shadowOf(application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        if (state.notificationsAllowed) shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        else shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(context.packageManager).setCanRequestPackageInstalls(state.unknownSourcesAllowed)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, if (state.accessibilityEnabled) serviceComponent() else "")
        SetupGuidancePreferences(context).lastOsScreen = state.lastOsScreen
    }

    private fun serviceComponent() = "${context.packageName}/com.hiromishikata.meetingvoiceinput.adapter.accessibility.DictationAccessibilityService"
    private fun button(activity: MainActivity) = findViews(activity.window.decorView).filterIsInstance<Button>().single()
    private fun findViews(view: View): List<View> = listOf(view) + if (view is android.view.ViewGroup) (0 until view.childCount).flatMap { findViews(view.getChildAt(it)) } else emptyList()
    private data class OsTargetCase(val lastOsScreen: LastOsScreen, val microphoneAllowed: Boolean, val notificationsAllowed: Boolean, val unknownSourcesAllowed: Boolean, val accessibilityEnabled: Boolean, val targetText: String?, val hasTarget: Boolean, val hasImage: Boolean, val instruction: String? = null, val microphoneDeniedPermanently: Boolean = false)
    private data class StateCase(val speechAvailable: Boolean, val microphoneAllowed: Boolean, val notificationsAllowed: Boolean, val unknownSourcesAllowed: Boolean, val accessibilityEnabled: Boolean, val lastOsScreen: LastOsScreen, val updateReady: Boolean, val title: String, val instruction: String, val button: String?, val settingsVisible: Boolean)
}
