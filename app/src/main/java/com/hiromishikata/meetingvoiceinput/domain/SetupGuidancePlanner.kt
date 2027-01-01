package com.hiromishikata.meetingvoiceinput.domain

enum class LastOsScreen { NONE, ACCESSIBILITY_SETTINGS, APP_INFO, UNKNOWN_SOURCES_SETTINGS }

enum class SetupGuidanceStep {
    SPEECH_UNAVAILABLE,
    ALLOW_MICROPHONE,
    ALLOW_NOTIFICATIONS,
    OPEN_UNKNOWN_SOURCES_SETTINGS,
    OPEN_ACCESSIBILITY_SETTINGS,
    OPEN_APP_INFO_RESTRICTED_SETTINGS,
    OPEN_APP_INFO_PERMISSIONS,
    INSTALL_UPDATE,
    SPEECH_TEST,
    SPEECH_TEST_DONE,
}

data class SetupGuidanceState(
    val speechRecognitionAvailable: Boolean,
    val microphoneAllowed: Boolean,
    val notificationsAllowed: Boolean,
    val unknownSourcesAllowed: Boolean,
    val accessibilityEnabled: Boolean,
    val lastOsScreen: LastOsScreen,
    val updateReadyToInstall: Boolean,
    val microphoneDeniedPermanently: Boolean = false,
    val notificationsDeniedPermanently: Boolean = false,
    val speechTestPassed: Boolean = false,
)

object SetupGuidancePlanner {
    fun nextStep(state: SetupGuidanceState): SetupGuidanceStep = when {
        !state.speechRecognitionAvailable -> SetupGuidanceStep.SPEECH_UNAVAILABLE
        !state.microphoneAllowed && state.microphoneDeniedPermanently -> SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS
        !state.notificationsAllowed && state.notificationsDeniedPermanently -> SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS
        !state.microphoneAllowed -> SetupGuidanceStep.ALLOW_MICROPHONE
        !state.notificationsAllowed -> SetupGuidanceStep.ALLOW_NOTIFICATIONS
        !state.unknownSourcesAllowed -> SetupGuidanceStep.OPEN_UNKNOWN_SOURCES_SETTINGS
        !state.accessibilityEnabled && state.lastOsScreen == LastOsScreen.ACCESSIBILITY_SETTINGS -> SetupGuidanceStep.OPEN_APP_INFO_RESTRICTED_SETTINGS
        !state.accessibilityEnabled -> SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS
        state.updateReadyToInstall -> SetupGuidanceStep.INSTALL_UPDATE
        !state.speechTestPassed -> SetupGuidanceStep.SPEECH_TEST
        else -> SetupGuidanceStep.SPEECH_TEST_DONE
    }
}
