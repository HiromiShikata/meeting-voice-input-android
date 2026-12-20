package com.hiromishikata.meetingvoiceinput.fakemeeting

class FakeMeetingRecordingSession(
    private val recorderFactory: () -> FakeMeetingRecorder,
) {
    private var recorder: FakeMeetingRecorder? = null
    private var recordingThread: Thread? = null

    @Synchronized
    fun start() {
        stop()
        val nextRecorder = recorderFactory()
        recorder = nextRecorder
        try {
            nextRecorder.startRecording()
            recordingThread = Thread({ nextRecorder.readUntilStopped() }, "fake-meeting-recorder").also { it.start() }
        } catch (exception: Exception) {
            recorder = null
            nextRecorder.release()
            throw exception
        }
    }

    @Synchronized
    fun stop() {
        val activeRecorder = recorder ?: return
        activeRecorder.stopRecording()
        val activeThread = recordingThread
        if (activeThread != null && activeThread !== Thread.currentThread()) activeThread.join()
        activeRecorder.release()
        if (recorder === activeRecorder) {
            recorder = null
            recordingThread = null
        }
    }
}
