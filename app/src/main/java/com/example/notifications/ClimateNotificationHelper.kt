package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AgriculturalLocation
import com.example.model.AppModule
import com.example.model.WeatherReport
import kotlin.math.abs

object ClimateNotificationHelper {

    const val CHANNEL_ID = "jarka_yapu_critical_climate"
    const val EXTRA_OPEN_MODULE = "extra_open_module"
    const val EXTRA_PROVINCE_ID = "extra_province_id"

    private const val PREFS_NAME = "jarka_yapu_prefs"
    private const val KEY_ALERTS_ENABLED = "climate_alerts_enabled"
    private const val KEY_LAST_FINGERPRINT = "last_climate_alert_fingerprint"
    private const val KEY_LAST_ALERT_TS = "last_climate_alert_ts_ms"
    private const val KEY_LAST_ALERT_SUMMARY = "last_climate_alert_summary"
    private const val KEY_LAST_CHECK_STATUS = "last_climate_bg_check_status"
    private const val COOLDOWN_MILLIS = 6L * 60L * 60L * 1000L // 6 horas para alertas idénticas

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_climate_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_climate_desc)
                    enableVibration(true)
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val postGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return postGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun isAlertsEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ALERTS_ENABLED, true)
    }

    fun setAlertsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ALERTS_ENABLED, enabled)
            .apply()
    }

    fun getLastAlertStatusText(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_ALERT_SUMMARY, null)
            ?: prefs.getString(KEY_LAST_CHECK_STATUS, null)
    }

    fun recordCheckStatus(context: Context, status: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_CHECK_STATUS, status)
            .apply()
    }

    fun showCriticalClimateAlert(
        context: Context,
        weather: WeatherReport,
        assessment: CriticalClimateAlertAssessment,
        ignoreCooldown: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!assessment.isCritical) return false
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastFingerprint = prefs.getString(KEY_LAST_FINGERPRINT, null)
        val lastTimestamp = prefs.getLong(KEY_LAST_ALERT_TS, 0L)
        val isDuplicateWithinCooldown = lastFingerprint == assessment.fingerprint &&
            (nowMillis - lastTimestamp) in 0L..COOLDOWN_MILLIS

        if (!ignoreCooldown && isDuplicateWithinCooldown) {
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MODULE, AppModule.CLIMA.route)
            putExtra(EXTRA_PROVINCE_ID, weather.provinceId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            abs(weather.provinceId.hashCode()),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_climate_alert)
            .setContentTitle(assessment.title)
            .setContentText(assessment.shortSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(assessment.expandedBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = 7100 + (abs(weather.provinceId.hashCode()) % 1000)
        return dispatchNotification(
            context = context,
            notificationId = notificationId,
            provinceId = weather.provinceId,
            assessment = assessment,
            ignoreCooldown = ignoreCooldown,
            nowMillis = nowMillis
        )
    }

    fun showCriticalClimateAlertForLocation(
        context: Context,
        location: AgriculturalLocation,
        assessment: CriticalClimateAlertAssessment,
        ignoreCooldown: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!assessment.isCritical) return false
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false

        val notificationId = 7100 + (abs(location.id.hashCode()) % 1000)
        return dispatchNotification(
            context = context,
            notificationId = notificationId,
            provinceId = location.provinceId,
            assessment = assessment,
            ignoreCooldown = ignoreCooldown,
            nowMillis = nowMillis
        )
    }

    private fun dispatchNotification(
        context: Context,
        notificationId: Int,
        provinceId: String,
        assessment: CriticalClimateAlertAssessment,
        ignoreCooldown: Boolean,
        nowMillis: Long
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastFingerprint = prefs.getString(KEY_LAST_FINGERPRINT, null)
        val lastTimestamp = prefs.getLong(KEY_LAST_ALERT_TS, 0L)
        val isDuplicateWithinCooldown = lastFingerprint == assessment.fingerprint &&
            (nowMillis - lastTimestamp) in 0L..COOLDOWN_MILLIS

        if (!ignoreCooldown && isDuplicateWithinCooldown) {
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MODULE, AppModule.CLIMA.route)
            putExtra(EXTRA_PROVINCE_ID, provinceId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            abs(provinceId.hashCode()),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_climate_alert)
            .setContentTitle(assessment.title)
            .setContentText(assessment.shortSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(assessment.expandedBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            prefs.edit()
                .putString(KEY_LAST_FINGERPRINT, assessment.fingerprint)
                .putLong(KEY_LAST_ALERT_TS, nowMillis)
                .putString(KEY_LAST_ALERT_SUMMARY, "${assessment.title} · ${assessment.shortSummary}")
                .apply()
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
