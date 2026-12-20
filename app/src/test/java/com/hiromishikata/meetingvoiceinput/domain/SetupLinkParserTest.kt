package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupLinkParserTest {
    @Test
    fun formatsIgnoredSettingsMessageForUpdateTokenCases() {
        data class Case(val ignored: List<String>, val expected: String)

        val cases = arrayOf(
            Case(emptyList(), "Ignored settings: none"),
            Case(listOf("minimumVersionCode", "updateToken"), "Ignored settings: minimumVersionCode, updateToken\nThe update token was ignored. Enter it in the app's Update token field.")
        )

        cases.forEach { case ->
            assertEquals(case.expected, formatIgnoredSettingsMessage(case.ignored))
        }
    }

    @Test
    fun acceptsValidLinksWithoutSavingUpdateToken() {
        data class Case(
            val scheme: String?,
            val host: String?,
            val parameters: Map<String, String>,
            val expected: SetupLinkResult.Accepted
        )

        val cases = arrayOf(
            Case(
                "meetingvoiceinput",
                "setup",
                mapOf("updateCheckTimeUtc" to "09:30", "minimumVersionCode" to "12"),
                SetupLinkResult.Accepted(SetupLink("09:30", 12), emptyList())
            ),
            Case(
                "meetingvoiceinput",
                "setup",
                emptyMap(),
                SetupLinkResult.Accepted(SetupLink(null, null), emptyList())
            )
        )

        cases.forEach { case ->
            assertEquals(case.expected, SetupLinkParser.parse(case.scheme, case.host, case.parameters))
        }
    }

    @Test
    fun rejectsInvalidLinkPartsAndValues() {
        data class Case(val scheme: String?, val host: String?, val parameters: Map<String, String>, val reason: String)

        val cases = arrayOf(
            Case("https", "setup", emptyMap(), "invalid scheme"),
            Case("meetingvoiceinput", "other", emptyMap(), "invalid host"),
            Case("meetingvoiceinput", "setup", mapOf("updateCheckTimeUtc" to "25:00"), "invalid time"),
            Case("meetingvoiceinput", "setup", mapOf("updateCheckTimeUtc" to "12:60"), "invalid time"),
            Case("meetingvoiceinput", "setup", mapOf("updateCheckTimeUtc" to "9:30"), "invalid time"),
            Case("meetingvoiceinput", "setup", mapOf("updateCheckTimeUtc" to ""), "invalid time"),
            Case("meetingvoiceinput", "setup", mapOf("minimumVersionCode" to "0"), "invalid version"),
            Case("meetingvoiceinput", "setup", mapOf("minimumVersionCode" to "-1"), "invalid version"),
            Case("meetingvoiceinput", "setup", mapOf("minimumVersionCode" to "abc"), "invalid version"),
        )

        cases.forEach { case ->
            val result = SetupLinkParser.parse(case.scheme, case.host, case.parameters)
            assertTrue("${case.reason}: $result", result is SetupLinkResult.Rejected)
        }
    }

    @Test
    fun listsUpdateTokenAsIgnoredWithoutSavingIt() {
        val result = SetupLinkParser.parse(
            "meetingvoiceinput",
            "setup",
            mapOf("updateToken" to "must-not-travel", "updateCheckTimeUtc" to "11:00")
        )

        assertTrue(result is SetupLinkResult.Accepted)
        result as SetupLinkResult.Accepted
        assertEquals(SetupLink("11:00", null), result.link)
        assertEquals(listOf("updateToken"), result.ignoredParameters)
    }
}
