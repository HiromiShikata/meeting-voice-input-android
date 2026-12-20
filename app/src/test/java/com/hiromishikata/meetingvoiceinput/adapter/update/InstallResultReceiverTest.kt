package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.Intent
import android.content.pm.PackageInstaller
import com.hiromishikata.meetingvoiceinput.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith

@RunWith(RobolectricTestRunner::class)
class InstallResultReceiverTest {
    @Test
    fun routesPackageInstallerStatusesToActivityOnlyForPendingUserAction() {
        data class Case(
            val status: Int,
            val expectedActivity: Intent?,
        )

        val confirmationIntent = Intent("com.hiromishikata.meetingvoiceinput.CONFIRM_INSTALL")
        val cases = arrayOf(
            Case(PackageInstaller.STATUS_PENDING_USER_ACTION, confirmationIntent),
            Case(PackageInstaller.STATUS_SUCCESS, null),
            Case(PackageInstaller.STATUS_FAILURE, null),
        )

        val context = Robolectric.buildActivity(MainActivity::class.java).get()
        cases.forEach { case ->
            val broadcast = Intent().putExtra(PackageInstaller.EXTRA_STATUS, case.status)
            if (case.expectedActivity != null) {
                broadcast.putExtra(Intent.EXTRA_INTENT, case.expectedActivity)
            }

            InstallResultReceiver().onReceive(context, broadcast)

            val startedActivity = shadowOf(context).nextStartedActivity
            if (case.expectedActivity == null) {
                assertNull(startedActivity)
            } else {
                assertEquals(case.expectedActivity.action, startedActivity.action)
            }
        }
    }
}
