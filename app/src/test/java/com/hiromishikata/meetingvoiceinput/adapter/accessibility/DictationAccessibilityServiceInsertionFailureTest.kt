package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAccessibilityNodeInfo
import org.robolectric.shadows.ShadowLog
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [AccessibilityServiceShadow::class, StableAudioRecordShadow::class, FocusableAccessibilityNodeInfoShadow::class])
class DictationAccessibilityServiceInsertionFailureTest {
    private val originalSpeechSessions = DictationAccessibilityService.speechSessions
    private val listeners = mutableListOf<RecognitionListener>()
    private val nodes = mutableListOf<AccessibilityNodeInfo>()
    private lateinit var service: DictationAccessibilityService

    @Before
    fun setUp() {
        ShadowLog.clear()
        listeners.clear()
        AccessibilityServiceShadow.rootInActiveWindow = null
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true

            override fun create(context: Context, listener: RecognitionListener): SpeechSession {
                listeners += listener
                return object : SpeechSession {
                    override fun start(intent: Intent) = Unit
                    override fun finish() = Unit
                    override fun destroy() = Unit
                }
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        invoke("onServiceConnected")
        invoke("startDictation")
    }

    @After
    fun tearDown() {
        runCatching { service.onDestroy() }
        nodes.forEach(AccessibilityNodeInfo::recycle)
        AccessibilityServiceShadow.rootInActiveWindow = null
        DictationAccessibilityService.speechSessions = originalSpeechSessions
    }

    @Test
    fun refusalBySetTextAndPasteShowsInputErrorWhileDictationIsRunning() {
        val node = node("", true)
        listen(node) { action, _ ->
            action != AccessibilityNodeInfo.ACTION_SET_TEXT && action != AccessibilityNodeInfo.ACTION_PASTE
        }
        AccessibilityServiceShadow.rootInActiveWindow = node
        listeners[0].onSegmentResults(bundle("dictated"))

        assertEquals("Input error", button().text.toString())
    }

    @Test
    fun aProvisionalUtteranceWithoutFocusDoesNotReplaceEarlierText() {
        val node = node("earlier", false)
        val setTextValues = mutableListOf<String>()
        listen(node) { action, arguments ->
            if (action == AccessibilityNodeInfo.ACTION_SET_TEXT) {
                setTextValues += arguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString()
                true
            } else {
                true
            }
        }
        AccessibilityServiceShadow.rootInActiveWindow = node
        listeners[0].onSegmentResults(bundle("first"))
        AccessibilityServiceShadow.rootInActiveWindow = null
        listeners[0].onPartialResults(bundle("provisional"))
        listeners[0].onEndOfSpeech()
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2_001))
        listeners[0].onSegmentResults(bundle("final"))

        assertEquals(listOf("earlierfirst"), setTextValues)
    }

    @Test
    fun refusedReplacementLogsAnError() {
        val node = node("earlier", false)
        listen(node) { action, _ -> action != AccessibilityNodeInfo.ACTION_SET_TEXT }
        AccessibilityServiceShadow.rootInActiveWindow = node
        listeners[0].onSegmentResults(bundle("first"))
        AccessibilityServiceShadow.rootInActiveWindow = null
        listeners[0].onPartialResults(bundle("provisional"))
        listeners[0].onEndOfSpeech()
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2_001))
        ShadowLog.clear()
        listeners[0].onSegmentResults(bundle("final"))

        assertTrue(ShadowLog.getLogsForTag("DictationService").any { it.type == Log.ERROR })
    }

    @Test
    fun refusedProvisionalInsertionDoesNotDeleteExistingTextBeforeAcceptedFinalText() {
        val node = node("existing", false)
        var refuseInsertion = true
        val setTextValues = mutableListOf<String>()
        listen(node) { action, arguments ->
            if (action == AccessibilityNodeInfo.ACTION_SET_TEXT) {
                setTextValues += arguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString()
                !refuseInsertion
            } else if (action == AccessibilityNodeInfo.ACTION_PASTE) {
                !refuseInsertion
            } else {
                true
            }
        }
        AccessibilityServiceShadow.rootInActiveWindow = node
        listeners[0].onPartialResults(bundle("provisional"))
        listeners[0].onEndOfSpeech()
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2_001))
        refuseInsertion = false
        listeners[0].onSegmentResults(bundle("final"))

        assertEquals("existingfinal", setTextValues.last())
    }

    @Test
    fun refusedFinalReplacementShowsInputError() {
        val node = node("existing", false)
        var refuseReplacement = false
        listen(node) { action, arguments ->
            if (action == AccessibilityNodeInfo.ACTION_SET_TEXT) {
                if (refuseReplacement) {
                    false
                } else {
                    mutate(node) {
                        node.setText(arguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE))
                    }
                    true
                }
            } else {
                true
            }
        }
        AccessibilityServiceShadow.rootInActiveWindow = node
        listeners[0].onPartialResults(bundle("provisional"))
        listeners[0].onEndOfSpeech()
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2_001))
        refuseReplacement = true
        listeners[0].onSegmentResults(bundle("final"))

        assertEquals("Input error", button().text.toString())
    }

    private fun node(text: String, showingHint: Boolean): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        setText(text)
        setShowingHintText(showingHint)
        setTextSelection(text.length, text.length)
        setFocused(true)
        javaClass.getMethod("setSealed", Boolean::class.javaPrimitiveType).invoke(this, true)
        nodes += this
    }

    private fun listen(node: AccessibilityNodeInfo, listener: (Int, Bundle) -> Boolean) {
        shadowOf(node).setOnPerformActionListener(ShadowAccessibilityNodeInfo.OnPerformActionListener { action, arguments -> listener(action, arguments ?: Bundle()) })
    }

    private fun mutate(node: AccessibilityNodeInfo, mutation: () -> Unit) {
        val setSealed = node.javaClass.getMethod("setSealed", Boolean::class.javaPrimitiveType)
        setSealed.invoke(node, false)
        try {
            mutation()
        } finally {
            setSealed.invoke(node, true)
        }
    }

    private fun bundle(text: String) = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text))
    }

    private fun button() = DictationAccessibilityService::class.java.getDeclaredField("button")
        .apply { isAccessible = true }
        .get(service) as android.widget.TextView

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }
}

@Implements(AccessibilityNodeInfo::class)
class FocusableAccessibilityNodeInfoShadow : ShadowAccessibilityNodeInfo() {
    @RealObject
    private lateinit var node: AccessibilityNodeInfo

    @org.robolectric.annotation.Implementation
    fun findFocus(focus: Int): AccessibilityNodeInfo? = if (focus == AccessibilityNodeInfo.FOCUS_INPUT) node else null
}
