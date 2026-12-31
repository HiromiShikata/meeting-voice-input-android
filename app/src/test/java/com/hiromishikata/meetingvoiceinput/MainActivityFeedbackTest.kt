package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.app.Application
import android.content.Context
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [SpeechRecognizerStatusShadow::class])
class MainActivityFeedbackTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        SpeechRecognizerStatusShadow.recognitionAvailable = true
        shadowOf(context.applicationContext as Application).grantPermissions(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
    }

    @Test
    fun showsTheNextAccessibilityStepWhileTheServiceIsDisabled() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("On the next screen, tap", findVisibleTextView(activity.window.decorView, "On the next screen, tap").text.toString())
                assertEquals("Meeting Voice Input", findVisibleTextView(activity.window.decorView, "Meeting Voice Input").text.toString())
                assertEquals("Open accessibility settings", findButton(activity.window.decorView, "Open accessibility settings").text.toString())
            }
        }
    }

    @Test
    fun microphonePermissionHasItsOwnNextAction() {
        shadowOf(context.applicationContext as Application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("Allow microphone", findButton(activity.window.decorView, "Allow microphone").text.toString())
            }
        }
    }

    @Test
    fun settingsScreenReportsARejectedTimeAndAConfirmedSave() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val time = findEditText(activity.window.decorView, "Update check time UTC (HH:MM)")
                time.setText("25:00")
                findButton(activity.window.decorView, "Save settings").performClick()
                assertTrue(findTextView(activity.window.decorView, "Not saved.").text.toString().startsWith("Not saved."))

                time.setText("11:30")
                findButton(activity.window.decorView, "Save settings").performClick()
                assertEquals(
                    "Saved. Update check time: 11:30 UTC.",
                    findTextView(activity.window.decorView, "Saved.").text.toString(),
                )
            }
        }
    }

    @Test
    fun settingsScreenReportsThatTheCheckStarted() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                findButton(activity.window.decorView, "Check for updates now").performClick()
                assertEquals(
                    "Update check started.",
                    findTextView(activity.window.decorView, "Update check started.").text.toString(),
                )
            }
        }
    }

    @Test
    fun settingsScreenShowsTheInstalledVersionAndTheResultOfTheLastUpdateCheck() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        UpdatePreferences(application).apply {
            lastUpdateCheckMillis = 1767225600000L
            lastUpdateCheckResult = "Up to date. Latest release: v21."
        }
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val decor = activity.window.decorView
                assertTrue(findTextView(decor, "Installed version:").text.toString().contains("versionCode"))
                assertEquals(
                    "Last update check: 2026-01-01 00:00 UTC\nResult: Up to date. Latest release: v21.",
                    findTextView(decor, "Last update check:").text.toString(),
                )
            }
        }
    }

    private fun findTextView(view: View, prefix: String): TextView {
        val found = findViews(view).filterIsInstance<TextView>().firstOrNull { it.text.startsWith(prefix) }
        return requireNotNull(found) { "no text starting with $prefix" }
    }

    private fun findVisibleTextView(view: View, text: String): TextView =
        findViews(view).filterIsInstance<TextView>().first { it.visibility == View.VISIBLE && it.text.toString() == text }

    private fun findButton(view: View, label: String): Button {
        val found = findViews(view).filterIsInstance<Button>().firstOrNull { it.text.toString() == label }
        return requireNotNull(found) { "no button labelled $label" }
    }

    private fun findEditText(view: View, hint: String): EditText {
        val found = findViews(view).filterIsInstance<EditText>().firstOrNull { it.hint?.toString() == hint }
        return requireNotNull(found) { "no field with hint $hint" }
    }

    private fun findViews(view: View): List<View> = listOf(view) + if (view is android.view.ViewGroup) {
        (0 until view.childCount).flatMap { findViews(view.getChildAt(it)) }
    } else {
        emptyList()
    }
}
