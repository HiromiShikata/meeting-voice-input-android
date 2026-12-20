package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InstallPermissionPlannerTest {
    @Test
    fun plansInstallPermissionActionForPackageInstallCapability() {
        data class Case(
            val canRequestPackageInstalls: Boolean,
            val expected: InstallPermissionAction,
        )

        val cases = arrayOf(
            Case(true, InstallPermissionAction.INSTALL_NOW),
            Case(false, InstallPermissionAction.REQUEST_UNKNOWN_SOURCES_PERMISSION),
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                InstallPermissionPlanner.plan(case.canRequestPackageInstalls),
            )
        }
    }
}
