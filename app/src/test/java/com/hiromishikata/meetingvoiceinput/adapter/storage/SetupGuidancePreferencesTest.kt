package com.hiromishikata.meetingvoiceinput.adapter.storage

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupGuidancePreferencesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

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
}
