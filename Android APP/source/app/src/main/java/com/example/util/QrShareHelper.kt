package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.ui.viewmodel.ManagerQrState
import java.io.File
import java.io.FileOutputStream

/**
 * Shares building invitation links, human-readable invite codes, and ZXing QR PNG cards
 * via Android's standard share sheet using FileProvider from cacheDir (no storage permissions).
 */
object QrShareHelper {

    fun buildInviteShareMessage(
        buildingName: String,
        buildingId: String,
        qrState: ManagerQrState
    ): String {
        val codeLine = qrState.inviteCode.takeIf { it.isNotBlank() }?.let { "کد دعوت اختصاصی: $it\n" } ?: ""
        val linkLine = qrState.webInviteLink.takeIf { it.isNotBlank() }?.let { "لینک ورود مستقیم:\n$it\n\n" } ?: ""
        return buildString {
            append("دعوت‌نامه عضویت در ساختمان «$buildingName»\n")
            append("شناسه ساختمان: $buildingId\n")
            append("مدت اعتبار: ${qrState.validDays} روز (${qrState.validDays * 24} ساعت)\n\n")
            append(codeLine)
            append(linkLine)
            append("برای پیوستن به این ساختمان، روی لینک بالا کلیک کنید یا کد دعوت را در بخش «اتصال با کد QR/دعوت» اپلیکیشن P-Home وارد نمایید.")
        }
    }

    fun shareInviteText(
        context: Context,
        buildingName: String,
        buildingId: String,
        qrState: ManagerQrState
    ) {
        val message = buildInviteShareMessage(buildingName, buildingId, qrState)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "دعوت‌نامه ساختمان $buildingName")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(sendIntent, "ارسال لینک و کد دعوت به ساکنان"))
    }

    fun createShareableQrCardBitmap(
        qrContent: String,
        buildingName: String,
        inviteCode: String
    ): Bitmap? {
        val qrSize = 560
        val qrBitmap = QrCodeGenerator.generateQrBitmap(
            content = qrContent,
            sizePx = qrSize,
            foregroundColor = Color.rgb(18, 28, 45),
            backgroundColor = Color.WHITE,
            margin = 2
        ) ?: return null

        val cardWidth = 680
        val cardHeight = 820
        val card = Bitmap.createBitmap(cardWidth, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)
        canvas.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 48, 92)
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(32, 36, 45)
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 110, 125)
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText(buildingName.take(32), cardWidth / 2f, 64f, titlePaint)
        canvas.drawText("اسکن کد QR برای عضویت ساکن", cardWidth / 2f, 102f, subtitlePaint)

        val qrLeft = (cardWidth - qrSize) / 2f
        canvas.drawBitmap(qrBitmap, qrLeft, 128f, null)

        if (inviteCode.isNotBlank()) {
            canvas.drawText(inviteCode, cardWidth / 2f, 742f, codePaint)
        }
        canvas.drawText("P-Home", cardWidth / 2f, 786f, subtitlePaint)
        return card
    }

    fun writeQrCardToCacheFile(
        context: Context,
        buildingId: String,
        qrContent: String,
        buildingName: String,
        inviteCode: String
    ): File? {
        val cardBitmap = createShareableQrCardBitmap(qrContent, buildingName, inviteCode) ?: return null
        val dir = File(context.cacheDir, "qr_invites").apply { mkdirs() }
        val safeId = buildingId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "building" }
        val outFile = File(dir, "invite_$safeId.png")
        return try {
            FileOutputStream(outFile).use { stream ->
                cardBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun shareQrCodeImage(
        context: Context,
        buildingName: String,
        buildingId: String,
        qrState: ManagerQrState
    ) {
        val qrContent = qrState.webInviteLink.ifBlank { qrState.payload }
        val pngFile = writeQrCardToCacheFile(
            context = context,
            buildingId = buildingId,
            qrContent = qrContent,
            buildingName = buildingName,
            inviteCode = qrState.inviteCode
        )
        if (pngFile == null) {
            shareInviteText(context, buildingName, buildingId, qrState)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        val caption = buildInviteShareMessage(buildingName, buildingId, qrState)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "کد QR دعوت ساختمان $buildingName")
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری تصویر QR دعوت"))
    }
}
