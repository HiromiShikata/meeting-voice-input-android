package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.content.Context
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer

interface SpeechSession {
    fun start(intent: Intent)
    fun finish()
    fun destroy()
    fun useListener(listener: RecognitionListener) {}
    fun release() {}
}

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
            override fun useListener(listener: RecognitionListener) = recognizer.setRecognitionListener(listener)
        }
    }
}
