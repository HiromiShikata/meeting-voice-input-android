package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ClipDescription
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.PersistableBundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import com.hiromishikata.meetingvoiceinput.MainActivity
import com.hiromishikata.meetingvoiceinput.R
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import com.hiromishikata.meetingvoiceinput.domain.AudioBacklog
import com.hiromishikata.meetingvoiceinput.domain.DictationAction
import com.hiromishikata.meetingvoiceinput.domain.DictationFlow
import com.hiromishikata.meetingvoiceinput.domain.DictationStart
import com.hiromishikata.meetingvoiceinput.domain.DictationStartMessages
import com.hiromishikata.meetingvoiceinput.domain.DictationStartPlanner
import com.hiromishikata.meetingvoiceinput.domain.InsertionMethod
import com.hiromishikata.meetingvoiceinput.domain.InsertionMethodPlanner
import com.hiromishikata.meetingvoiceinput.domain.TextInsertion
import com.hiromishikata.meetingvoiceinput.domain.TextInsertionGuard
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

class DictationAccessibilityService : AccessibilityService() {
    private var button: TextView? = null
    private var recorder: AudioRecord? = null
    private var recordingLoop: RecordingLoop? = null
    private var recognition: SpeechSession? = null
    private var sessionPipe: RecognitionPipe? = null
    private var sessionFeeder: SessionFeeder? = null
    private var sessionInput: java.io.InputStream? = null
    private var currentSessionId = 0
    private var preparedSessionId: Int? = null
    private var active = false
    private var draining = false
    private var flow = DictationFlow()
    private var pendingNode: AccessibilityNodeInfo? = null
    private var pendingStart = -1
    private var pendingEnd = -1
    private var pendingText: String? = null
    private var backlog = AudioBacklog(BACKLOG_CAPACITY_BYTES)
    private val handler = Handler(Looper.getMainLooper())
    private val drainDeadline = Runnable { if (draining) completeFlow(flow.abort()) }
    private var pendingSegmentWait: Runnable? = null
    private var downX = 0f
    private var downY = 0f
    private var dragging = false

    override fun onServiceConnected() {
        val preferences = SetupGuidancePreferences(this)
        val shouldReturnToSetup = preferences.awaitingAccessibilityEnable && !preferences.speechTestPassed
        preferences.awaitingAccessibilityEnable = false
        if (shouldReturnToSetup) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        serviceInfo = serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
        val windowManager = getSystemService(WindowManager::class.java)
        val params = WindowManager.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END }
        button = TextView(this).apply {
            text = "🎙"
            textSize = 24f
            setPadding(24, 12, 24, 12)
            addOnLayoutChangeListener { view, left, top, right, bottom, _, _, _, _ -> view.systemGestureExclusionRects = listOf(Rect(0, 0, right - left, bottom - top)) }
            var initialX = params.x
            var initialY = params.y
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; initialX = params.x; initialY = params.y; dragging = false; true }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        if (!dragging && (abs(dx) > ViewConfiguration.get(this@DictationAccessibilityService).scaledTouchSlop || abs(dy) > ViewConfiguration.get(this@DictationAccessibilityService).scaledTouchSlop)) dragging = true
                        if (dragging) { params.x = initialX - dx.roundToInt(); params.y = initialY + dy.roundToInt(); windowManager.updateViewLayout(this, params) }
                        true
                    }
                    MotionEvent.ACTION_UP -> { if (!dragging && !draining) { if (active) stopDictation() else startDictation() }; true }
                    else -> true
                }
            }
        }
        windowManager.addView(button, params)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = abortDictation()
    override fun onDestroy() { abortDictation(); button?.let { getSystemService(WindowManager::class.java).removeView(it) }; super.onDestroy() }

    private fun startDictation() {
        val start = DictationStartPlanner.plan(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED, speechSessions.isAvailable(this))
        if (start != DictationStart.START) { showStartProblem(start); return }
        active = true
        draining = false
        button?.text = "🔴"
        flow = DictationFlow()
        backlog = AudioBacklog(BACKLOG_CAPACITY_BYTES)
        val firstSession = flow.start().single() as DictationAction.StartSession
        try {
            recognition = speechSessions.create(this, DictationRecognitionListener(firstSession.id))
            preparedSessionId = firstSession.id
        } catch (error: Exception) {
            handleRecordingStartFailure(error)
            return
        }
        if (!startRecorder()) return
        applyActions(listOf(firstSession.copy(recreateRecognizer = false)))
    }

    private fun showStartProblem(start: DictationStart) {
        button?.text = DictationStartMessages.buttonLabel(start)
        Toast.makeText(this, DictationStartMessages.explanation(start), Toast.LENGTH_LONG).show()
        handler.postDelayed({ if (!active) button?.text = "🎙" }, START_PROBLEM_LABEL_MILLIS)
    }

    private fun startRecorder(): Boolean {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            handleRecordingStartFailure(SecurityException("Record audio permission is not granted"))
            return false
        }
        try {
            val size = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT) * 2
            val currentRecorder = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size)
            currentRecorder.startRecording()
            recorder = currentRecorder
            lateinit var currentLoop: RecordingLoop
            val sink = object : OutputStream() {
                override fun write(data: ByteArray, offset: Int, count: Int) = backlog.append(data, offset, count)
                override fun write(value: Int) = backlog.append(byteArrayOf(value.toByte()), 0, 1)
            }
            currentLoop = RecordingLoop({ buffer -> currentRecorder.read(buffer, 0, buffer.size) }, sink) { error ->
                Log.e(TAG, "Recording failed", error)
                handler.post {
                    if (recordingLoop === currentLoop && active) {
                        abortDictation()
                        RecordingFailureNotifier.show(this)
                        Toast.makeText(this, DictationStartMessages.RECORDING_FAILURE, Toast.LENGTH_LONG).show()
                    }
                }
            }
            recordingLoop = currentLoop
            currentLoop.start()
            return true
        } catch (error: Exception) {
            handleRecordingStartFailure(error)
            return false
        }
    }

    private fun startSession(action: DictationAction.StartSession) {
        if (!active) return
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Microphone permission is not granted")
            abortDictation()
            showStartProblem(DictationStart.MICROPHONE_NOT_ALLOWED)
            return
        }
        try {
            if (action.recreateRecognizer) {
                recognition?.destroy()
                recognition = null
            }
            val pipe = RecognitionPipe.create()
            val input = pipe.openInput()
            val feeder = SessionFeeder(backlog, pipe.openOutput(), input) { pipe.closeWriteEnd() }
            val listener = DictationRecognitionListener(action.id)
            if (recognition == null) recognition = speechSessions.create(this, listener)
            else if (preparedSessionId == action.id) preparedSessionId = null
            else recognition!!.useListener(listener)
            sessionPipe = pipe
            sessionInput = input
            sessionFeeder = feeder
            currentSessionId = action.id
            feeder.start()
            recognition!!.start(IntentBuilder.intent(pipe.readEnd))
            if (flow.isStopping) finishInput(action.id)
        } catch (error: Exception) {
            handleRecordingStartFailure(error)
        }
    }

    private fun applyActions(actions: List<DictationAction>) {
        actions.forEach { action ->
            when (action) {
                is DictationAction.StartSession -> if (action.delayMillis == 0L) startSession(action) else handler.postDelayed({ if (active) startSession(action) }, action.delayMillis)
                is DictationAction.Insert -> {
                    if (action.replacePending) replacePendingText(action.text) else insertAction(action.text)
                    sessionFeeder?.checkpoint()
                }
                is DictationAction.FinishInput -> finishInput(action.id)
                is DictationAction.AwaitSegment -> {
                    pendingSegmentWait?.let(handler::removeCallbacks)
                    lateinit var wait: Runnable
                    wait = Runnable {
                        if (pendingSegmentWait === wait) pendingSegmentWait = null
                        applyActions(flow.segmentTimeout(action.id))
                    }
                    pendingSegmentWait = wait
                    handler.postDelayed(wait, action.delayMillis)
                }
                DictationAction.Complete -> completeFlow(emptyList())
            }
        }
    }

    private fun finishInput(id: Int) {
        if (!draining) {
            draining = true
            handler.postDelayed(drainDeadline, DRAIN_DEADLINE_MILLIS)
        }
        button?.text = "🎙"
        stopRecorder()
        if (id == currentSessionId) sessionFeeder?.let { feeder -> Thread { feeder.finishInput() }.start() }
    }

    private fun reportTerminal(id: Int, text: String?, errorCode: Int?) {
        if (!active && !draining) return
        if (id != currentSessionId) return
        val feeder = sessionFeeder ?: return
        val replayAudio = errorCode != null && flow.replaysAudioOnError(id)
        val writerEnded = feeder.stopAndReclaim(RECORDING_THREAD_JOIN_MILLIS, replaySinceCheckpoint = replayAudio)
        if (!writerEnded) Log.e(TAG, "Session feeder did not end in time")
        sessionInput?.close()
        sessionPipe?.closeReadEnd()
        sessionFeeder = null
        sessionPipe = null
        sessionInput = null
        val actions = if (errorCode == null) {
            flow.result(id, text, backlog.size)
        } else {
            flow.error(id, errorCode, backlog.size)
        }
        if (errorCode != null) button?.text = "Error"
        applyActions(actions)
    }

    private fun completeFlow(actions: List<DictationAction>) {
        actions.forEach {
            when (it) {
                is DictationAction.Insert -> {
                    if (it.replacePending) replacePendingText(it.text) else insertAction(it.text)
                    sessionFeeder?.checkpoint()
                }
                else -> Unit
            }
        }
        handler.removeCallbacksAndMessages(null)
        pendingSegmentWait = null
        stopRecorder()
        sessionFeeder?.let { if (!it.stopAndReclaim(RECORDING_THREAD_JOIN_MILLIS)) Log.e(TAG, "Session feeder did not end in time") }
        sessionInput?.close()
        sessionPipe?.close()
        sessionFeeder = null
        sessionPipe = null
        sessionInput = null
        preparedSessionId = null
        recognition?.destroy()
        recognition = null
        active = false
        draining = false
        button?.text = "🎙"
    }

    private fun abortDictation() {
        if (!active && !draining) return
        completeFlow(flow.abort())
    }

    private fun stopDictation() {
        if (!active || draining) return
        applyActions(flow.stop())
    }

    private fun stopRecorder() {
        recordingLoop?.let { if (!it.stop(RECORDING_THREAD_JOIN_MILLIS)) Log.e(TAG, "Recording thread did not end in time") }
        recorder?.let { try { it.stop() } catch (error: Exception) { Log.e(TAG, "Failed to stop recorder", error) } }
        recordingLoop = null
        recorder?.let { try { it.release() } catch (error: Exception) { Log.e(TAG, "Failed to release recorder", error) } }
        recorder = null
        if (backlog.droppedBytes > 0) Log.w(TAG, "Audio backlog dropped ${backlog.droppedBytes} bytes")
    }

    private fun handleRecordingStartFailure(error: Exception) {
        Log.e(TAG, "Recording could not start", error)
        abortDictation()
        button?.text = "🎙"
        Toast.makeText(this, DictationStartMessages.RECORDING_START_FAILURE, Toast.LENGTH_LONG).show()
    }

    private fun insertText(inserted: String): InsertionMethod {
        if (!TextInsertionGuard.shouldInsert(inserted)) {
            return InsertionMethod.FAILED
        }
        val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (node == null) {
            Log.e(TAG, "dictation: no focused editable field; text not inserted")
            button?.text = "Input error"
            return InsertionMethod.NO_FOCUSED_FIELD
        }
        return insertIntoNode(node, inserted).also { insertionMethod ->
            if (insertionMethod == InsertionMethod.FAILED) {
                Log.e(TAG, "dictation: insertion failed (SET_TEXT and PASTE both refused)")
                button?.text = "Input error"
            }
        }
    }

    private fun insertAction(inserted: String) {
        val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (node != null) {
            node.refresh()
            pendingNode = node
            val selectionStart = if (node.textSelectionStart < 0) (node.text?.length ?: 0) else node.textSelectionStart
            val selectionEnd = if (node.textSelectionEnd < 0) selectionStart else node.textSelectionEnd
            pendingStart = minOf(selectionStart, selectionEnd)
            pendingEnd = maxOf(selectionStart, selectionEnd)
        } else {
            pendingNode = null
            pendingStart = -1
            pendingEnd = -1
            pendingText = null
        }
        val insertionMethod = insertText(inserted)
        if (node != null && (insertionMethod == InsertionMethod.SET_TEXT || insertionMethod == InsertionMethod.PASTE_DICTATED_TEXT)) {
            pendingEnd = pendingStart + inserted.length
            pendingText = inserted
        } else {
            pendingNode = null
            pendingStart = -1
            pendingEnd = -1
            pendingText = null
        }
    }

    internal fun insertIntoNode(node: AccessibilityNodeInfo, inserted: String): InsertionMethod {
        node.refresh()
        val existing = if (node.isShowingHintText) "" else node.text?.toString() ?: ""
        val selectionStart = node.textSelectionStart
        val selectionEnd = node.textSelectionEnd
        val result = if (selectionStart < 0 && selectionEnd < 0) TextInsertion.insertAtSelection(existing, existing.length, existing.length, inserted) else TextInsertion.insertAtSelection(existing, selectionStart, selectionEnd, inserted)
        val setTextSucceeded = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, result.text) })
        var pasteSucceeded: Boolean? = null
        if (!setTextSucceeded) {
            val clip = ClipData.newPlainText("dictation", inserted)
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
            getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
            pasteSucceeded = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } else {
            node.refresh()
            moveSelection(node, result.selection)
        }
        val insertionMethod = InsertionMethodPlanner.plan(true, setTextSucceeded, pasteSucceeded)
        if (inserted.isNotBlank() && node.viewIdResourceName == resources.getResourceName(R.id.speech_test_input) && insertionMethod != InsertionMethod.FAILED) {
            val preferences = SetupGuidancePreferences(this)
            if (!preferences.speechTestPassed) {
                preferences.speechTestPassed = true
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
        }
        return insertionMethod
    }

    private fun replacePendingText(inserted: String) {
        val node = pendingNode ?: run { insertText(inserted); return }
        node.refresh()
        val existing = if (node.isShowingHintText) "" else node.text?.toString() ?: ""
        val provisional = pendingText
        val rangeMatches = provisional != null && pendingStart >= 0 && pendingStart <= pendingEnd && pendingEnd <= existing.length && existing.substring(pendingStart, pendingEnd) == provisional
        val occurrenceStart = if (rangeMatches) pendingStart else provisional?.let {
            val first = existing.indexOf(it)
            if (first >= 0 && first == existing.lastIndexOf(it)) first else null
        }
        if (occurrenceStart == null) {
            pendingNode = null
            pendingStart = -1
            pendingEnd = -1
            pendingText = null
            insertText(inserted)
            return
        }
        val result = TextInsertion.insertAtSelection(existing, occurrenceStart, occurrenceStart + provisional!!.length, inserted)
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, result.text) }
        if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) moveSelection(node, result.selection)
        else {
            Log.e(TAG, "Failed to replace pending text with ACTION_SET_TEXT")
            button?.text = "Input error"
        }
        pendingNode = null
        pendingStart = -1
        pendingEnd = -1
        pendingText = null
    }

    private fun moveSelection(node: AccessibilityNodeInfo, position: Int) {
        if (node.textSelectionStart == position && node.textSelectionEnd == position) return
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply { putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, position); putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, position) })) Log.e(TAG, "Failed to set selection after ACTION_SET_TEXT")
    }

    private inner class DictationRecognitionListener(private val id: Int) : RecognitionListener {
        override fun onResults(results: Bundle?) {
            val values = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            Log.i(TAG, "final results: count=${values?.size}")
            reportTerminal(id, values?.firstOrNull(), null)
        }
        override fun onPartialResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            Log.i(TAG, "partial results: length=${text.length}")
            flow.partial(id, text)
            if (active && !flow.isStopping) button?.text = text.ifBlank { "🔴" }
        }
        override fun onSegmentResults(segmentResults: Bundle) { applyActions(flow.segment(id, segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())) }
        override fun onEndOfSegmentedSession() { reportTerminal(id, null, null) }
        override fun onError(error: Int) { Log.e(TAG, "Recognition error: $error"); reportTerminal(id, null, error) }
        override fun onEndOfSpeech() { Log.i(TAG, "end of speech"); applyActions(flow.endOfSpeech(id)) }
        override fun onReadyForSpeech(params: Bundle?) { Log.i(TAG, "ready for speech") }
        override fun onBeginningOfSpeech() { Log.i(TAG, "beginning of speech"); applyActions(flow.beginningOfSpeech(id)) }
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private object IntentBuilder {
        fun intent(read: ParcelFileDescriptor) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, read)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
        }
    }

    companion object {
        private const val TAG = "DictationService"
        private const val WRAP_CONTENT = -2
        private const val BACKLOG_CAPACITY_BYTES = 1_920_000
        private const val RECORDING_THREAD_JOIN_MILLIS = 2000L
        private const val DRAIN_DEADLINE_MILLIS = 2_000L
        private const val START_PROBLEM_LABEL_MILLIS = 4000L
        var speechSessions: SpeechSessions = AndroidSpeechSessions
    }
}
