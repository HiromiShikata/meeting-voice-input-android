package com.hiromishikata.meetingvoiceinput.domain

object VersionPolicy { fun isUpdateRequired(installedVersionCode: Int, minimumVersionCode: Int?): Boolean = minimumVersionCode != null && installedVersionCode < minimumVersionCode }
