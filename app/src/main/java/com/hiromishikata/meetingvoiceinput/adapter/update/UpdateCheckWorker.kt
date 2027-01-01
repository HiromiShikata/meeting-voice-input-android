package com.hiromishikata.meetingvoiceinput.adapter.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.domain.ReleaseInfo
import com.hiromishikata.meetingvoiceinput.domain.ReleaseResponseAction
import com.hiromishikata.meetingvoiceinput.domain.ReleaseResponsePlanner
import com.hiromishikata.meetingvoiceinput.domain.UpdateAuthorization
import com.hiromishikata.meetingvoiceinput.domain.UpdateTokenNotice
import com.hiromishikata.meetingvoiceinput.domain.UpdateTokenNotices
import com.hiromishikata.meetingvoiceinput.domain.ReleaseNotes
import com.hiromishikata.meetingvoiceinput.domain.ReleaseAssetSelector
import com.hiromishikata.meetingvoiceinput.domain.ReleaseWithAsset
import com.hiromishikata.meetingvoiceinput.domain.UpdateCheckAction
import com.hiromishikata.meetingvoiceinput.domain.UpdateCheckPlanner
import com.hiromishikata.meetingvoiceinput.domain.ImmediateUpdateRetry
import com.hiromishikata.meetingvoiceinput.domain.ImmediateUpdateRetryPlanner
import com.hiromishikata.meetingvoiceinput.SettingsActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import org.json.JSONException
import java.io.File

class UpdateCheckWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val isImmediate = inputData.getBoolean("immediate", false)
        try {
            val preferences = UpdatePreferences(applicationContext)
            val token = preferences.updateToken
            val request = Request.Builder()
                .url(releasesUrlProvider())
                .header("Accept", "application/vnd.github+json")
                .apply {
                    UpdateAuthorization.authorizationHeaders(token).forEach { (name, value) -> header(name, value) }
                }
                .build()
            val body = OkHttpClient.Builder().followRedirects(true).build().newCall(request).execute().use { response ->
                when (ReleaseResponsePlanner.plan(response.code, UpdateAuthorization.headerValue(token) != null, isImmediate)) {
                    ReleaseResponseAction.RETRY_LATER -> {
                        Log.w("UpdateCheckWorker", "Anonymous update check was rate limited: ${response.code}")
                        val rateLimited = "Failed: GitHub rate limited the check (HTTP ${response.code})."
                        when (ImmediateUpdateRetryPlanner.plan(isImmediateRequest = isImmediate, failedWithNetworkError = true, previousAttempts = runAttemptCount)) {
                            ImmediateUpdateRetry.RETRY -> {
                                recordUpdateCheck("$rateLimited Retrying.")
                                return@withContext Result.retry()
                            }
                            ImmediateUpdateRetry.GIVE_UP -> {
                                recordUpdateCheck(rateLimited)
                                return@withContext Result.failure()
                            }
                        }
                    }
                    ReleaseResponseAction.SHOW_REJECTED_TOKEN -> {
                        Log.w("UpdateCheckWorker", "GitHub rejected the update token: ${response.code}")
                        recordUpdateCheck("Failed: GitHub rejected the update token.")
                        notifyTokenProblem(UpdateTokenNotice.INVALID)
                        return@withContext Result.success()
                    }
                    ReleaseResponseAction.CONTINUE -> Unit
                }
                if (!response.isSuccessful) error("GitHub release request failed: ${response.code}")
                response.body?.string() ?: error("Empty release response")
            }
            val releases = ReleaseJsonParser.parse(body).map { it.release.copy(assetUrl = it.apkDownloadUrl) }
            val installed = applicationContext.packageManager
                .getPackageInfo(applicationContext.packageName, 0).longVersionCode.toInt()
            UpdateApkFile.deleteStaleDownloads(File(applicationContext.filesDir, "updates"), installed).forEach { fileName ->
                Log.w("UpdateCheckWorker", "Could not delete stale update download $fileName")
            }
            val newer = ReleaseNotes.newerThan(installed, releases).map { release -> ReleaseWithAsset(release, release.assetUrl) }
            when (UpdateCheckPlanner.plan(newer, NotificationManagerCompat.from(applicationContext).areNotificationsEnabled())) {
                UpdateCheckAction.NONE -> {
                    recordUpdateCheck("Up to date. Latest release: ${releases.maxByOrNull { it.versionCode }?.tagName ?: "none"}.")
                }
                UpdateCheckAction.DOWNLOAD_AND_NOTIFY -> {
                    val apk = downloadApk(newer.first().release, token)
                    notifyUpdate(newer.map { it.release }, apk)
                    val installPermissionMessage = if (applicationContext.packageManager.canRequestPackageInstalls()) {
                        ""
                    } else {
                        " Allow installs from this app to install it."
                    }
                    recordUpdateCheck("Downloaded ${newer.first().release.tagName}; update notification posted.$installPermissionMessage")
                }
                UpdateCheckAction.DOWNLOAD_ONLY_NOTIFICATION_DENIED -> {
                    downloadApk(newer.first().release, token)
                    Log.w("UpdateCheckWorker", "Notification permission is not granted; update notification was not posted")
                    recordUpdateCheck("Downloaded ${newer.first().release.tagName}; not notified because notifications are not allowed.")
                }
            }
            Result.success()
        } catch (error: JSONException) {
            Log.e("UpdateCheckWorker", "Update check failed: ${error.message ?: "invalid release response"}")
            recordUpdateCheck("Failed: GitHub returned an invalid release response.")
            Result.failure()
        } catch (error: IOException) {
            when (ImmediateUpdateRetryPlanner.plan(isImmediateRequest = isImmediate, failedWithNetworkError = true, previousAttempts = runAttemptCount)) {
                ImmediateUpdateRetry.RETRY -> {
                    Log.w("UpdateCheckWorker", "Update check retrying after network error (attempt $runAttemptCount)")
                    recordUpdateCheck("Network error; retrying.")
                    Result.retry()
                }
                ImmediateUpdateRetry.GIVE_UP -> {
                    Log.e("UpdateCheckWorker", "Update check failed: ${error.message ?: "I/O error"}")
                    recordUpdateCheck("Failed: network error (${error.message ?: "I/O error"}).")
                    Result.failure()
                }
            }
        } catch (error: Exception) {
            Log.e("UpdateCheckWorker", "Update check failed: ${error.message ?: error::class.simpleName}")
            recordUpdateCheck("Failed: ${error.message ?: error::class.simpleName}.")
            Result.failure()
        }
    }

    companion object {
        var releasesUrlProvider: () -> String = { ReleaseAssetSelector.releasesUrl("HiromiShikata", "meeting-voice-input-android") }
    }

    private fun recordUpdateCheck(result: String) {
        val preferences = UpdatePreferences(applicationContext)
        preferences.lastUpdateCheckMillis = System.currentTimeMillis()
        preferences.lastUpdateCheckResult = result
    }

    private fun downloadApk(release: ReleaseInfo, token: String): File {
        val assetUrl = release.assetUrl.takeIf(String::isNotBlank) ?: error("APK asset is missing for ${release.tagName}")
        val destination = File(applicationContext.filesDir, "updates/meeting-voice-input-${release.versionCode}.apk")
        destination.parentFile?.mkdirs()
        val request = Request.Builder().url(assetUrl)
            .header("Accept", "application/octet-stream")
            .apply {
                UpdateAuthorization.authorizationHeaders(token).forEach { (name, value) -> header(name, value) }
            }
            .build()
        OkHttpClient.Builder().followRedirects(true).build().newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("APK download failed: ${response.code}")
            response.body?.byteStream()?.use { input -> UpdateApkFile.writeCompleted(destination, input) }
                ?: error("APK download returned an empty body")
        }
        return destination
    }

    private fun notifyUpdate(releases: List<ReleaseInfo>, apk: File) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && applicationContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.w("UpdateCheckWorker", "Notification permission is not granted; update notification was not posted")
            return
        }
        val uri = FileProvider.getUriForFile(applicationContext, "${applicationContext.packageName}.fileprovider", apk)
        val installIntent = UpdateInstallIntents.installActivity(applicationContext, uri)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, apk.name.hashCode(), installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(1, NotificationCompat.Builder(applicationContext, "updates")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Updates are available")
            .setStyle(NotificationCompat.BigTextStyle().bigText(releases.joinToString("\n") { it.body }))
            .setContentIntent(pendingIntent).setAutoCancel(true).build())
    }

    private fun notifyTokenProblem(notice: UpdateTokenNotice) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && applicationContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val settingsIntent = android.content.Intent(applicationContext, SettingsActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            2,
            settingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.createNotificationChannel(NotificationChannel("updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(2, NotificationCompat.Builder(applicationContext, "updates")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Could not check for updates")
            .setContentText(UpdateTokenNotices.textFor(notice))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true).build())
    }
}
