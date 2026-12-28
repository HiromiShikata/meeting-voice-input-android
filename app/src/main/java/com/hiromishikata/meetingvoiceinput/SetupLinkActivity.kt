package com.hiromishikata.meetingvoiceinput

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateScheduler
import com.hiromishikata.meetingvoiceinput.domain.formatIgnoredSettingsMessage
import com.hiromishikata.meetingvoiceinput.domain.MainContentPaddingCalculator
import com.hiromishikata.meetingvoiceinput.domain.SetupLinkParser
import com.hiromishikata.meetingvoiceinput.domain.SetupSavePlanner

class SetupLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useStatusBarIconsForTheme()
        val uri = intent.data
        val names = uri?.queryParameterNames.orEmpty()
        val parameters = names.filter { it == "updateCheckTimeUtc" || it == "minimumVersionCode" }
            .associateWith { uri?.getQueryParameter(it).orEmpty() }
        val ignored = names.filterNot { it == "updateCheckTimeUtc" || it == "minimumVersionCode" }.sorted()
        when (val result = SetupLinkParser.parse(uri?.scheme, uri?.host, parameters, ignored)) {
            is SetupLinkParserResultAccepted -> showAccepted(result.link, result.ignoredParameters)
            is SetupLinkParserResultRejected -> showRejected(result.reason)
        }
    }

    private fun showAccepted(link: com.hiromishikata.meetingvoiceinput.domain.SetupLink, ignored: List<String>) {
        val installed = packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()
        val plan = SetupSavePlanner.plan(link, installed)
        val message = "Update check time: ${link.updateCheckTimeUtc ?: "unchanged"}\nMinimum version (used for this check): ${link.minimumVersionCode ?: "not specified"}\n${formatIgnoredSettingsMessage(ignored)}"
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SetupLinkActivity).apply { text = message })
            addView(Button(this@SetupLinkActivity).apply {
                text = "Save"
                setOnClickListener {
                    val preferences = UpdatePreferences(this@SetupLinkActivity)
                    plan.saveUpdateCheckTimeUtc?.let { preferences.updateCheckTimeUtc = it }
                    UpdateScheduler.schedule(this@SetupLinkActivity)
                    if (plan.startImmediateUpdate) UpdateScheduler.scheduleImmediateCheck(this@SetupLinkActivity)
                    finish()
                }
            })
        }.withSystemBarPadding()
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun showRejected(reason: String) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SetupLinkActivity).apply { text = "The setup link was rejected: $reason" })
        }.withSystemBarPadding()
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun LinearLayout.withSystemBarPadding(): LinearLayout {
        setPadding(32, 32, 32, 32)
        ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val padding = MainContentPaddingCalculator.calculate(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom,
            )
            view.setPadding(padding.leftPx, padding.topPx, padding.rightPx, padding.bottomPx)
            insets
        }
        return this
    }
}
private typealias SetupLinkParserResultAccepted = com.hiromishikata.meetingvoiceinput.domain.SetupLinkResult.Accepted
private typealias SetupLinkParserResultRejected = com.hiromishikata.meetingvoiceinput.domain.SetupLinkResult.Rejected
