package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateTokenNoticesTest {
    @Test
    fun blankTokenIsReportedAsMissing() {
        assertEquals(UpdateTokenNotice.MISSING, UpdateTokenNotices.forToken(""))
        assertEquals(UpdateTokenNotice.MISSING, UpdateTokenNotices.forToken("  "))
    }

    @Test
    fun storedTokenNeedsNoNotice() {
        assertNull(UpdateTokenNotices.forToken("abc"))
    }

    @Test
    fun rejectedTokenIsReportedAsInvalid() {
        assertEquals(UpdateTokenNotice.INVALID, UpdateTokenNotices.forResponseCode(401))
        assertEquals(UpdateTokenNotice.INVALID, UpdateTokenNotices.forResponseCode(403))
    }

    @Test
    fun otherStatusCodesAreNotTokenProblems() {
        assertNull(UpdateTokenNotices.forResponseCode(200))
        assertNull(UpdateTokenNotices.forResponseCode(404))
        assertNull(UpdateTokenNotices.forResponseCode(500))
    }

    @Test
    fun tokenNoticeTextUsesTheUpdateTokenField() {
        val cases = listOf(
            UpdateTokenNotice.MISSING to "No update token is configured. Enter it in the app's Update token field.",
            UpdateTokenNotice.INVALID to "GitHub rejected the update token. Enter a new token in the app's Update token field."
        )

        cases.forEach { (notice, expectedText) ->
            assertEquals(expectedText, UpdateTokenNotices.textFor(notice))
        }
    }
}
