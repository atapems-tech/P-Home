package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingPoll
import com.example.data.repository.DirectMessageItem
import com.example.data.security.BuildingFinancePolicy
import kotlin.math.absoluteValue

/**
 * مدیریت اعلان‌های فوری OS برای پیام‌های مستقیم، نظرسنجی‌های جدید و یادآوری سررسید شارژ ماهانه
 */
object CommunityNotificationHelper {

    const val CHANNEL_COMMUNITY_ID = "community_messages_polls"
    private const val CHANNEL_COMMUNITY_NAME = "پیام‌ها، نظرسنجی‌ها و یادآور شارژ"
    private const val CHANNEL_COMMUNITY_DESC = "اعلان فوری برای پیام مستقیم جدید، نظرسنجی مصوبات و سررسید شارژ ماهانه"

    const val EXTRA_OPEN_COMMUNITY_MODE = "extra_open_community_mode"
    const val MODE_POLLS = 2
    const val MODE_MESSAGES = 3

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (manager.getNotificationChannel(CHANNEL_COMMUNITY_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_COMMUNITY_ID,
                        CHANNEL_COMMUNITY_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = CHANNEL_COMMUNITY_DESC
                        enableVibration(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            } catch (_: Throwable) {
                // Safe guard in unit test / headless environments
            }
        }
    }

    fun buildDueReminderKey(unitId: String, monthKey: String = PersianDateUtil.currentJalaliMonthKey()): String =
        "${unitId.ifBlank { "unit" }}|$monthKey"

    fun shouldTriggerDueReminder(
        policy: BuildingFinancePolicy,
        currentDebt: Long,
        currentJalaliDay: Int = PersianDateUtil.currentJalaliDate().day,
        daysBeforeWindow: Int = 3
    ): Boolean {
        if (currentDebt <= 0L) return false
        val daysRemaining = policy.daysUntilDue(currentJalaliDay)
        return daysRemaining in 0..daysBeforeWindow
    }

    fun showDirectMessageNotification(
        context: Context,
        buildingName: String,
        message: DirectMessageItem,
        notificationId: Int = "dm_${message.id}".hashCode().absoluteValue
    ): Boolean {
        if (!AnnouncementNotificationHelper.hasNotificationPermission(context)) return false
        ensureChannel(context)
        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AnnouncementNotificationHelper.EXTRA_OPEN_RESIDENT_TAB, AnnouncementNotificationHelper.TAB_ANNOUNCEMENTS)
                putExtra(EXTRA_OPEN_COMMUNITY_MODE, MODE_MESSAGES)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val senderLabel = if (message.senderRole.equals("MANAGER", true)) {
                "پیام جدید از مدیر ساختمان"
            } else {
                "پیام جدید از واحد ${PersianDateUtil.formatInt(message.unitNumber)}"
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_COMMUNITY_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle(senderLabel)
                .setContentText(message.body)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "${buildingName.ifBlank { "مجتمع مسکونی" }}\n${message.residentName}: ${message.body}"
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun showNewPollNotification(
        context: Context,
        buildingName: String,
        poll: BuildingPoll,
        notificationId: Int = "poll_${poll.id}".hashCode().absoluteValue
    ): Boolean {
        if (!AnnouncementNotificationHelper.hasNotificationPermission(context)) return false
        ensureChannel(context)
        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AnnouncementNotificationHelper.EXTRA_OPEN_RESIDENT_TAB, AnnouncementNotificationHelper.TAB_ANNOUNCEMENTS)
                putExtra(EXTRA_OPEN_COMMUNITY_MODE, MODE_POLLS)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val body = poll.description.ifBlank {
                "نظرسنجی جدید در ${buildingName.ifBlank { "ساختمان" }} فعال شد؛ لطفاً رأی واحد خود را ثبت کنید."
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_COMMUNITY_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle("نظرسنجی جدید: ${poll.title}")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun showChargeDueReminderNotification(
        context: Context,
        buildingName: String,
        unit: UnitEntity,
        daysRemaining: Int,
        policy: BuildingFinancePolicy,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        notificationId: Int = "due_${unit.id}_${PersianDateUtil.currentJalaliMonthKey()}".hashCode().absoluteValue
    ): Boolean {
        if (!AnnouncementNotificationHelper.hasNotificationPermission(context)) return false
        ensureChannel(context)
        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val whenText = when {
                daysRemaining <= 0 -> "امروز آخرین مهلت پرداخت شارژ ماهانه است."
                daysRemaining == 1 -> "فردا (روز ${PersianDateUtil.formatInt(policy.paymentDueDayOfMonth)}) مهلت پرداخت شارژ ماهانه است."
                else -> "${PersianDateUtil.formatInt(daysRemaining)} روز تا سررسید پرداخت شارژ (روز ${PersianDateUtil.formatInt(policy.paymentDueDayOfMonth)}) باقی مانده است."
            }
            val title = "یادآوری سررسید شارژ واحد ${PersianDateUtil.formatInt(unit.unitNumber)}"
            val body = "$whenText مانده بدهی: ${formatCurrency(unit.currentDebt)}"
            val notification = NotificationCompat.Builder(context, CHANNEL_COMMUNITY_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "${buildingName.ifBlank { "مجتمع مسکونی" }}\n$body"
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
