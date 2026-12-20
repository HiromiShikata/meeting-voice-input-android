package com.hiromishikata.meetingvoiceinput.domain

object UpdateAuthorization {
    /** The Authorization header value, or null when no token is stored. */
    fun headerValue(token: String): String? = token.trim().takeIf { it.isNotEmpty() }?.let { "Bearer $it" }
}
