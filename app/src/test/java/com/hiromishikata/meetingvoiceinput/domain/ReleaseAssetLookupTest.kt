package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseAssetLookupTest {
    @Test
    fun releaseAssetLookupCases() {
        val cases = arrayOf(
            ReleaseAssetLookupCase(
                "v5",
                "notes",
                listOf(ReleaseAsset("meeting-voice-input-5.apk", "https://x/5")),
                ReleaseWithAsset(ReleaseInfo(5, "v5", "notes"), "https://x/5")
            ),
            ReleaseAssetLookupCase(
                "v5",
                "",
                listOf(
                    ReleaseAsset("other.txt", "https://x/o"),
                    ReleaseAsset("meeting-voice-input-5.apk", "https://x/5")
                ),
                ReleaseWithAsset(ReleaseInfo(5, "v5", ""), "https://x/5")
            ),
            ReleaseAssetLookupCase(
                "v5",
                "",
                listOf(ReleaseAsset("meeting-voice-input-4.apk", "https://x/4")),
                null
            ),
            ReleaseAssetLookupCase(
                "v5",
                "",
                listOf(ReleaseAsset("meeting-voice-input-5.apk", "")),
                null
            ),
            ReleaseAssetLookupCase(
                "v5",
                "",
                listOf(ReleaseAsset("meeting-voice-input-5.apk", "   ")),
                null
            ),
            ReleaseAssetLookupCase("v5", "", emptyList(), null),
            ReleaseAssetLookupCase(
                "5",
                "",
                listOf(ReleaseAsset("meeting-voice-input-5.apk", "https://x/5")),
                null
            ),
            ReleaseAssetLookupCase(
                "v0",
                "",
                listOf(ReleaseAsset("meeting-voice-input-0.apk", "https://x/0")),
                null
            ),
            ReleaseAssetLookupCase(
                "v123",
                "b",
                listOf(ReleaseAsset("meeting-voice-input-123.apk", "https://x/123")),
                ReleaseWithAsset(ReleaseInfo(123, "v123", "b"), "https://x/123")
            )
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                ReleaseAssetSelector.selectRelease(case.tagName, case.body, case.assets)
            )
        }
    }

    private data class ReleaseAssetLookupCase(
        val tagName: String,
        val body: String,
        val assets: List<ReleaseAsset>,
        val expected: ReleaseWithAsset?
    )
}
