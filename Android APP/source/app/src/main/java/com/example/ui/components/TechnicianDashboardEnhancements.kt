package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.RepairJobPhotoSet
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.CsvExcelExporter
import com.example.util.PersianDateUtil
import com.example.util.ScheduledServiceStatus
import com.example.util.TechnicianEarningsAnalytics
import com.example.util.TechnicianEarningsPeriod
import com.example.util.TechnicianSettlementPdfExporter
import com.example.util.TicketingIntelligenceEngine

/**
 * نوار دسترسی سریع صفحه اول پنل سرویس‌کار: تقویم سرویس‌های دوره‌ای، امتیاز و نظرات ساکنان، و درآمد ماه جاری
 */
@Composable
fun TechnicianQuickSummaryStrip(
    monthlyEarningsLabel: String,
    assignedServicesCount: Int,
    dueServicesCount: Int,
    averageRating: Double,
    reviewsCount: Int,
    onOpenEarnings: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenReviews: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avgText = PersianDateUtil.toPersianDigits(String.format(java.util.Locale.US, "%.1f", averageRating))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tech_quick_summary_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TechQuickTile(
            title = "درآمد این ماه",
            value = monthlyEarningsLabel,
            subtitle = "صورت‌حساب شمسی",
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            accent = StatusSuccess,
            onClick = onOpenEarnings,
            testTag = "tech_quick_earnings_tile",
            modifier = Modifier.weight(1.15f)
        )
        TechQuickTile(
            title = "تقویم سرویس",
            value = "${PersianDateUtil.formatInt(assignedServicesCount)} مورد",
            subtitle = if (dueServicesCount > 0) "${PersianDateUtil.formatInt(dueServicesCount)} نزدیک موعد" else "همه به‌روز",
            icon = Icons.Default.EventRepeat,
            accent = if (dueServicesCount > 0) StatusWarning else StatusInfo,
            onClick = onOpenServices,
            testTag = "tech_quick_services_tile",
            modifier = Modifier.weight(1f)
        )
        TechQuickTile(
            title = "امتیاز و نظرات",
            value = avgText,
            subtitle = "${PersianDateUtil.formatInt(reviewsCount)} نظر ثبت‌شده",
            icon = Icons.Default.Star,
            accent = StatusWarning,
            onClick = onOpenReviews,
            testTag = "tech_quick_reviews_tile",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TechQuickTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.CARD,
        accentTint = accent,
        elevation = 5.dp,
        pressScale = 0.945f,
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 84.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .glassInnerWell(shape = RoundedCornerShape(7.dp), accentTint = accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * کارت درآمد و صورت‌حساب سرویس‌کار با فیلتر بازه زمانی شمسی و خروجی متن / اکسل CSV
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianEarningsStatementCard(
    technician: TechnicianEntity,
    allOrders: List<RepairOrderEntity>,
    buildingName: String,
    formatCurrency: (Long) -> String,
    onExportMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedPeriod by remember { mutableStateOf(TechnicianEarningsPeriod.THIS_MONTH) }
    val summary = remember(technician, allOrders, selectedPeriod) {
        TechnicianEarningsAnalytics.computeSummary(technician, allOrders, selectedPeriod)
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        elevation = 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tech_earnings_statement_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "درآمد و صورت‌حساب شمسی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "گزارش کارهای تکمیل‌شده و تسویه با ساختمان",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TechnicianEarningsPeriod.entries.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.persianLabel) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tech_earnings_period_${period.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EarningsStatTile(
                    label = "درآمد کل (${PersianDateUtil.formatInt(summary.totalJobs)} کار)",
                    value = formatCurrency(summary.totalAmount),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                EarningsStatTile(
                    label = "میانگین هر سفارش",
                    value = formatCurrency(summary.averagePerJob),
                    accent = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EarningsStatTile(
                    label = "تسویه‌شده",
                    value = formatCurrency(summary.paidAmount),
                    accent = StatusSuccess,
                    modifier = Modifier.weight(1f)
                )
                EarningsStatTile(
                    label = "در انتظار تسویه",
                    value = formatCurrency(summary.pendingSettlementAmount),
                    accent = StatusWarning,
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.categoryBreakdown.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "سهم درآمد بر اساس تخصص",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                val maxCat = summary.categoryBreakdown.maxOf { it.amount }.coerceAtLeast(1L)
                summary.categoryBreakdown.forEach { cat ->
                    val ratio = (cat.amount.toFloat() / maxCat.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${cat.label} (${PersianDateUtil.formatInt(cat.count)} مورد)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = formatCurrency(cat.amount),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    text = "در بازه «${selectedPeriod.persianLabel}» هنوز کار تکمیل‌شده‌ای ثبت نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val text = TechnicianEarningsAnalytics.buildTextStatement(
                            technician = technician,
                            summary = summary,
                            buildingName = buildingName,
                            formatCurrency = formatCurrency
                        )
                        TechnicianEarningsAnalytics.shareTextStatement(context, text)
                            .onFailure { onExportMessage("خطا در باز کردن اشتراک‌گذاری صورت‌حساب.") }
                    },
                    enabled = summary.totalJobs > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tech_share_statement_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ارسال متنی", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        TechnicianSettlementPdfExporter.shareEarningsPdf(
                            context = context,
                            technician = technician,
                            summary = summary,
                            buildingName = buildingName,
                            formatCurrency = formatCurrency
                        )
                            .onSuccess { onExportMessage("فایل PDF صورت‌حساب آماده اشتراک‌گذاری است.") }
                            .onFailure { onExportMessage("خطا در تولید فایل PDF صورت‌حساب.") }
                    },
                    enabled = summary.totalJobs > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tech_export_statement_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("خروجی PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        val csv = TechnicianEarningsAnalytics.buildCsv(technician, summary)
                        CsvExcelExporter.exportAndShareCsv(
                            context = context,
                            fileNamePrefix = "tech_statement_${technician.id}_${selectedPeriod.name.lowercase()}",
                            title = "خروجی اکسل صورت‌حساب ${technician.fullName}",
                            csvContent = csv
                        )
                            .onSuccess { onExportMessage("فایل اکسل/CSV صورت‌حساب آماده اشتراک‌گذاری است.") }
                            .onFailure { onExportMessage("خطا در تولید فایل CSV صورت‌حساب.") }
                    },
                    enabled = summary.totalJobs > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tech_export_statement_csv_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("خروجی اکسل", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun EarningsStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .glassInnerWell(shape = RoundedCornerShape(14.dp), accentTint = accent)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * سرویس‌های دوره‌ای مرتبط با تخصص / پیمانکار سرویس‌کار برای برنامه‌ریزی بازدیدها
 */
@Composable
fun TechnicianAssignedServicesCard(
    technician: TechnicianEntity,
    services: List<ScheduledServiceEntity>,
    dueSoonDays: Int = 7,
    modifier: Modifier = Modifier
) {
    val relevant = remember(technician, services) {
        services.filter { svc ->
            matchesTechnicianService(technician, svc) || technician.matchesCategory(svc.serviceCategory)
        }.sortedBy { it.nextDueTimestamp }
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        elevation = 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tech_assigned_services_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تقویم سرویس‌های دوره‌ای (${PersianDateUtil.formatInt(relevant.size)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "بازدیدهای زمان‌بندی‌شده هم‌راستا با تخصص شما",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (relevant.isEmpty()) {
                Text(
                    text = "در حال حاضر سرویس دوره‌ای مرتبط با تخصص شما ثبت نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                relevant.take(6).forEach { svc ->
                    val status = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(svc, dueSoonDays = dueSoonDays)
                    val (bg, fg, statusLabel) = when (status) {
                        ScheduledServiceStatus.OVERDUE -> Triple(StatusErrorContainer, OnStatusErrorContainer, "معوق")
                        ScheduledServiceStatus.DUE_SOON -> Triple(StatusWarningContainer, OnStatusWarningContainer, "نزدیک موعد")
                        ScheduledServiceStatus.IN_ORDER -> Triple(StatusInfoContainer, OnStatusInfoContainer, "در حال اجرا")
                        ScheduledServiceStatus.UP_TO_DATE -> Triple(StatusSuccessContainer, OnStatusSuccessContainer, "به‌روز")
                    }
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassInnerWell(shape = RoundedCornerShape(12.dp), accentTint = fg)
                            .testTag("tech_assigned_service_${svc.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    svc.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${RepairServiceCategory.persianLabel(svc.serviceCategory)} • ${TicketingIntelligenceEngine.formatRemainingOrOverdueLabel(svc)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = statusLabel,
                                    color = fg,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * کارت خلاصه رزومه حرفه‌ای سرویس‌کار با دکمه ویرایش مستقیم توسط خود تعمیرکار
 */
@Composable
fun TechnicianSelfResumeCard(
    technician: TechnicianEntity,
    resume: TechnicianResumeProfile?,
    onEditResumeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        elevation = 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tech_self_resume_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "رزومه، مدارک و ساعات کاری من",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val isResumeEmpty = resume == null || (resume.bio.isBlank() && resume.certifications.isEmpty() && resume.yearsOfExperience == 0)
            if (isResumeEmpty) {
                Text(
                    text = "رزومه خود را تکمیل کنید تا مدیر و ساکنان هنگام انتخاب متخصص، سابقه کار، مدارک فنی و تعهد گارانتی شما را ببینند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "سابقه: ${PersianDateUtil.formatInt(resume.yearsOfExperience)} سال • ساعات کاری: ${PersianDateUtil.toPersianDigits(resume.serviceHours.ifBlank { "۸ تا ۲۲" })}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (resume.bio.isNotBlank()) {
                    Text(resume.bio, style = MaterialTheme.typography.bodySmall)
                }
                if (resume.warrantyPolicy.isNotBlank()) {
                    Text(
                        text = "تعهد گارانتی: ${resume.warrantyPolicy}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusSuccess
                    )
                }
                if (resume.certifications.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        resume.certifications.forEach { cert ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = cert,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onEditResumeClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tech_self_edit_resume_button")
            ) {
                Text(
                    text = if (isResumeEmpty) "تکمیل رزومه و مدارک" else "ویرایش رزومه و ساعات کاری",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * انتخاب و پیش‌نمایش عکس قبل و بعد از کار بدون نیاز به مجوز حافظه (Android Photo Picker)
 */
@Composable
fun TechnicianBeforeAfterPhotosRow(
    orderId: String,
    photoSet: RepairJobPhotoSet?,
    onPhotoPicked: (isBefore: Boolean, uriString: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val beforePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPhotoPicked(true, uri.toString())
    }
    val afterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPhotoPicked(false, uri.toString())
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        JobPhotoSlot(
            label = "عکس قبل از کار",
            uriString = photoSet?.beforePhotoUri.orEmpty(),
            onPick = { beforePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onClear = { onPhotoPicked(true, "") },
            testTag = "tech_photo_before_$orderId",
            modifier = Modifier.weight(1f)
        )
        JobPhotoSlot(
            label = "عکس بعد از کار",
            uriString = photoSet?.afterPhotoUri.orEmpty(),
            onPick = { afterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onClear = { onPhotoPicked(false, "") },
            testTag = "tech_photo_after_$orderId",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun JobPhotoSlot(
    label: String,
    uriString: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onPick)
            .testTag(testTag)
    ) {
        if (uriString.isBlank()) {
            Column(
                modifier = Modifier.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            val context = LocalContext.current
            val loadedBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val uri = Uri.parse(uriString)
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                            BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                        }
                    }.getOrNull()
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                val bmp = loadedBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = label,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(StatusError.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "حذف $label", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}
