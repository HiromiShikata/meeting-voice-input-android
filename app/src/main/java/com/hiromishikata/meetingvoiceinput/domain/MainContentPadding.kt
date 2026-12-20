package com.hiromishikata.meetingvoiceinput.domain

data class MainContentPadding(val leftPx: Int, val topPx: Int, val rightPx: Int, val bottomPx: Int)

object MainContentPaddingCalculator {
    fun calculate(leftInsetPx: Int, topInsetPx: Int, rightInsetPx: Int, bottomInsetPx: Int): MainContentPadding = MainContentPadding(
        leftPx = 32 + leftInsetPx,
        topPx = 32 + topInsetPx,
        rightPx = 32 + rightInsetPx,
        bottomPx = 32 + bottomInsetPx,
    )
}
