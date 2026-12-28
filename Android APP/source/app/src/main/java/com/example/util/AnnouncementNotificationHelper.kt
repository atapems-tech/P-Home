package com.example.util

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
import com.example.data.model.AnnouncementEntity
import kotlin.math.absoluteValue

enum class AnnouncementCategoryOption(val code: String, val persianLabel: String) {
    GENERAL_NEWS("GENERAL_NEWS", "اخبار ساختمان"),
    MAINTENANCE_OUTAGE("MAINTENANCE_OUTAGE", "قطعی و تعمیرات"),
    MEETING_DECISION("MEETING_DECISION", "جلسه و مصوبات"),
    FINANCE_CHARGE("FINANCE_CHARGE", "اطلاعیه مالی و شارژ")
}

object AnnouncementNotificationHelper {

    const val CHANNEL_ID = "building_announcements_urgent"
    private const val CHANNEL_NAME = "اطلاعیه‌ها و اخبار فوری ساختمان"
    private const val CHANNEL_DESC = "اعلان فوری اطلاعیه‌ها و اخبار مهم مدیر ساختمان برای ساکنان"
    const val EXTRA_OPEN_RESIDENT_TAB = "extra_open_resident_tab"
    const val TAB_ANNOUNCEMENTS = "ANNOUNCEMENTS"
    const val TAB_MY_PAYMENTS = "MY_PAYMENTS"

    const val SCOPE_ALL = "ALL"
    const val SCOPE_ALL_INSTANT_PUSH = "ALL_INSTANT_PUSH"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = CHANNEL_DESC
                        enableVibration(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            } catch (_: Throwable) {
                // Safe guard in unit test / headless environments
            }
        }
    }

    fun isInstantPushEnabled(announcement: AnnouncementEntity): Boolean {
        return announcement.targetScope.contains("PUSH", ignoreCase = true) ||
            announcement.priority.equals("CRITICAL", ignoreCase = true) ||
            announcement.priority.equals("URGENT", ignoreCase = true)
    }

    fun isImportantOrUrgent(announcement: AnnouncementEntity): Boolean {
        return announcement.priority.equals("CRITICAL", ignoreCase = true) ||
            announcement.priority.equals("URGENT", ignoreCase = true) ||
            announcement.priority.equals("IMPORTANT", ignoreCase = true) ||
            isInstantPushEnabled(announcement)
    }

    fun buildDisplayRange(categoryLabel: String, customRange: String): String {
        val cat = categoryLabel.trim()
        val range = customRange.trim()
        val combined = when {
            cat.isNotBlank() && range.isNotBlank() -> "$cat • $range"
            cat.isNotBlank() -> cat
            else -> range
        }
        return combined.take(110)
    }

    fun buildAnnouncementNotificationKey(announcement: AnnouncementEntity): String =
        "${announcement.id}|${announcement.updatedAt}"

    fun showAnnouncementNotification(
        context: Context,
        buildingName: String,
        announcement: AnnouncementEntity,
        notificationId: Int = "announcement_${announcement.id}".hashCode().absoluteValue
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_RESIDENT_TAB, TAB_ANNOUNCEMENTS)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
            val priorityTag = when {
                announcement.priority.equals("CRITICAL", true) || announcement.priority.equals("URGENT", true) -> "خبر فوری ساختمان"
                announcement.priority.equals("IMPORTANT", true) -> "اطلاعیه مهم ساختمان"
                else -> "اطلاعیه جدید ساختمان"
            }
            val title = "$priorityTag • ${announcement.title}"
            val shortBody = announcement.content.ifBlank { "اطلاعیه جدید در «$safeBuilding» منتشر شد." }
            val bigText = buildString {
                append("مجتمع: $safeBuilding\n")
                if (announcement.displayRange.isNotBlank()) {
                    append("دسته / بازه: ${announcement.displayRange}\n")
                }
                append(announcement.content)
                if (announcement.publishDate.isNotBlank()) {
                    append("\nتاریخ انتشار: ${announcement.publishDate}")
                }
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle(title)
                .setContentText(shortBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }
}
