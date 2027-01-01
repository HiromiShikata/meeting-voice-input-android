package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.hiromishikata.meetingvoiceinput.R
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import com.hiromishikata.meetingvoiceinput.domain.InsertionMethod
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAccessibilityNodeInfo

@RunWith(RobolectricTestRunner::class)
class DictationInsertionTest {
    private lateinit var service: DictationAccessibilityService
    private val nodes = mutableListOf<AccessibilityNodeInfo>()

    @Before
    fun setUp() {
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        SetupGuidancePreferences(service).speechTestPassed = false
    }

    @After
    fun tearDown() {
        nodes.forEach(AccessibilityNodeInfo::recycle)
    }

    @Test
    fun successfulInsertionIntoTheAppSpeechTestFieldMarksTheSpeechTestPassed() {
        val node = node("", showingHint = false, selectionStart = 0, selectionEnd = 0, packageName = service.packageName, viewIdResourceName = speechTestFieldResourceName)
        listen(node) { action, _ -> action == AccessibilityNodeInfo.ACTION_SET_TEXT }

        assertEquals(InsertionMethod.SET_TEXT, service.insertIntoNode(node, "dictated"))
        assertTrue(SetupGuidancePreferences(service).speechTestPassed)
    }

    @Test
    fun successfulPasteInsertionIntoTheAppSpeechTestFieldMarksTheSpeechTestPassed() {
        val node = node("hint", showingHint = true, selectionStart = 0, selectionEnd = 0, packageName = service.packageName, viewIdResourceName = speechTestFieldResourceName)
        listen(node) { action, _ -> action == AccessibilityNodeInfo.ACTION_PASTE }

        assertEquals(InsertionMethod.PASTE_DICTATED_TEXT, service.insertIntoNode(node, "dictated"))
        assertTrue(SetupGuidancePreferences(service).speechTestPassed)
    }

    @Test
    fun successfulInsertionIntoAnotherAppDoesNotMarkTheSpeechTestPassed() {
        val node = node("", showingHint = false, selectionStart = 0, selectionEnd = 0, packageName = "com.example.other", viewIdResourceName = "com.example.other:id/${speechTestFieldId}")
        listen(node) { action, _ -> action == AccessibilityNodeInfo.ACTION_SET_TEXT }

        assertEquals(InsertionMethod.SET_TEXT, service.insertIntoNode(node, "dictated"))
        assertFalse(SetupGuidancePreferences(service).speechTestPassed)
    }

    @Test
    fun successfulInsertionIntoAnAppSettingsFieldDoesNotMarkTheSpeechTestPassed() {
        val settingsFieldResourceNames = listOf(null, "${service.packageName}:id/update_token_input")
        settingsFieldResourceNames.forEach { settingsFieldResourceName ->
            SetupGuidancePreferences(service).speechTestPassed = false
            val node = node("", showingHint = false, selectionStart = 0, selectionEnd = 0, packageName = service.packageName, viewIdResourceName = settingsFieldResourceName)
            listen(node) { action, _ -> action == AccessibilityNodeInfo.ACTION_SET_TEXT }

            assertEquals(InsertionMethod.SET_TEXT, service.insertIntoNode(node, "dictated"))
            assertFalse("settings field $settingsFieldResourceName", SetupGuidancePreferences(service).speechTestPassed)
        }
    }

    @Test
    fun failedInsertionDoesNotMarkTheSpeechTestPassed() {
        val node = node("", showingHint = false, selectionStart = 0, selectionEnd = 0, packageName = service.packageName)
        listen(node) { _, _ -> false }

        assertEquals(InsertionMethod.FAILED, service.insertIntoNode(node, "dictated"))
        assertFalse(SetupGuidancePreferences(service).speechTestPassed)
    }

    @Test
    fun insertsDictationWithoutAVisibleHintAndMovesSelectionToTheEnd() {
        val node = node("Hint", showingHint = true, selectionStart = 0, selectionEnd = 0)
        val setTextValues = mutableListOf<String>()
        val selectionValues = mutableListOf<Int>()
        listen(node) { action, arguments ->
            when (action) {
                AccessibilityNodeInfo.ACTION_SET_TEXT -> {
                    setTextValues += arguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString()
                    node.setText(setTextValues.last())
                    true
                }
                AccessibilityNodeInfo.ACTION_SET_SELECTION -> {
                    selectionValues += arguments.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT)
                    node.setTextSelection(selectionValues.last(), arguments.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT))
                    true
                }
                else -> false
            }
        }

        assertEquals(InsertionMethod.SET_TEXT, service.insertIntoNode(node, "dictated"))
        val setTextArgs = actionArguments(node, AccessibilityNodeInfo.ACTION_SET_TEXT)
        val selectionArgs = actionArguments(node, AccessibilityNodeInfo.ACTION_SET_SELECTION)
        assertEquals("dictated", setTextArgs.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString())
        assertEquals(8, selectionArgs.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT))
    }

    @Test
    fun insertsDictationAtTheExistingCursor() {
        val node = node("hello", showingHint = false, selectionStart = 2, selectionEnd = 2)
        val setTextValues = mutableListOf<String>()
        val selectionValues = mutableListOf<Int>()
        listen(node) { action, arguments ->
            when (action) {
                AccessibilityNodeInfo.ACTION_SET_TEXT -> {
                    setTextValues += arguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString()
                    true
                }
                AccessibilityNodeInfo.ACTION_SET_SELECTION -> {
                    selectionValues += arguments.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT)
                    true
                }
                else -> false
            }
        }

        service.insertIntoNode(node, "X")

        val setTextArgs = actionArguments(node, AccessibilityNodeInfo.ACTION_SET_TEXT)
        val selectionArgs = actionArguments(node, AccessibilityNodeInfo.ACTION_SET_SELECTION)
        assertEquals("heXllo", setTextArgs.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString())
        assertEquals(3, selectionArgs.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT))
    }

    @Test
    fun consecutiveDictationsUseTheSelectionLeftByThePreviousInsertion() {
        val node = node("", showingHint = false, selectionStart = 0, selectionEnd = 0)
        val setTextValues = mutableListOf<String>()
        listen(node) { action, arguments ->
            when (action) {
                AccessibilityNodeInfo.ACTION_SET_TEXT -> {
                    node.setText(arguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE))
                    setTextValues += node.text.toString()
                    true
                }
                AccessibilityNodeInfo.ACTION_SET_SELECTION -> {
                    val selection = arguments.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT)
                    node.setTextSelection(selection, selection)
                    true
                }
                else -> false
            }
        }

        service.insertIntoNode(node, "first")
        service.insertIntoNode(node, "second")

        assertEquals(listOf("first", "firstsecond"), setTextValues)
        assertEquals("firstsecond", node.text.toString())
        assertEquals(11, node.textSelectionStart)
        assertEquals(11, node.textSelectionEnd)
    }

    @Test
    fun appendsWhenTheNodeReportsNoSelection() {
        val node = node("existing", showingHint = false, selectionStart = -1, selectionEnd = -1)
        var setTextValue = ""
        listen(node) { action, arguments ->
            if (action == AccessibilityNodeInfo.ACTION_SET_TEXT) {
                setTextValue = arguments.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString()
                true
            } else {
                true
            }
        }

        service.insertIntoNode(node, " appended")

        assertEquals("existing appended", setTextValue)
    }

    @Test
    fun pasteFallbackCopiesOnlyTheDictatedText() {
        val node = node("hint", showingHint = true, selectionStart = 0, selectionEnd = 0)
        listen(node) { action, _ -> action == AccessibilityNodeInfo.ACTION_PASTE }

        assertEquals(InsertionMethod.PASTE_DICTATED_TEXT, service.insertIntoNode(node, "dictated"))
        val clipboard = service.getSystemService(ClipboardManager::class.java)
        assertEquals("dictated", clipboard.primaryClip!!.getItemAt(0).coerceToText(service).toString())
        assertTrue(shadowOf(node).getPerformedActionsWithArgs().any { it.first == AccessibilityNodeInfo.ACTION_PASTE })
    }

    @Test
    fun pasteFallbackMarksTheDictationClipboardTextAsSensitive() {
        val node = node("hint", showingHint = true, selectionStart = 0, selectionEnd = 0)
        listen(node) { action, _ -> action == AccessibilityNodeInfo.ACTION_PASTE }

        service.insertIntoNode(node, "dictated")

        val clip = service.getSystemService(ClipboardManager::class.java).primaryClip!!
        assertTrue(clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true)
        assertEquals("dictated", clip.getItemAt(0).coerceToText(service).toString())
    }

    private val speechTestFieldResourceName: String get() = service.resources.getResourceName(R.id.speech_test_input)
    private val speechTestFieldId: String get() = service.resources.getResourceEntryName(R.id.speech_test_input)

    private fun node(text: String, showingHint: Boolean, selectionStart: Int, selectionEnd: Int, packageName: String? = null, viewIdResourceName: String? = null): AccessibilityNodeInfo {
        return AccessibilityNodeInfo.obtain().apply {
            setText(text)
            packageName?.let(::setPackageName)
            viewIdResourceName?.let(::setViewIdResourceName)
            setShowingHintText(showingHint)
            setTextSelection(selectionStart, selectionEnd)
            nodes += this
        }
    }

    private fun listen(node: AccessibilityNodeInfo, listener: (Int, Bundle) -> Boolean) {
        shadowOf(node).setOnPerformActionListener(ShadowAccessibilityNodeInfo.OnPerformActionListener { action, arguments -> listener(action, arguments ?: Bundle()) })
    }

    private fun actionArguments(node: AccessibilityNodeInfo, action: Int): Bundle {
        return shadowOf(node).getPerformedActionsWithArgs().first { it.first == action }.second
    }
}
