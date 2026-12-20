package com.hiromishikata.meetingvoiceinput.fakemeeting

interface FakeMeetingRecorder {
    fun startRecording()
    fun readUntilStopped()
    fun stopRecording()
    fun release()
}
