package com.hiromishikata.meetingvoiceinput.domain

object UpdateAuthorization {
    /** The Authorization header value, or null when no token is stored. */
    fun headerValue(token: String): String? = token.trim().takeIf { it.isNotEmpty() }?.let { "Bearer $it" }

    fun isAnonymousRateLimited(code: Int, hasStoredToken: Boolean): Boolean = !hasStoredToken && (code == 403 || code == 429)

    fun authorizationHeaders(token: String): Map<String, String> =
        headerValue(token)?.let { mapOf("Authorization" to it) } ?: emptyMap()
}
