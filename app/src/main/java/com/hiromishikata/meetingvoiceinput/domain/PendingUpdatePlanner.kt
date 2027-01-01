package com.hiromishikata.meetingvoiceinput.domain

object PendingUpdatePlanner {
    fun versionCodeOf(fileName: String): Int? =
        Regex("^meeting-voice-input-([1-9][0-9]*)\\.apk$")
            .matchEntire(fileName)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()

    fun staleApkNames(installedVersionCode: Int, fileNames: List<String>): List<String> =
        fileNames.filter { fileName -> versionCodeOf(fileName)?.let { it <= installedVersionCode } == true }

    fun newestPendingApkName(installedVersionCode: Int, fileNames: List<String>): String? {
        return fileNames.mapNotNull { fileName ->
            val versionCode = versionCodeOf(fileName)
            if (versionCode != null && versionCode > installedVersionCode) fileName to versionCode else null
        }.maxByOrNull { it.second }?.first
    }
}
