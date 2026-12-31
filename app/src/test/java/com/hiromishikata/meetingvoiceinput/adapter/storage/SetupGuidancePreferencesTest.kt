package com.hiromishikata.meetingvoiceinput.adapter.storage

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SetupGuidancePreferencesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test
    fun persistsAppInfoAcrossInstances() {
        SetupGuidancePreferences(context).lastOsScreen = LastOsScreen.APP_INFO

        assertEquals(LastOsScreen.APP_INFO, SetupGuidancePreferences(context).lastOsScreen)
    }

    @Test
    fun unknownStoredValueReadsAsNone() {
        context.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE)
            .edit().putString("lastOsScreen", "NOT_A_SCREEN").commit()

        assertEquals(LastOsScreen.NONE, SetupGuidancePreferences(context).lastOsScreen)
    }

    @Test
    fun defaultsToNone() {
        context.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().clear().commit()

        assertEquals(LastOsScreen.NONE, SetupGuidancePreferences(context).lastOsScreen)
    }

    @Test
    fun defaultsAndPersistsPermanentPermissionDenialsAcrossInstances() {
        context.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().clear().commit()
        val defaults = SetupGuidancePreferences(context)
        assertEquals(false, defaults.microphoneDeniedPermanently)
        assertEquals(false, defaults.notificationsDeniedPermanently)

        defaults.microphoneDeniedPermanently = true
        defaults.notificationsDeniedPermanently = true

        val reloaded = SetupGuidancePreferences(context)
        assertEquals(true, reloaded.microphoneDeniedPermanently)
        assertEquals(true, reloaded.notificationsDeniedPermanently)
    }

    @Test
    fun defaultsAndPersistsSpeechTestPassedAcrossInstances() {
        context.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE).edit().clear().commit()
        val defaults = SetupGuidancePreferences(context)
        assertEquals(false, defaults.speechTestPassed)

        defaults.speechTestPassed = true

        assertEquals(true, SetupGuidancePreferences(context).speechTestPassed)
    }
}
