package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstallIntents
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class InstallApkActivityResumeTest {
    @After
    fun resetInstallPermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Context>().packageManager).setCanRequestPackageInstalls(false)
    }

    @Test
    fun resumesWhileInstallIsRunningStartOnlyOneInstall() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val apkUri = Uri.parse("content://meeting-voice-input.test/update.apk")
        val openedStreams = AtomicInteger()
        val readStarted = CountDownLatch(1)
        val releaseRead = CountDownLatch(1)
        shadowOf(context.contentResolver).registerInputStreamSupplier(apkUri) {
            openedStreams.incrementAndGet()
            object : InputStream() {
                override fun read(): Int {
                    readStarted.countDown()
                    check(releaseRead.await(5, TimeUnit.SECONDS))
                    return -1
                }
            }
        }
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        val controller = Robolectric.buildActivity(
            InstallApkActivity::class.java,
            UpdateInstallIntents.installActivity(context, apkUri),
        )

        controller.setup()
        assertTrue("APK read did not start", readStarted.await(5, TimeUnit.SECONDS))
        controller.pause().resume()
        controller.pause().resume()
        releaseRead.countDown()

        val activity = controller.get()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!activity.isFinishing && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).runToEndOfTasks()
            Thread.sleep(10)
        }
        assertTrue("APK install result was not handled", activity.isFinishing)
        assertEquals(1, openedStreams.get())
    }
}
