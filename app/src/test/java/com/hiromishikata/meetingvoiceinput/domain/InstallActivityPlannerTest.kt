package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InstallActivityPlannerTest {
    @Test
    fun plansInstallActivityActionForInstallStateAndApkUri() {
        data class Case(
            val canRequestPackageInstalls: Boolean,
            val awaitingUnknownSourcesReturn: Boolean,
            val hasApkUri: Boolean,
            val expected: InstallActivityAction,
        )

        val cases = arrayOf(
            Case(false, false, false, InstallActivityAction.OPEN_UNKNOWN_SOURCES_SETTINGS),
            Case(false, false, true, InstallActivityAction.OPEN_UNKNOWN_SOURCES_SETTINGS),
            Case(false, true, false, InstallActivityAction.FINISH_UNKNOWN_SOURCES_DECLINED),
            Case(false, true, true, InstallActivityAction.FINISH_UNKNOWN_SOURCES_DECLINED),
            Case(true, false, false, InstallActivityAction.FINISH_MISSING_APK_URI),
            Case(true, false, true, InstallActivityAction.INSTALL_APK),
            Case(true, true, false, InstallActivityAction.FINISH_MISSING_APK_URI),
            Case(true, true, true, InstallActivityAction.INSTALL_APK),
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                InstallActivityPlanner.plan(
                    case.canRequestPackageInstalls,
                    case.awaitingUnknownSourcesReturn,
                    case.hasApkUri,
                ),
            )
        }
    }
}
