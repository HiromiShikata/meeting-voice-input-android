package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.media.AudioRecord
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.view.MotionEvent
import android.view.Gravity
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.hiromishikata.meetingvoiceinput.MainActivity
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [AccessibilityServiceShadow::class, TouchAudioRecordShadow::class])
class DictationAccessibilityServiceTouchTest {
    private val originalSpeechSessions = DictationAccessibilityService.speechSessions
    private lateinit var service: DictationAccessibilityService
    private lateinit var recognitionListener: RecognitionListener

    @Before
    fun setUp() {
        SetupGuidancePreferences(ApplicationProvider.getApplicationContext()).apply {
            speechTestPassed = false
        }
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().putBoolean("awaitingAccessibilityEnable", false).commit()
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true
            override fun create(context: Context, listener: RecognitionListener) = object : SpeechSession {
                init { recognitionListener = listener }
                override fun start(intent: Intent) = Unit
                override fun finish() = Unit
                override fun destroy() = Unit
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        invoke("onServiceConnected")
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
    }

    @After
    fun tearDown() {
        invoke("stopDictation")
        runCatching { service.onDestroy() }
        DictationAccessibilityService.speechSessions = originalSpeechSessions
    }

    @Test
    fun movementWithinTouchSlopIsATapWithoutMovingTheButton() {
        val button = button()
        val initial = buttonLocation(button)
        val slop = ViewConfiguration.get(service).scaledTouchSlop

        dispatch(button, MotionEvent.ACTION_DOWN, 100f, 100f)
        dispatch(button, MotionEvent.ACTION_MOVE, 100f + slop, 100f)
        dispatch(button, MotionEvent.ACTION_UP, 100f + slop, 100f)

        assertEquals(initial, buttonLocation(button))
        assertEquals("🔴", button.text.toString())
    }

    @Test
    fun tapWithoutMovementTogglesListening() {
        val button = button()

        dispatch(button, MotionEvent.ACTION_DOWN, 100f, 100f)
        dispatch(button, MotionEvent.ACTION_UP, 100f, 100f)

        assertEquals("🔴", button.text.toString())
    }

    @Test
    fun keepsTheListeningLabelWhenPartialTextIsBlank() {
        val button = button()

        dispatch(button, MotionEvent.ACTION_DOWN, 100f, 100f)
        dispatch(button, MotionEvent.ACTION_UP, 100f, 100f)
        recognitionListener.onPartialResults(Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(""))
        })

        assertEquals("🔴", button.text.toString())
    }

    @Test
    fun returnsToMainActivityWhenAccessibilityWasRequestedAndSetupIsUnfinished() {
        val preferences = SetupGuidancePreferences(service)
        service.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().putBoolean("awaitingAccessibilityEnable", true).commit()
        preferences.speechTestPassed = false

        invoke("onServiceConnected")

        val started = shadowOf(service.application).nextStartedActivity
        assertNotNull(started)
        assertEquals(MainActivity::class.java.name, started.component?.className)
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            started.flags,
        )
        assertFalse(service.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).getBoolean("awaitingAccessibilityEnable", false))
    }

    @Test
    fun doesNotReturnToMainActivityWhenAccessibilityOnlyReconnects() {
        val preferences = SetupGuidancePreferences(service)
        service.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().putBoolean("awaitingAccessibilityEnable", false).commit()
        preferences.speechTestPassed = false

        invoke("onServiceConnected")

        assertNull(shadowOf(service.application).nextStartedActivity)
        assertFalse(service.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).getBoolean("awaitingAccessibilityEnable", false))
    }

    @Test
    fun doesNotReturnToMainActivityAfterSetupIsComplete() {
        val preferences = SetupGuidancePreferences(service)
        service.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().putBoolean("awaitingAccessibilityEnable", true).commit()
        preferences.speechTestPassed = true

        invoke("onServiceConnected")

        assertNull(shadowOf(service.application).nextStartedActivity)
        assertFalse(service.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).getBoolean("awaitingAccessibilityEnable", false))
    }

    @Test
    fun slowMovementThatAccumulatesBeyondTouchSlopMovesWithoutStartingListening() {
        val button = button()
        val initial = buttonLocation(button)
        val slop = ViewConfiguration.get(service).scaledTouchSlop

        dispatch(button, MotionEvent.ACTION_DOWN, 100f, 100f)
        repeat(slop + 1) { step ->
            dispatch(button, MotionEvent.ACTION_MOVE, 101f + step, 100f)
        }
        dispatch(button, MotionEvent.ACTION_UP, 101f + slop, 100f)

        assertNotEquals(initial, buttonLocation(button))
        assertEquals("🎙", button.text.toString())
    }

    @Test
    fun draggingLeftAndDownMovesTheEndAnchoredButtonByTheFingerDisplacement() {
        val button = button()
        val initial = buttonLocation(button)
        val params = button.layoutParams as WindowManager.LayoutParams
        val distance = ViewConfiguration.get(service).scaledTouchSlop + 20

        assertEquals(Gravity.CENTER_VERTICAL or Gravity.END, params.gravity)

        dispatch(button, MotionEvent.ACTION_DOWN, 100f, 100f)
        dispatch(button, MotionEvent.ACTION_MOVE, 100f - distance, 100f + distance)
        dispatch(button, MotionEvent.ACTION_UP, 100f - distance, 100f + distance)

        assertEquals(initial.first + distance, params.x)
        assertEquals(initial.second + distance, params.y)
    }

    @Test
    fun excludesTheLaidOutButtonFromSystemGestureInterception() {
        val button = button()
        val width = 240
        val height = 96

        button.layout(0, 0, width, height)

        assertEquals(listOf(Rect(0, 0, width, height)), button.systemGestureExclusionRects)
    }

    private fun button(): TextView = DictationAccessibilityService::class.java.getDeclaredField("button")
        .apply { isAccessible = true }
        .get(service) as TextView

    private fun buttonLocation(button: TextView): Pair<Int, Int> {
        val params = button.layoutParams as WindowManager.LayoutParams
        return params.x to params.y
    }

    private fun dispatch(button: TextView, action: Int, rawX: Float, rawY: Float) {
        button.dispatchTouchEvent(MotionEvent.obtain(0, 0, action, rawX, rawY, 0))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }
}

@org.robolectric.annotation.Implements(AudioRecord::class)
class TouchAudioRecordShadow {
    companion object {
        @JvmStatic
        @org.robolectric.annotation.Implementation
        fun native_get_min_buff_size(sampleRateInHz: Int, channelConfig: Int, audioFormat: Int): Int = 3200
    }

    @org.robolectric.annotation.Implementation
    fun native_start(event: Int, syncEvent: Int): Int = 0

    @org.robolectric.annotation.Implementation
    fun native_setup(vararg arguments: Any?): Int = 0

    @org.robolectric.annotation.Implementation
    fun native_read_in_byte_array(audioData: ByteArray, offsetInBytes: Int, sizeInBytes: Int, blocking: Boolean): Int = 0

    @org.robolectric.annotation.Implementation
    fun native_stop() = Unit

    @org.robolectric.annotation.Implementation
    fun native_release() = Unit
}
