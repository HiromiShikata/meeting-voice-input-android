package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.content.Context
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer

/** One speech recognition session; [destroy] ends it. */
interface SpeechSession {
    fun start(intent: Intent)
    /** Ask the recognizer to stop listening and deliver the final result. */
    fun finish()
    fun destroy()
}

/** Creates [SpeechSession]s; the Android implementation wraps [SpeechRecognizer]. */
interface SpeechSessions {
    fun isAvailable(context: Context): Boolean
    fun create(context: Context, listener: RecognitionListener): SpeechSession
}

object AndroidSpeechSessions : SpeechSessions {
    override fun isAvailable(context: Context): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    override fun create(context: Context, listener: RecognitionListener): SpeechSession {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(listener)
        return object : SpeechSession {
            override fun start(intent: Intent) = recognizer.startListening(intent)
            override fun finish() = recognizer.stopListening()
            override fun destroy() = recognizer.destroy()
        }
    }
}
