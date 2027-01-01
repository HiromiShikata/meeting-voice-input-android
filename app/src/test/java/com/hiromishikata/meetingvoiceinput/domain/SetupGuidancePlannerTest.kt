package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupGuidancePlannerTest {
    @Test
    fun choosesTheFirstMatchingSetupStep() {
        val complete = SetupGuidanceState(true, true, true, true, true, LastOsScreen.NONE, false)
        val cases = arrayOf(
            SetupGuidanceState(false, true, true, true, true, LastOsScreen.NONE, false) to SetupGuidanceStep.SPEECH_UNAVAILABLE,
            SetupGuidanceState(true, false, true, true, true, LastOsScreen.NONE, false) to SetupGuidanceStep.ALLOW_MICROPHONE,
            SetupGuidanceState(true, true, false, true, true, LastOsScreen.NONE, false) to SetupGuidanceStep.ALLOW_NOTIFICATIONS,
            SetupGuidanceState(true, true, true, false, true, LastOsScreen.NONE, false) to SetupGuidanceStep.OPEN_UNKNOWN_SOURCES_SETTINGS,
            SetupGuidanceState(true, true, true, true, false, LastOsScreen.ACCESSIBILITY_SETTINGS, false) to SetupGuidanceStep.OPEN_APP_INFO_RESTRICTED_SETTINGS,
            SetupGuidanceState(true, true, true, true, false, LastOsScreen.APP_INFO, false) to SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS,
            SetupGuidanceState(true, true, true, true, false, LastOsScreen.NONE, false) to SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS,
            complete.copy(updateReadyToInstall = true) to SetupGuidanceStep.INSTALL_UPDATE,
            complete to SetupGuidanceStep.SPEECH_TEST,
            SetupGuidanceState(false, false, false, false, false, LastOsScreen.ACCESSIBILITY_SETTINGS, true) to SetupGuidanceStep.SPEECH_UNAVAILABLE,
            SetupGuidanceState(true, false, true, true, true, LastOsScreen.NONE, true) to SetupGuidanceStep.ALLOW_MICROPHONE,
            SetupGuidanceState(true, false, true, true, true, LastOsScreen.NONE, false, true, false) to SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS,
            SetupGuidanceState(true, true, false, true, true, LastOsScreen.NONE, false, false, true) to SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS,
            SetupGuidanceState(true, true, true, true, false, LastOsScreen.NONE, false, true, true) to SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS,
            SetupGuidanceState(true, false, false, true, true, LastOsScreen.NONE, false, true, true) to SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS,
            SetupGuidanceState(true, true, false, true, true, LastOsScreen.NONE, false, false, true) to SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS,
            SetupGuidanceState(true, true, true, true, true, LastOsScreen.NONE, false, false, true) to SetupGuidanceStep.SPEECH_TEST,
            complete.copy(speechTestPassed = true) to SetupGuidanceStep.SPEECH_TEST_DONE,
        )

        cases.forEach { (state, expected) ->
            assertEquals(expected, SetupGuidancePlanner.nextStep(state))
        }
    }
}
