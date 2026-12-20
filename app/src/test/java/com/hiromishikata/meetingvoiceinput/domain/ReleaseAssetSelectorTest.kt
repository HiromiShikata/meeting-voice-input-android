package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseAssetSelectorTest {
    @Test
    fun releaseAssetSelectorCases() {
        val versionCodeCases = arrayOf(
            VersionCodeCase("v1", 1),
            VersionCodeCase("v12", 12),
            VersionCodeCase("v2147483647", 2147483647),
            VersionCodeCase("v0", null),
            VersionCodeCase("v", null),
            VersionCodeCase("v-1", null),
            VersionCodeCase("v1.0", null),
            VersionCodeCase("12", null),
            VersionCodeCase("", null),
            VersionCodeCase("V1", null),
            VersionCodeCase(" v1", null),
            VersionCodeCase("v1 ", null),
            VersionCodeCase("v00012", 12)
        )
        val apkAssetNameCases = arrayOf(
            ApkAssetNameCase(1, "meeting-voice-input-1.apk"),
            ApkAssetNameCase(42, "meeting-voice-input-42.apk")
        )

        versionCodeCases.forEach { case ->
            assertEquals(case.expected, ReleaseAssetSelector.versionCodeFromTag(case.tagName))
        }
        apkAssetNameCases.forEach { case ->
            assertEquals(case.expected, ReleaseAssetSelector.apkAssetName(case.versionCode))
        }
    }

    @Test
    fun selectsTheVersionedAssetWhenTheFixedNameAssetIsAlsoPublished() {
        val assets = listOf(
            ReleaseAsset("meeting-voice-input.apk", "https://example.test/latest.apk"),
            ReleaseAsset("meeting-voice-input-7.apk", "https://example.test/7.apk")
        )

        assertEquals(
            ReleaseWithAsset(ReleaseInfo(7, "v7", "notes"), "https://example.test/7.apk"),
            ReleaseAssetSelector.selectRelease("v7", "notes", assets)
        )
    }

    private data class VersionCodeCase(val tagName: String, val expected: Int?)

    private data class ApkAssetNameCase(val versionCode: Int, val expected: String)
}
