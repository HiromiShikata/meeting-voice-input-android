package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateAuthorizationTest {
    @Test
    fun blankTokenGivesNoHeader() {
        assertNull(UpdateAuthorization.headerValue(""))
        assertNull(UpdateAuthorization.headerValue("   "))
    }

    @Test
    fun storedTokenGivesABearerHeader() {
        assertEquals("Bearer abc", UpdateAuthorization.headerValue(" abc "))
    }
}
