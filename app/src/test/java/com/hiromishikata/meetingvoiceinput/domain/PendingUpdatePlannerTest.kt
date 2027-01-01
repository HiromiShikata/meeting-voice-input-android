package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PendingUpdatePlannerTest {
    @Test
    fun selectsTheNewestPendingApkMatchingTheFileNameContract() {
        val cases = arrayOf(
            Triple(20, listOf("meeting-voice-input-21.apk", "meeting-voice-input-24.apk", "meeting-voice-input-23.apk"), "meeting-voice-input-24.apk"),
            Triple(24, listOf("meeting-voice-input-24.apk", "meeting-voice-input-25.apk"), "meeting-voice-input-25.apk"),
            Triple(25, listOf("meeting-voice-input-24.apk", "meeting-voice-input-25.apk"), null),
            Triple(20, listOf("other.apk", "meeting-voice-input-x.apk", "meeting-voice-input-24.apk.part"), null),
            Triple(20, listOf("meeting-voice-input-24.apk.part"), null),
            Triple(20, listOf("meeting-voice-input-01.apk", "meeting-voice-input-0.apk"), null),
            Triple(20, emptyList<String>(), null),
        )

        cases.forEach { (installedVersionCode, fileNames, expected) ->
            assertEquals(expected, PendingUpdatePlanner.newestPendingApkName(installedVersionCode, fileNames))
        }
    }

    @Test
    fun selectsTheApkFilesAtOrBelowTheInstalledVersionCodeForRemoval() {
        val cases = arrayOf(
            Triple(24, listOf("meeting-voice-input-23.apk", "meeting-voice-input-24.apk", "meeting-voice-input-25.apk"), listOf("meeting-voice-input-23.apk", "meeting-voice-input-24.apk")),
            Triple(24, listOf("meeting-voice-input-25.apk"), emptyList<String>()),
            Triple(24, listOf("meeting-voice-input-24.apk.part", "other.apk", "meeting-voice-input-x.apk"), emptyList<String>()),
            Triple(24, emptyList<String>(), emptyList<String>()),
        )

        cases.forEach { (installedVersionCode, fileNames, expected) ->
            assertEquals(expected, PendingUpdatePlanner.staleApkNames(installedVersionCode, fileNames))
        }
    }
}
