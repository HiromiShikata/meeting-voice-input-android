package com.hiromishikata.meetingvoiceinput.domain

data class ReleaseInfo(val versionCode: Int, val tagName: String, val body: String, val assetUrl: String = "")
object ReleaseNotes { fun newerThan(installedVersionCode: Int, releases: List<ReleaseInfo>): List<ReleaseInfo> = releases.filter { it.versionCode > installedVersionCode }.sortedByDescending { it.versionCode } }
