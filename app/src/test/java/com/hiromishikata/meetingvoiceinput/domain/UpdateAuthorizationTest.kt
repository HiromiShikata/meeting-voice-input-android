package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateAuthorizationTest {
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
