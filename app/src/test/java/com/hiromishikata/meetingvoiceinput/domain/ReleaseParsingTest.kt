package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseParsingTest {
    @Test
    fun releaseParsingAndListingUrlCases() {
        val parseReleaseCases = arrayOf(
            ParseReleaseCase("v3", "notes", listOf("meeting-voice-input-3.apk"), ReleaseInfo(3, "v3", "notes")),
            ParseReleaseCase("v3", "", listOf("meeting-voice-input-2.apk"), null),
            ParseReleaseCase("v3", "x", listOf("meeting-voice-input-3.apk", "other.txt"), ReleaseInfo(3, "v3", "x")),
            ParseReleaseCase("v0", "", listOf("meeting-voice-input-0.apk"), null),
            ParseReleaseCase("3", "", listOf("meeting-voice-input-3.apk"), null),
            ParseReleaseCase("v3", "", emptyList(), null),
            ParseReleaseCase("v42", "n", listOf("meeting-voice-input-42.apk"), ReleaseInfo(42, "v42", "n"))
        )
        val releasesUrlCases = arrayOf(
            ReleasesUrlCase(
                "HiromiShikata",
                "meeting-voice-input-android",
                "https://api.github.com/repos/HiromiShikata/meeting-voice-input-android/releases?per_page=100"
            )
        )

        parseReleaseCases.forEach { case ->
            assertEquals(case.expected, ReleaseAssetSelector.parseRelease(case.tagName, case.body, case.assetNames))
        }
        releasesUrlCases.forEach { case ->
            assertEquals(case.expected, ReleaseAssetSelector.releasesUrl(case.owner, case.repo))
        }
    }

    private data class ParseReleaseCase(
        val tagName: String,
        val body: String,
        val assetNames: List<String>,
        val expected: ReleaseInfo?
    )

    private data class ReleasesUrlCase(
        val owner: String,
        val repo: String,
        val expected: String
    )
}
