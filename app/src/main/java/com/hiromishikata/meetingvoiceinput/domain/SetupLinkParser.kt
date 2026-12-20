package com.hiromishikata.meetingvoiceinput.domain

data class SetupLink(val updateCheckTimeUtc: String?, val minimumVersionCode: Int?)
sealed class SetupLinkResult { data class Accepted(val link: SetupLink, val ignoredParameters: List<String>) : SetupLinkResult(); data class Rejected(val reason: String) : SetupLinkResult() }
fun formatIgnoredSettingsMessage(ignoredParameterNames: List<String>): String {
    val settings = "Ignored settings: ${ignoredParameterNames.joinToString().ifEmpty { "none" }}"
    return if ("updateToken" in ignoredParameterNames) {
        "$settings\nThe update token was ignored. Enter it in the app's Update token field."
    } else {
        settings
    }
}
object SetupLinkParser {
    fun parse(scheme: String?, host: String?, queryParameters: Map<String, String>, ignoredParameterNames: List<String> = queryParameters.keys.filter { it !in setOf("updateCheckTimeUtc", "minimumVersionCode") }): SetupLinkResult {
        if (scheme != "meetingvoiceinput") return SetupLinkResult.Rejected("invalid scheme")
        if (host != "setup") return SetupLinkResult.Rejected("invalid host")
        val time = queryParameters["updateCheckTimeUtc"]
        if (time != null && !Regex("(?:[01]\\d|2[0-3]):[0-5]\\d").matches(time)) return SetupLinkResult.Rejected("invalid time")
        val version = queryParameters["minimumVersionCode"]?.toIntOrNull()
        if (queryParameters.containsKey("minimumVersionCode") && (version == null || version < 1)) return SetupLinkResult.Rejected("invalid version")
        val ignored = ignoredParameterNames.sorted()
        return SetupLinkResult.Accepted(SetupLink(time, version), ignored)
    }
}
