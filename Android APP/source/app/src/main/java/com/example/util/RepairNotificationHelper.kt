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
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianNotificationEntity
import kotlin.math.absoluteValue

/**
 * ابزار ارسال اعلان سیستمی (Notification) به تعمیرکاران متخصص بر اساس حیطه کاری (الهام‌گرفته از اسنپ)
 */
object RepairNotificationHelper {

    const val CHANNEL_ID = "repair_order_offers"
    private const val CHANNEL_NAME = "اعلان سفارش‌های تعمیرات"
    private const val CHANNEL_DESC = "اعلان فوری پیشنهادهای تعمیر جدید مطابق تخصص ثبت‌شده سرویس‌کاران"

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
                val existing = manager.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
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

    fun showRepairOfferNotification(
        context: Context,
        order: RepairOrderEntity,
        technician: TechnicianEntity,
        notificationId: Int = "${order.id}_${technician.id}".hashCode().absoluteValue
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("extra_open_technician_offer_order_id", order.id)
                putExtra("extra_technician_id", technician.id)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val categoryLabel = RepairServiceCategory.persianLabel(order.serviceCategory)
            val urgencyLabel = RepairUrgency.persianLabel(order.urgency)
            val scopeLabel = RepairOrderScope.persianLabel(order.scope)
            val title = "پیشنهاد کار جدید • $categoryLabel"
            val shortBody = "${order.orderCode}: ${order.title} ($urgencyLabel)"
            val bigText = buildString {
                append("سفارش ${order.orderCode}: ${order.title}\n")
                append("حیطه: $categoryLabel • فوریت: $urgencyLabel\n")
                append("محدوده: $scopeLabel (واحد ${order.unitNumber}) • زمان: ${order.preferredTimeSlot}\n")
                append("سرویس‌کار هدف: ${technician.fullName}")
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle(title)
                .setContentText(shortBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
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

    fun showRepairOffersBatch(
        context: Context,
        order: RepairOrderEntity,
        dispatched: List<Pair<TechnicianEntity, TechnicianNotificationEntity>>
    ): Int {
        var sentCount = 0
        dispatched.forEach { (tech, offer) ->
            val ok = showRepairOfferNotification(
                context = context,
                order = order,
                technician = tech,
                notificationId = offer.id.hashCode().absoluteValue
            )
            if (ok) sentCount++
        }
        return sentCount
    }
}
