package com.hiromishikata.meetingvoiceinput

import android.content.Context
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
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsActivityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun initializeWorkManagerAndPreferences() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        UpdatePreferences(context).apply { lastUpdateCheckMillis = 0L; lastUpdateCheckResult = ""; updateCheckTimeUtc = "00:00"; updateToken = "" }
    }

    @Test
    fun showsSettingsFieldsAndFreshInstallStatus() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val views = findViews(activity.window.decorView)
                assertTrue(views.filterIsInstance<TextView>().any { it.text.toString() == "Last update check: not run yet." })
                assertTrue(views.filterIsInstance<EditText>().any { it.hint.toString() == "Update check time UTC (HH:MM)" })
                assertTrue(views.filterIsInstance<EditText>().any { it.hint.toString() == "Update token (optional)" })
                assertTrue(views.filterIsInstance<Button>().any { it.text.toString() == "Check for updates now" })
                assertTrue(views.filterIsInstance<Button>().any { it.text.toString() == "Save settings" })
            }
        }
    }

    @Test
    fun validatesAndSavesTheUpdateCheckTime() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val time = findViews(activity.window.decorView).filterIsInstance<EditText>().first { it.hint.toString() == "Update check time UTC (HH:MM)" }
                time.setText("25:00")
                findButton(activity, "Save settings").performClick()
                assertEquals("Not saved. Update check time must use HH:MM format (00:00-23:59).", findText(activity, "Not saved."))
                time.setText("11:30")
                findButton(activity, "Save settings").performClick()
                assertEquals("Saved. Update check time: 11:30 UTC.", findText(activity, "Saved."))
            }
        }
    }

    private fun findButton(activity: SettingsActivity, label: String) = findViews(activity.window.decorView).filterIsInstance<Button>().first { it.text.toString() == label }
    private fun findText(activity: SettingsActivity, prefix: String) = findViews(activity.window.decorView).filterIsInstance<TextView>().first { it.text.startsWith(prefix) }.text.toString()
    private fun findViews(view: View): List<View> = listOf(view) + if (view is android.view.ViewGroup) (0 until view.childCount).flatMap { findViews(view.getChildAt(it)) } else emptyList()
}
