package com.hiromishikata.meetingvoiceinput

import android.app.Activity
import androidx.core.view.WindowInsetsControllerCompat

internal fun Activity.useDarkStatusBarIcons() {
    WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = true
}
