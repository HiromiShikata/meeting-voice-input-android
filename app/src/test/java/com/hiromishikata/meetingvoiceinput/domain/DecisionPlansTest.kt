package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.*
import org.junit.Test

class DecisionPlansTest {
    @Test
    fun plansSetupSaveActions() {
        data class Case(
            val link: SetupLink,
            val installedVersionCode: Int,
            val expected: SetupSavePlan
        )
        val cases = arrayOf(
            Case(SetupLink("09:30", null), 5, SetupSavePlan("09:30", false)),
            Case(SetupLink(null, 10), 5, SetupSavePlan(null, true)),
            Case(SetupLink("11:00", 5), 5, SetupSavePlan("11:00", false)),
            Case(SetupLink(null, null), 1, SetupSavePlan(null, false)),
            Case(SetupLink("23:59", 6), 5, SetupSavePlan("23:59", true))
        )

        cases.forEach { case ->
            assertEquals(case.expected, SetupSavePlanner.plan(case.link, case.installedVersionCode))
        }
    }

    @Test
    fun plansUpdateCheckActions() {
        data class Case(
            val newerReleases: List<ReleaseWithAsset>,
            val notificationsAllowed: Boolean,
            val expected: UpdateCheckAction
        )
        val release = ReleaseWithAsset(ReleaseInfo(3, "v3", "n"), "https://x/3")
        val cases = arrayOf(
            Case(emptyList(), true, UpdateCheckAction.NONE),
            Case(listOf(release), true, UpdateCheckAction.DOWNLOAD_AND_NOTIFY),
            Case(emptyList(), false, UpdateCheckAction.NONE),
            Case(listOf(release), false, UpdateCheckAction.DOWNLOAD_ONLY_NOTIFICATION_DENIED)
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                UpdateCheckPlanner.plan(case.newerReleases, case.notificationsAllowed)
            )
        }
    }

    @Test
    fun guardsTextInsertion() {
        data class Case(val dictatedText: String, val expected: Boolean)
        val cases = arrayOf(
            Case("", false),
            Case(" ", false),
            Case("\n", false),
            Case("x", true),
            Case("  ok ", true),
            Case("spoken words", true)
        )

        cases.forEach { case ->
            assertEquals(case.expected, TextInsertionGuard.shouldInsert(case.dictatedText))
        }
    }
}
