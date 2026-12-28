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
import com.example.data.model.UnitEntity
import kotlin.math.absoluteValue

/**
 * ابزار ارسال اعلان سیستمی (Notification) به کارتابل مدیر ساختمان هنگام ثبت درخواست عضویت واحد جدید
 */
object ManagerNotificationHelper {

    const val CHANNEL_ID = "manager_join_requests"
    private const val CHANNEL_NAME = "اعلان‌های کارتابل مدیر و تأیید واحدها"
    private const val CHANNEL_DESC = "اعلان فوری ثبت‌نام ساکن جدید و درخواست‌های تأیید عضویت واحد"
    const val EXTRA_OPEN_MANAGER_TAB = "extra_open_manager_tab"
    const val TAB_UNITS = "UNITS"
    const val TAB_FINANCE = "FINANCE"
    const val TAB_TICKETS = "TICKETS"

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

    fun buildPendingUnitNotificationKey(unit: UnitEntity): String =
        "${unit.id}|${unit.unitNumber}|${unit.residentName.trim()}|${unit.residentPhone.trim()}"

    fun showPendingJoinRequestNotification(
        context: Context,
        buildingName: String,
        unit: UnitEntity,
        notificationId: Int = "join_${unit.id}_${unit.unitNumber}".hashCode().absoluteValue
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_MANAGER_TAB, TAB_UNITS)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val safeBuilding = buildingName.ifBlank { "ساختمان" }
            val residentLabel = unit.residentName.ifBlank { "ساکن جدید" }
            val title = "درخواست تأیید عضویت • واحد ${unit.unitNumber}"
            val shortBody = "$residentLabel در «$safeBuilding» منتظر تأیید کارتابل مدیر است."
            val bigText = buildString {
                append("$residentLabel برای واحد ${unit.unitNumber} در مجتمع «$safeBuilding» ثبت‌نام کرده است.\n")
                if (unit.residentPhone.isNotBlank()) {
                    append("شماره تماس: ${unit.residentPhone}\n")
                }
                append("برای بررسی و تأیید یا رد عضویت وارد کارتابل واحدها شوید.")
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
