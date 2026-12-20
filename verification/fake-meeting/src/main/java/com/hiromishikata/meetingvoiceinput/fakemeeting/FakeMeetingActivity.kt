package com.hiromishikata.meetingvoiceinput.fakemeeting

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import java.util.concurrent.atomic.AtomicBoolean

class FakeMeetingActivity : Activity() {
    private var recordingSession: FakeMeetingRecordingSession? = null
    private lateinit var audioManager: AudioManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audioManager = getSystemService(AudioManager::class.java)

        val input = EditText(this).apply {
            id = R.id.meeting_input
            hint = "Meeting notes"
            isSingleLine = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val startButton = Button(this).apply { text = "Start call" }
        val stopButton = Button(this).apply { text = "End call" }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(startButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(stopButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(input)
            addView(controls)
        })
        input.requestFocus()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), AUDIO_PERMISSION_REQUEST_CODE)
        }
        startButton.setOnClickListener { startFakeCall() }
        stopButton.setOnClickListener { stopFakeCall() }
    }

    override fun onDestroy() {
        stopFakeCall()
        super.onDestroy()
    }

    private fun startFakeCall() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "RECORD_AUDIO permission is not granted")
            return
        }
        if (recordingSession != null) return
        val minimumBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minimumBuffer <= 0) {
            Log.e(TAG, "Unable to determine AudioRecord buffer size: $minimumBuffer")
            return
        }
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            recordingSession = FakeMeetingRecordingSession { createRecorder(minimumBuffer) }
            recordingSession?.start()
            Log.i(TAG, "FAKE_CALL_RECORDER_START")
        } catch (exception: Exception) {
            recordingSession?.stop()
            recordingSession = null
            audioManager.mode = AudioManager.MODE_NORMAL
            Log.e(TAG, "Unable to start fake call recorder", exception)
        }
    }

    private fun stopFakeCall() {
        val session = recordingSession ?: return
        try {
            session.stop()
        } catch (exception: Exception) {
            Log.e(TAG, "Unable to stop fake call recorder", exception)
        }
        recordingSession = null
        audioManager.mode = AudioManager.MODE_NORMAL
        Log.i(TAG, "FAKE_CALL_RECORDER_STOP")
        Log.i(TAG, "FAKE_CALL_ENDED")
    }

    @androidx.annotation.RequiresPermission(android.Manifest.permission.RECORD_AUDIO)
    private fun createRecorder(bufferSize: Int): FakeMeetingRecorder {
        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        val recording = AtomicBoolean(false)
        return object : FakeMeetingRecorder {
            override fun startRecording() {
                audioRecord.startRecording()
                recording.set(true)
            }

            override fun readUntilStopped() {
                val buffer = ByteArray(bufferSize)
                try {
                    while (recording.get()) {
                        val bytesRead = audioRecord.read(buffer, 0, buffer.size)
                        if (bytesRead < 0) Log.e(TAG, "AudioRecord read failed: $bytesRead")
                    }
                } catch (exception: Exception) {
                    Log.e(TAG, "AudioRecord read loop failed", exception)
                }
            }

            override fun stopRecording() {
                recording.set(false)
                audioRecord.stop()
            }

            override fun release() {
                audioRecord.release()
            }
        }
    }

    companion object {
        private const val TAG = "FakeMeeting"
        private const val SAMPLE_RATE = 16000
        private const val AUDIO_PERMISSION_REQUEST_CODE = 1001
    }
}
