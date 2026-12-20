package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.hiromishikata.meetingvoiceinput.InstallApkActivity

object UpdateInstallIntents {
    fun installActivity(context: Context, apkUri: Uri): Intent =
        Intent(context, InstallApkActivity::class.java).apply {
            data = apkUri
        }

    fun unknownAppSourcesSettingsIntent(packageName: String): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
}
