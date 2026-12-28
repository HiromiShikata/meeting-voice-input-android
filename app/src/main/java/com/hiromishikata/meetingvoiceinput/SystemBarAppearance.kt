package com.hiromishikata.meetingvoiceinput

import android.app.Activity
import android.content.res.Configuration
import androidx.core.view.WindowInsetsControllerCompat

/** Dark status bar icons on the light theme, light icons on the dark theme. */
internal fun Activity.useStatusBarIconsForTheme() {
    val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !nightMode
}
