package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateAuthorizationTest {
    @Test
    fun anonymousRateLimitedReturnsExpectedResult() {
        data class RateLimitCase(
            val code: Int,
            val hasStoredToken: Boolean,
            val expected: Boolean
        )

        val cases = listOf(
            RateLimitCase(403, false, true),
            RateLimitCase(429, false, true),
            RateLimitCase(401, false, false),
            RateLimitCase(500, false, false),
            RateLimitCase(200, false, false),
            RateLimitCase(403, true, false),
            RateLimitCase(429, true, false),
            RateLimitCase(200, true, false)
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                UpdateAuthorization.isAnonymousRateLimited(case.code, case.hasStoredToken)
            )
        }
    }

    @Test
    fun authorizationHeadersTrimTokenAndReturnExpectedHeaders() {
        val cases = listOf(
            "" to emptyMap(),
            "   " to emptyMap(),
            " abc " to mapOf("Authorization" to "Bearer abc")
        )

        cases.forEach { (token, expectedHeaders) ->
            assertEquals(expectedHeaders, UpdateAuthorization.authorizationHeaders(token))
        }
    }
}
