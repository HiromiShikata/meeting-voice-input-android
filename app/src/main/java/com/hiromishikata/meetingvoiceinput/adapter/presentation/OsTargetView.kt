package com.hiromishikata.meetingvoiceinput.adapter.presentation

import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import com.hiromishikata.meetingvoiceinput.domain.SetupGuidanceStep
import kotlin.math.roundToInt

class OsTargetView(private val context: Context, private val step: SetupGuidanceStep) {
    fun build(): View = LinearLayout(context).apply {
        tag = OS_TARGET_TAG
        orientation = LinearLayout.VERTICAL
        isClickable = false
        isFocusable = false
        setPadding(dp(16), dp(12), dp(16), dp(12))
        background = borderedBackground(1, 4)
        when (step) {
            SetupGuidanceStep.OPEN_ACCESSIBILITY_SETTINGS -> addView(osRowWithIcon("Meeting Voice Input"))
            SetupGuidanceStep.OPEN_APP_INFO_RESTRICTED_SETTINGS -> {
                addView(overflowGlyph())
                addView(restrictedSettingsItem())
            }
            SetupGuidanceStep.OPEN_UNKNOWN_SOURCES_SETTINGS -> addView(osSwitchRow("Allow from this source"))
            SetupGuidanceStep.OPEN_APP_INFO_PERMISSIONS -> addView(osTextRow("Permissions"))
            else -> Unit
        }
    }

    private fun osRowWithIcon(label: String): LinearLayout = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        isClickable = false
        addView(ImageView(context).apply {
            setImageDrawable(context.getDrawable(accessibilityServiceInfo().icon))
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) }
        })
        addView(osText(label))
    }

    private fun accessibilityServiceInfo() = context.packageManager.getServiceInfo(
        ComponentName(context, "${context.packageName}.adapter.accessibility.DictationAccessibilityService"),
        0,
    )

    private fun overflowGlyph(): TextView = osText("⋮").apply {
        textSize = 32f
        gravity = Gravity.END
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun restrictedSettingsItem(): TextView = osText("Allow restricted settings").apply {
        gravity = Gravity.END
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = borderedBackground(1, 2)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.END
        }
    }

    private fun osTextRow(label: String): TextView = osText(label).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun osSwitchRow(label: String): LinearLayout = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        isClickable = false
        addView(osText(label), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(LinearLayout(context).apply {
            background = borderedBackground(2, 16)
            isClickable = false
            isFocusable = false
            addView(View(context).apply {
                background = GradientDrawable().apply {
                    setColor(themeColor(android.R.attr.colorControlNormal))
                    shape = GradientDrawable.OVAL
                }
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
            })
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(32))
        })
    }

    private fun osText(value: String): TextView = TextView(context).apply {
        text = value
        textSize = 24f
        setTextColor(themeColor(android.R.attr.textColorPrimary))
        isClickable = false
        isFocusable = false
    }

    private fun borderedBackground(strokeWidth: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(Color.TRANSPARENT)
        setStroke(dp(strokeWidth), themeColor(android.R.attr.colorControlNormal))
        cornerRadius = dp(radius).toFloat()
    }

    private fun themeColor(attribute: Int): Int {
        val value = TypedValue()
        context.theme.resolveAttribute(attribute, value, true)
        return if (value.resourceId != 0) context.getColor(value.resourceId) else value.data
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).roundToInt()

    companion object {
        private const val OS_TARGET_TAG = "osTarget"
    }
}
