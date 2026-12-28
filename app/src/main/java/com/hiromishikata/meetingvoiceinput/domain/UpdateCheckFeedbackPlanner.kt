package com.hiromishikata.meetingvoiceinput.domain

enum class UpdateCheckWorkState { ENQUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED, BLOCKED }

data class UpdateCheckFeedbackPlan(val text: String, val refreshStatus: Boolean)

object UpdateCheckFeedbackPlanner {
    fun plan(state: UpdateCheckWorkState, runAttemptCount: Int, networkAvailable: Boolean): UpdateCheckFeedbackPlan = when {
        state == UpdateCheckWorkState.ENQUEUED && runAttemptCount > 0 ->
            UpdateCheckFeedbackPlan("Update check did not finish. Retrying automatically.", true)
        state == UpdateCheckWorkState.ENQUEUED && !networkAvailable ->
            UpdateCheckFeedbackPlan("Update check is waiting for a network connection.", false)
        state == UpdateCheckWorkState.ENQUEUED || state == UpdateCheckWorkState.BLOCKED ->
            UpdateCheckFeedbackPlan("Update check is waiting to start.", false)
        state == UpdateCheckWorkState.RUNNING ->
            UpdateCheckFeedbackPlan("Update check is running.", false)
        state == UpdateCheckWorkState.SUCCEEDED ->
            UpdateCheckFeedbackPlan("Update check finished: succeeded.", true)
        state == UpdateCheckWorkState.FAILED ->
            UpdateCheckFeedbackPlan("Update check finished: failed.", true)
        state == UpdateCheckWorkState.CANCELLED ->
            UpdateCheckFeedbackPlan("Update check finished: cancelled.", true)
        else -> UpdateCheckFeedbackPlan("Update check is waiting to start.", false)
    }
}
