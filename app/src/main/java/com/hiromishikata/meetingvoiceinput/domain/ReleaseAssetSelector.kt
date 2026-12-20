package com.hiromishikata.meetingvoiceinput.domain

data class ReleaseAsset(val name: String, val downloadUrl: String)

data class ReleaseWithAsset(val release: ReleaseInfo, val apkDownloadUrl: String)

object ReleaseAssetSelector {
    fun versionCodeFromTag(tagName: String): Int? =
        Regex("^v0*([1-9][0-9]*)$").matchEntire(tagName)?.groupValues?.get(1)?.toIntOrNull()

    fun apkAssetName(versionCode: Int): String = "meeting-voice-input-$versionCode.apk"

    fun parseRelease(tagName: String, body: String, assetNames: List<String>): ReleaseInfo? {
        val versionCode = versionCodeFromTag(tagName) ?: return null
        if (apkAssetName(versionCode) !in assetNames) return null
        return ReleaseInfo(versionCode, tagName, body)
    }

    fun selectRelease(tagName: String, body: String, assets: List<ReleaseAsset>): ReleaseWithAsset? {
        val versionCode = versionCodeFromTag(tagName) ?: return null
        val apkAsset = assets.firstOrNull { it.name == apkAssetName(versionCode) } ?: return null
        if (apkAsset.downloadUrl.isBlank()) return null
        return ReleaseWithAsset(ReleaseInfo(versionCode, tagName, body), apkAsset.downloadUrl)
    }

    fun releasesUrl(owner: String, repo: String): String =
        "https://api.github.com/repos/$owner/$repo/releases?per_page=100"
}
