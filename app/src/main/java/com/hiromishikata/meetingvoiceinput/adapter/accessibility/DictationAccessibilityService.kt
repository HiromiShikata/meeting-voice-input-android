package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ClipDescription
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.PersistableBundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.hiromishikata.meetingvoiceinput.domain.TextInsertion
import com.hiromishikata.meetingvoiceinput.domain.TextInsertionGuard
import com.hiromishikata.meetingvoiceinput.domain.RecognitionRestartPolicy
import com.hiromishikata.meetingvoiceinput.domain.PartialTextBuffer
import com.hiromishikata.meetingvoiceinput.domain.InsertionMethod
import com.hiromishikata.meetingvoiceinput.domain.InsertionMethodPlanner
import com.hiromishikata.meetingvoiceinput.domain.DictationStart
import com.hiromishikata.meetingvoiceinput.domain.DictationStartMessages
import com.hiromishikata.meetingvoiceinput.domain.DictationStartPlanner
import com.hiromishikata.meetingvoiceinput.domain.RecordingStart
import com.hiromishikata.meetingvoiceinput.domain.RecordingStartPlanner
import java.io.FileInputStream
import kotlin.math.roundToInt

class DictationAccessibilityService : AccessibilityService() {
    private var button: TextView? = null
    private var recorder: AudioRecord? = null
    private var recordingLoop: RecordingLoop? = null
    private var pipe: RecognitionPipe? = null
    private var recognition: SpeechSession? = null
    private var active = false
    private var restartScheduled = false
    private val partialText = PartialTextBuffer()
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private val handler = Handler(Looper.getMainLooper())
    override fun onServiceConnected() { serviceInfo = serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }; val windowManager = getSystemService(WindowManager::class.java)
        val params = WindowManager.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END }
        button = TextView(this).apply {
            text = "🎙"; textSize = 24f; setPadding(24, 12, 24, 12)
            addOnLayoutChangeListener { view, left, top, right, bottom, _, _, _, _ ->
                view.systemGestureExclusionRects = listOf(Rect(0, 0, right - left, bottom - top))
            }
            var initialButtonX = params.x
            var initialButtonY = params.y
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; initialButtonX = params.x; initialButtonY = params.y; dragging = false; true }
                    MotionEvent.ACTION_MOVE -> {
                        val totalDx = event.rawX - downX
                        val totalDy = event.rawY - downY
                        if (!dragging && (kotlin.math.abs(totalDx) > ViewConfiguration.get(this@DictationAccessibilityService).scaledTouchSlop || kotlin.math.abs(totalDy) > ViewConfiguration.get(this@DictationAccessibilityService).scaledTouchSlop)) dragging = true
                        if (dragging) {
                            params.x = initialButtonX - totalDx.roundToInt()
                            params.y = initialButtonY + totalDy.roundToInt()
                            windowManager.updateViewLayout(this, params)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> { if (!dragging) { if (active) stopDictation() else startDictation() }; true }
                    else -> true
                }
            }
        }
        windowManager.addView(button, params) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { stopDictation() }
    override fun onDestroy() { stopDictation(); button?.let { getSystemService(WindowManager::class.java).removeView(it) }; super.onDestroy() }
    private fun startDictation() {
        val start = DictationStartPlanner.plan(
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED,
            speechSessions.isAvailable(this),
        )
        if (start != DictationStart.START) { showStartProblem(start); return }
        active = true; button?.text = "🔴"; startRecognition()
    }
    private fun showStartProblem(start: DictationStart) {
        button?.text = DictationStartMessages.buttonLabel(start)
        Toast.makeText(this, DictationStartMessages.explanation(start), Toast.LENGTH_LONG).show()
        handler.postDelayed({ if (!active) button?.text = "🎙" }, START_PROBLEM_LABEL_MILLIS)
    }
    private fun stopDictation() { active = false; restartScheduled = false; stopRecognitionSession(); insertText(partialText.takeOnStop()); handler.removeCallbacksAndMessages(null); button?.text = "🎙" }
    private fun scheduleRestart(delayMillis: Long) {
        if (RecognitionRestartPolicy.shouldStartNewSession(active, restartScheduled)) {
            restartScheduled = true
            handler.postDelayed(restartRunnable, delayMillis)
        }
    }
    private val restartRunnable = Runnable { restartScheduled = false; if (active) startRecognition() }
    private fun startRecognition() {
        stopRecognitionSession()
        if (RecordingStartPlanner.plan(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) == RecordingStart.PERMISSION_MISSING) {
            Log.e("DictationService", "Record audio permission is not granted")
            stopDictation()
            button?.text = "🎙"
            Toast.makeText(this, DictationStartMessages.explanation(DictationStart.MICROPHONE_NOT_ALLOWED), Toast.LENGTH_LONG).show()
            return
        }
        if (!active || !speechSessions.isAvailable(this)) return
        val currentPipe = try {
            RecognitionPipe.create()
        } catch (error: Exception) {
            handleRecordingStartFailure(error)
            return
        }
        pipe = currentPipe
        try {
            recognition = speechSessions.create(this, DictationRecognitionListener(this) { text, final -> if (final) { insertText(partialText.takeForFinal(text)); scheduleRestart(300) } else { partialText.update(text); button?.text = text.ifBlank { "🔴" } } }).also { it.start(IntentBuilder.intent(currentPipe.readEnd)) }
            val currentRecorder = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT) * 2)
            recorder = currentRecorder
            currentRecorder.startRecording()
            lateinit var currentLoop: RecordingLoop
            currentLoop = RecordingLoop({ buffer -> currentRecorder.read(buffer, 0, buffer.size) }, currentPipe.openOutput()) { error ->
                Log.e("DictationService", "Recording failed", error)
                handler.post {
                    if (recordingLoop !== currentLoop || !active) return@post
                    stopDictation()
                    button?.text = "🎙"
                    RecordingFailureNotifier.show(this)
                    Toast.makeText(this, DictationStartMessages.RECORDING_FAILURE, Toast.LENGTH_LONG).show()
                }
            }
            recordingLoop = currentLoop
            currentLoop.start()
        } catch (error: Exception) {
            handleRecordingStartFailure(error)
        }
    }
    private fun handleRecordingStartFailure(error: Exception) {
        Log.e("DictationService", "Recording could not start", error)
        stopDictation()
        button?.text = "🎙"
        Toast.makeText(this, DictationStartMessages.RECORDING_START_FAILURE, Toast.LENGTH_LONG).show()
    }
    private fun stopRecognitionSession() {
        recognition?.destroy()
        recognition = null
        pipe?.let { current ->
            try { current.closeReadEnd() } catch (error: Exception) { Log.e("DictationService", "Failed to close recognition pipe", error) }
        }
        recorder?.let { currentRecorder ->
            try { currentRecorder.stop() } catch (error: Exception) { Log.e("DictationService", "Failed to stop recorder", error) }
        }
        recordingLoop?.let { loop ->
            if (!loop.stop(RECORDING_THREAD_JOIN_MILLIS)) Log.e("DictationService", "Recording thread did not end in time")
        }
        recordingLoop = null
        recorder?.let { currentRecorder ->
            try { currentRecorder.release() } catch (error: Exception) { Log.e("DictationService", "Failed to release recorder", error) }
        }
        recorder = null
        pipe?.let { current ->
            try { current.close() } catch (error: Exception) { Log.e("DictationService", "Failed to close recognition pipe", error) }
        }
        pipe = null
    }
    private fun insertText(inserted: String) {
        if (!TextInsertionGuard.shouldInsert(inserted)) return
        val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val hasFocus = node != null
        val insertionMethod = if (node != null) insertIntoNode(node, inserted) else InsertionMethodPlanner.plan(hasFocus, false, null)
        when (insertionMethod) {
            InsertionMethod.SET_TEXT -> {
                Unit
            }
            InsertionMethod.PASTE_DICTATED_TEXT -> Unit
            InsertionMethod.NO_FOCUSED_FIELD -> {
                Log.e("DictationService", "dictation: no focused editable field; text not inserted")
                button?.text = "Input error"
            }
            InsertionMethod.FAILED -> {
                Log.e("DictationService", "dictation: insertion failed (SET_TEXT and PASTE both refused)")
                button?.text = "Input error"
            }
        }
    }
    internal fun insertIntoNode(node: AccessibilityNodeInfo, inserted: String): InsertionMethod {
        val existing = if (node.isShowingHintText) "" else node.text?.toString() ?: ""
        val selectionStart = node.textSelectionStart
        val selectionEnd = node.textSelectionEnd
        val result = if (selectionStart < 0 && selectionEnd < 0) {
            TextInsertion.insertAtSelection(existing, existing.length, existing.length, inserted)
        } else {
            TextInsertion.insertAtSelection(existing, selectionStart, selectionEnd, inserted)
        }
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, result.text) }
        val setTextSucceeded = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        var pasteSucceeded: Boolean? = null
        if (!setTextSucceeded) {
            val clip = ClipData.newPlainText("dictation", inserted)
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
            getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
            pasteSucceeded = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }
        val insertionMethod = InsertionMethodPlanner.plan(true, setTextSucceeded, pasteSucceeded)
        if (insertionMethod == InsertionMethod.SET_TEXT) {
            val selectionArgs = Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, result.selection)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, result.selection)
            }
            if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selectionArgs)) {
                Log.e("DictationService", "Failed to set selection after ACTION_SET_TEXT")
            }
        }
        return insertionMethod
    }
    private object IntentBuilder { fun intent(read: ParcelFileDescriptor) = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, read); putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000); putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1); putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP"); putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true) } }
    private class DictationRecognitionListener(private val service: DictationAccessibilityService, private val result: (String, Boolean) -> Unit) : android.speech.RecognitionListener { override fun onResults(results: Bundle?) { Log.i("DictationService", "final results: count=${results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.size}"); result(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty(), true) }; override fun onPartialResults(results: Bundle?) { Log.i("DictationService", "partial results: length=${results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.length}"); result(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty(), false) }; override fun onError(error: Int) { Log.e("DictationService", "Recognition error: $error"); service.insertText(service.partialText.takeOnStop()); service.button?.text = "Error"; service.scheduleRestart(500) }; override fun onEndOfSpeech() { Log.i("DictationService", "end of speech"); service.recognition?.finish() }; override fun onReadyForSpeech(params: Bundle?) { Log.i("DictationService", "ready for speech") }; override fun onBeginningOfSpeech() { Log.i("DictationService", "beginning of speech") }; override fun onRmsChanged(rmsdB: Float) {}; override fun onBufferReceived(buffer: ByteArray?) {}; override fun onEvent(eventType: Int, params: Bundle?) {} }
    companion object { private const val WRAP_CONTENT = -2; private const val RECORDING_THREAD_JOIN_MILLIS = 2000L; private const val START_PROBLEM_LABEL_MILLIS = 4000L; var speechSessions: SpeechSessions = AndroidSpeechSessions }
}
