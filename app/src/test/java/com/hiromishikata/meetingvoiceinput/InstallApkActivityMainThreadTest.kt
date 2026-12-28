package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstallIntents
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class InstallApkActivityMainThreadTest {
    @Test
    fun installApkReadsAndCopiesOnAWorkerThread() {
        val recordingInput = RecordingReadInputStream()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val apkUri = Uri.parse("content://meeting-voice-input.test/update.apk")
        shadowOf(context.contentResolver).registerInputStream(apkUri, recordingInput)
        val controller = Robolectric.buildActivity(
            InstallApkActivity::class.java,
            UpdateInstallIntents.installActivity(context, apkUri),
        )
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)

        controller.setup()
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)

        assertTrue("APK install work did not finish", recordingInput.closed.await(5, TimeUnit.SECONDS))
        val activity = controller.get()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!activity.isFinishing && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).runToEndOfTasks()
        }
        assertTrue("APK install result was not handled", activity.isFinishing)
        shadowOf(Looper.getMainLooper()).runToEndOfTasks()
        assertFalse(
            "APK was read on the main looper thread",
            recordingInput.readThreads.any { it == Looper.getMainLooper().thread },
        )
    }

    private class RecordingReadInputStream : InputStream() {
        val closed = CountDownLatch(1)
        val readThreads = mutableListOf<Thread>()

        override fun read(): Int {
            synchronized(readThreads) { readThreads += Thread.currentThread() }
            return -1
        }

        override fun close() {
            closed.countDown()
            super.close()
        }
    }
}
