package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.view.accessibility.AccessibilityNodeInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAccessibilityNodeInfo

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [AccessibilityServiceShadow::class, StableAudioRecordShadow::class, FocusableAccessibilityNodeInfoShadow::class])
class DictationAccessibilityServiceUserEditTest {
    private val originalSpeechSessions = DictationAccessibilityService.speechSessions
    private val listeners = mutableListOf<RecognitionListener>()
    private val nodes = mutableListOf<AccessibilityNodeInfo>()
    private lateinit var service: DictationAccessibilityService

    @Before
    fun setUp() {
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
    fun finalUtteranceReplacesProvisionalTextAfterUserTypesBeforeIt() {
        val node = node("before")
        listen(node)
        AccessibilityServiceShadow.rootInActiveWindow = node

        listeners[0].onPartialResults(bundle("provisional"))
        listeners[0].onEndOfSpeech()
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2_001))

        assertEquals("beforeprovisional", node.text.toString())
        mutate(node) {
            node.setText("beforeXprovisional")
            node.setTextSelection("beforeX".length, "beforeX".length)
        }
        assertEquals("beforeXprovisional", node.text.toString())
        assertEquals("beforeX".length, node.textSelectionStart)
        listeners[0].onSegmentResults(bundle("final"))

        assertEquals("beforeXfinal", node.text.toString())
        assertFalse(node.text.toString().contains("provisional"))
    }

    @Test
    fun finalUtteranceIsInsertedAtCursorAfterUserEditsAwayProvisionalText() {
        val node = node("before")
        listen(node)
        AccessibilityServiceShadow.rootInActiveWindow = node

        listeners[0].onPartialResults(bundle("provisional"))
        listeners[0].onEndOfSpeech()
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2_001))

        assertEquals("beforeprovisional", node.text.toString())
        mutate(node) {
            node.setText("beforeedited")
            node.setTextSelection("beforeedited".length, "beforeedited".length)
        }
        assertEquals("beforeedited", node.text.toString())
        assertEquals("beforeedited".length, node.textSelectionStart)
        listeners[0].onSegmentResults(bundle("final"))

        assertEquals("beforeeditedfinal", node.text.toString())
        assertFalse(node.text.toString().contains("provisional"))
    }

    private fun node(text: String): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        setText(text)
        setShowingHintText(false)
        setTextSelection(text.length, text.length)
        setFocused(true)
        javaClass.getMethod("setSealed", Boolean::class.javaPrimitiveType).invoke(this, true)
        nodes += this
    }

    private fun listen(node: AccessibilityNodeInfo) {
        shadowOf(node).setOnPerformActionListener(ShadowAccessibilityNodeInfo.OnPerformActionListener { action, arguments ->
            val actionArguments = arguments ?: Bundle()
            when (action) {
                AccessibilityNodeInfo.ACTION_SET_TEXT -> {
                    mutate(node) {
                        node.setText(actionArguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE))
                    }
                    true
                }
                AccessibilityNodeInfo.ACTION_SET_SELECTION -> {
                    mutate(node) {
                        node.setTextSelection(
                            actionArguments.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT),
                            actionArguments.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT),
                        )
                    }
                    true
                }
                else -> true
            }
        })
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

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }
}
