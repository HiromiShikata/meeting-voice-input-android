package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainActivityUpdateTokenFieldTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun showsTheOptionalUpdateTokenHintOnTheSettingsScreen() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val passwordEditTexts = mutableListOf<EditText>()

                fun collectPasswordEditTexts(view: View) {
                    if (view is EditText && view.inputType and InputType.TYPE_MASK_VARIATION == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
                        passwordEditTexts.add(view)
                    }
                    if (view is ViewGroup) {
                        for (childIndex in 0 until view.childCount) {
                            collectPasswordEditTexts(view.getChildAt(childIndex))
                        }
                    }
                }

                collectPasswordEditTexts(activity.window.decorView)

                assertEquals(1, passwordEditTexts.size)
                assertEquals("Update token (optional)", passwordEditTexts.single().hint.toString())
            }
        }
    }
}
