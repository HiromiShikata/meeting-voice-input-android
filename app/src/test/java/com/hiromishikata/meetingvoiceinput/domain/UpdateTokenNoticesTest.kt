package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateTokenNoticesTest {
    @Test
    fun responseCodesReportInvalidOnlyForRejectedStoredTokens() {
        listOf(
            Triple(401, true, UpdateTokenNotice.INVALID),
            Triple(403, true, UpdateTokenNotice.INVALID),
            Triple(401, false, null),
            Triple(403, false, null),
            Triple(200, true, null),
            Triple(200, false, null),
            Triple(404, true, null),
            Triple(500, true, null),
        ).forEach { (code, hasStoredToken, expected) ->
            assertEquals(expected, UpdateTokenNotices.forResponseCode(code, hasStoredToken))
        }
    }

    @Test
    fun tokenNoticeTextUsesTheUpdateTokenField() {
        assertEquals(
            "GitHub rejected the update token. Enter a new token in the app's Update token field.",
            UpdateTokenNotices.textFor(UpdateTokenNotice.INVALID)
        )
    }
}
