package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil

fun matchesTechnicianOrder(tech: TechnicianEntity, order: RepairOrderEntity): Boolean {
    if (tech.id.isNotBlank() && order.technicianId.isNotBlank()) {
        return order.technicianId == tech.id
    }
    val cleanTechPhone = PersianDateUtil.toLatinDigits(tech.phoneNumber).filter { it.isDigit() }
    val cleanOrderPhone = PersianDateUtil.toLatinDigits(order.technicianPhone).filter { it.isDigit() }
    if (cleanTechPhone.length >= 8 && cleanOrderPhone == cleanTechPhone) return true
    return tech.fullName.isNotBlank() && order.technicianName.trim().equals(tech.fullName.trim(), ignoreCase = true)
}

fun matchesTechnicianService(tech: TechnicianEntity, service: ScheduledServiceEntity): Boolean {
    val cleanTechPhone = PersianDateUtil.toLatinDigits(tech.phoneNumber).filter { it.isDigit() }
    val cleanSvcPhone = PersianDateUtil.toLatinDigits(service.vendorPhone).filter { it.isDigit() }
    if (cleanTechPhone.length >= 8 && cleanSvcPhone == cleanTechPhone) return true
    if (tech.fullName.isNotBlank() && service.vendorName.contains(tech.fullName.trim(), ignoreCase = true)) return true
    return tech.companyName.isNotBlank() && service.vendorName.contains(tech.companyName.trim(), ignoreCase = true)
}

fun reviewsMatchingTechnician(tech: TechnicianEntity, reviews: List<TechnicianReview>): List<TechnicianReview> {
    return reviews.filter {
        (tech.id.isNotBlank() && it.technicianId == tech.id) ||
            (tech.fullName.isNotBlank() && it.technicianName.trim().equals(tech.fullName.trim(), ignoreCase = true))
    }.sortedByDescending { it.timestamp }
}

fun technicianDisplayInitial(fullName: String): String {
    val trimmed = fullName.trim()
        .removePrefix("مهندس")
        .removePrefix("آقای")
        .removePrefix("استاد")
        .trim()
    return trimmed.firstOrNull()?.toString() ?: "ت"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TechnicianProfileResumeDialog(
    technician: TechnicianEntity,
    resume: TechnicianResumeProfile?,
    reviews: List<TechnicianReview>,
    repairOrders: List<RepairOrderEntity>,
    scheduledServices: List<ScheduledServiceEntity> = emptyList(),
    isManagerMode: Boolean,
    formatCurrency: (Long) -> String,
    onRateTechnicianClick: () -> Unit,
    onEditResumeClick: (() -> Unit)? = null,
    onEditProfileClick: (() -> Unit)? = null,
    onDeleteReviewClick: ((TechnicianReview) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember(technician.id) { mutableIntStateOf(0) } // 0 = رزومه، 1 = نظرات، 2 = سابقه کاری
    var reviewFilter by remember { mutableIntStateOf(0) } // 0 = همه، 1 = ۵ ستاره، 2 = ۴ و کمتر
    var pendingDeleteReview by remember { mutableStateOf<TechnicianReview?>(null) }

    val techReviews = remember(technician.id, technician.fullName, reviews) {
        reviewsMatchingTechnician(technician, reviews)
    }
    val matchedOrders = remember(technician.id, technician.fullName, technician.phoneNumber, repairOrders) {
        repairOrders.filter { matchesTechnicianOrder(technician, it) }
            .sortedByDescending { it.updatedTimestamp }
    }
    val matchedServices = remember(technician.id, technician.fullName, technician.companyName, scheduledServices) {
        scheduledServices.filter { matchesTechnicianService(technician, it) }
    }

    val completedInBuilding = remember(matchedOrders) {
        matchedOrders.count { it.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID) }
    }
    val totalJobsCount = maxOf(technician.completedJobsCount, completedInBuilding)
    val avgRating = remember(techReviews, technician.ratingAverage) {
        if (techReviews.isEmpty()) technician.ratingAverage else techReviews.map { it.rating }.average()
    }
    val avgFormatted = PersianDateUtil.toPersianDigits(String.format(java.util.Locale.US, "%.1f", avgRating))
    val totalVolume = remember(matchedOrders) {
        matchedOrders.filter { it.status != RepairOrderStatus.CANCELLED }
            .sumOf { if (it.finalCost > 0L) it.finalCost else it.estimatedCost }
    }

    val filteredReviews = remember(techReviews, reviewFilter) {
        when (reviewFilter) {
            1 -> techReviews.filter { it.rating == 5 }
            2 -> techReviews.filter { it.rating <= 4 }
            else -> techReviews
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .heightIn(max = 780.dp)
                .testTag("technician_profile_resume_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Hero header with gradient avatar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = technicianDisplayInitial(technician.fullName),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = technician.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (technician.isVerified) {
                                        Icon(
                                            Icons.Default.Verified,
                                            contentDescription = "تأیید صلاحیت‌شده",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (technician.companyName.isNotBlank()) {
                                    Text(
                                        text = technician.companyName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (technician.isOnline) StatusSuccessContainer else StatusErrorContainer
                                    ) {
                                        Text(
                                            text = if (technician.isOnline) "آنلاین و آماده" else "آفلاین",
                                            color = if (technician.isOnline) OnStatusSuccessContainer else OnStatusErrorContainer,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    val expYears = resume?.yearsOfExperience ?: 0
                                    if (expYears > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                        ) {
                                            Text(
                                                text = "${PersianDateUtil.formatInt(expYears)} سال سابقه",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            val governance = LocalDataGovernanceContext.current
                            val phoneEval = remember(technician, isManagerMode, governance) {
                                governance.evaluateTechPhone(
                                    technician = technician,
                                    overrideRole = if (isManagerMode) com.example.ui.viewmodel.UserRole.MANAGER else governance.role
                                )
                            }
                            if (technician.phoneNumber.isNotBlank() && phoneEval.isAllowed) {
                                IconButton(
                                    onClick = {
                                        if (isManagerMode) {
                                            governance.onAuditManagerPhoneAccess("تماس با تکنسین ${technician.fullName}")
                                        }
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${technician.phoneNumber}"))
                                            context.startActivity(intent)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("tech_profile_call_button")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "تماس با سرویس‌کار", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }

                        val headerGovernance = LocalDataGovernanceContext.current
                        val headerPhoneEval = remember(technician, isManagerMode, headerGovernance) {
                            headerGovernance.evaluateTechPhone(
                                technician = technician,
                                overrideRole = if (isManagerMode) com.example.ui.viewmodel.UserRole.MANAGER else headerGovernance.role
                            )
                        }
                        if (technician.phoneNumber.isNotBlank() && !headerPhoneEval.isAllowed) {
                            MaskedContactBadge(
                                rawPhone = technician.phoneNumber,
                                evaluation = headerPhoneEval,
                                onUnlockClick = {
                                    headerGovernance.onRequestUnlock(headerPhoneEval, "شماره تماس ${technician.fullName}")
                                },
                                testTag = "tech_profile_masked_phone"
                            )
                        }

                        // Compact KPI bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ResumeMiniKpi("امتیاز کل", "$avgFormatted / ۵", StatusWarning, Modifier.weight(1f))
                            ResumeMiniKpi("تعداد نظر", "${PersianDateUtil.formatInt(techReviews.size)} نظر", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            ResumeMiniKpi("کارهای انجام‌شده", "${PersianDateUtil.formatInt(totalJobsCount)} کار", StatusSuccess, Modifier.weight(1.1f))
                        }
                    }
                }

                // 3 Tabs
                PrimaryTabRow(selectedTabIndex = activeTab) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("رزومه و مدارک", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("tech_profile_tab_resume")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("نظرات (${PersianDateUtil.formatInt(techReviews.size)})", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("tech_profile_tab_reviews")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text("سابقه (${PersianDateUtil.formatInt(matchedOrders.size)})", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("tech_profile_tab_history")
                    )
                }

                // Scrollable tab content
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeTab) {
                        0 -> {
                            // Specialties
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("حیطه‌های تخصصی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    technician.specialtiesList().forEach { code ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(repairServiceCategoryIcon(code), contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                                Text(
                                                    text = RepairServiceCategory.persianLabel(code),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Bio
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("درباره و خلاصه رزومه کاری", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = resume?.bio?.takeIf { it.isNotBlank() }
                                            ?: "هنوز توضیح رزومه‌ای برای این سرویس‌کار ثبت نشده است. ${if (isManagerMode) "از دکمه «ویرایش رزومه» می‌توانید سوابق و مدارک را تکمیل کنید." else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (resume?.bio.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Details rows
                            ResumeDetailRow(Icons.Default.Schedule, "ساعات پاسخ‌گویی و شیفت", resume?.serviceHours?.ifBlank { "۸ تا ۲۲" } ?: "۸ تا ۲۲")
                            val baseFee = resume?.baseFeeNote.orEmpty()
                            if (baseFee.isNotBlank()) {
                                ResumeDetailRow(Icons.Default.Payments, "توضیح تعرفه و ایاب‌وذهاب", baseFee)
                            }
                            val warrantyText = resume?.warrantyPolicy.orEmpty()
                            if (warrantyText.isNotBlank()) {
                                ResumeDetailRow(Icons.Default.Shield, "تعهد ضمانت پس از تعمیر", warrantyText)
                            }

                            // Certifications
                            val certifications = resume?.certifications.orEmpty()
                            if (certifications.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("مدارک، مجوزها و گواهینامه‌های فنی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        certifications.forEach { cert ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = StatusSuccessContainer
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(14.dp), tint = OnStatusSuccessContainer)
                                                    Text(cert, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = OnStatusSuccessContainer)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (isManagerMode && (onEditResumeClick != null || onEditProfileClick != null)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (onEditResumeClick != null) {
                                        Button(
                                            onClick = onEditResumeClick,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_edit_technician_resume")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("ویرایش رزومه", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (onEditProfileClick != null) {
                                        OutlinedButton(
                                            onClick = onEditProfileClick,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("ویرایش اطلاعات", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            // Rating breakdown bars
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("توزیع امتیازهای ثبت‌شده", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    for (star in 5 downTo 1) {
                                        val count = techReviews.count { it.rating == star }
                                        val ratio = if (techReviews.isEmpty()) 0f else count.toFloat() / techReviews.size.toFloat()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "${PersianDateUtil.formatInt(star)} ★",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = StatusWarning,
                                                modifier = Modifier.width(34.dp)
                                            )
                                            LinearProgressIndicator(
                                                progress = { ratio },
                                                color = StatusWarning,
                                                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                            )
                                            Text(
                                                text = PersianDateUtil.formatInt(count),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(22.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Review filter chips
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    0 to "همه (${PersianDateUtil.formatInt(techReviews.size)})",
                                    1 to "۵ ستاره",
                                    2 to "۴ و کمتر"
                                ).forEach { (idx, label) ->
                                    FilterChip(
                                        selected = reviewFilter == idx,
                                        onClick = { reviewFilter = idx },
                                        label = { Text(label, fontSize = 11.sp) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            if (filteredReviews.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "هنوز نظری در این فیلتر ثبت نشده است. اولین نفری باشید که تجربه همکاری را ثبت می‌کند.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                filteredReviews.forEach { review ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth().testTag("tech_review_item_${review.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val roleLabel = if (review.reviewerRole.equals("MANAGER", true)) "مدیر ساختمان" else "ساکن"
                                                    Text(
                                                        text = buildString {
                                                            append(review.reviewerName.ifBlank { roleLabel })
                                                            if (review.unitNumber > 0) append(" • واحد ${PersianDateUtil.formatInt(review.unitNumber)}")
                                                        },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    val meta = buildList {
                                                        if (review.createdDateJalali.isNotBlank()) add(PersianDateUtil.toPersianDigits(review.createdDateJalali))
                                                        if (review.repairOrderCode.isNotBlank()) add("سفارش ${review.repairOrderCode}")
                                                    }.joinToString(" • ")
                                                    if (meta.isNotBlank()) {
                                                        Text(meta, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Surface(shape = RoundedCornerShape(6.dp), color = StatusWarning.copy(alpha = 0.16f)) {
                                                        Text(
                                                            text = "★ ${PersianDateUtil.formatInt(review.rating)}/۵",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = StatusWarning,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    if (isManagerMode && onDeleteReviewClick != null) {
                                                        IconButton(
                                                            onClick = { pendingDeleteReview = review },
                                                            modifier = Modifier.minimumInteractiveComponentSize()
                                                        ) {
                                                            Icon(Icons.Default.Delete, contentDescription = "حذف نظر", tint = StatusError, modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                }
                                            }
                                            if (review.tags.isNotEmpty()) {
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    review.tags.forEach { tag ->
                                                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                                                            Text(tag, fontSize = 10.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                        }
                                                    }
                                                }
                                            }
                                            if (review.comment.isNotBlank()) {
                                                Text(review.comment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            // Work history KPI summary for manager
                            if (isManagerMode && matchedOrders.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "تکمیل‌شده در ساختمان: ${PersianDateUtil.formatInt(completedInBuilding)} از ${PersianDateUtil.formatInt(matchedOrders.size)} سفارش",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = formatCurrency(totalVolume),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            if (matchedOrders.isEmpty() && matchedServices.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.WorkHistory, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
                                        Text(
                                            text = "هنوز سفارشی در این ساختمان به نام این سرویس‌کار ثبت نشده است.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                if (matchedOrders.isNotEmpty()) {
                                    Text("سوابق سفارش‌های تعمیر:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    matchedOrders.forEach { order ->
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth().testTag("tech_history_order_${order.orderCode}")
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${order.orderCode} • ${order.title}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    RepairOrderStatusBadge(order.status)
                                                }
                                                val unitPart = if (order.unitNumber > 0) "واحد ${PersianDateUtil.formatInt(order.unitNumber)}" else "مشاعات"
                                                val cost = if (order.finalCost > 0L) order.finalCost else order.estimatedCost
                                                Text(
                                                    text = "${RepairOrderScope.persianLabel(order.scope)} ($unitPart) • ${PersianDateUtil.formatJalaliDate(order.updatedTimestamp)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (order.partsSummary.isNotBlank()) {
                                                    Text("قطعات تعویضی: ${order.partsSummary}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (isManagerMode && cost > 0L) {
                                                        Text(formatCurrency(cost), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = StatusSuccess)
                                                    } else {
                                                        Spacer(modifier = Modifier.width(1.dp))
                                                    }
                                                    if (order.residentRating > 0) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Icon(Icons.Default.Star, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(14.dp))
                                                            Text("${PersianDateUtil.formatInt(order.residentRating)}/۵", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (matchedServices.isNotEmpty()) {
                                    Text("سرویس‌های دوره‌ای طرف قرارداد:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    matchedServices.forEach { svc ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(svc.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                    Text("هر ${PersianDateUtil.formatInt(svc.intervalDays)} روز", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Pinned Footer
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("بستن")
                    }
                    Button(
                        onClick = onRateTechnicianClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tech_profile_rate_button")
                    ) {
                        Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ثبت امتیاز و نظر جدید", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    pendingDeleteReview?.let { target ->
        Dialog(onDismissRequest = { pendingDeleteReview = null }) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("حذف نظر کاربر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("آیا از حذف این نظر مطمئن هستید؟ میانگین امتیاز سرویس‌کار به‌روزرسانی می‌شود.", style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { pendingDeleteReview = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("انصراف")
                        }
                        Button(
                            onClick = {
                                onDeleteReviewClick?.invoke(target)
                                pendingDeleteReview = null
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("حذف نظر")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeMiniKpi(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1)
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun ResumeDetailRow(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTechnicianResumeDialog(
    technician: TechnicianEntity,
    initialResume: TechnicianResumeProfile?,
    onSave: (TechnicianResumeProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var yearsText by remember(technician.id, initialResume) {
        val years = initialResume?.yearsOfExperience ?: 0
        mutableStateOf(if (years > 0) years.toString() else "")
    }
    var bio by remember(technician.id, initialResume) { mutableStateOf(initialResume?.bio.orEmpty()) }
    var serviceHours by remember(technician.id, initialResume) { mutableStateOf(initialResume?.serviceHours?.ifBlank { "۸ تا ۲۲" } ?: "۸ تا ۲۲") }
    var baseFeeNote by remember(technician.id, initialResume) { mutableStateOf(initialResume?.baseFeeNote.orEmpty()) }
    var warrantyPolicy by remember(technician.id, initialResume) { mutableStateOf(initialResume?.warrantyPolicy.orEmpty()) }
    var newCertInput by remember { mutableStateOf("") }
    val certs = remember(technician.id, initialResume) {
        mutableStateListOf<String>().apply { addAll(initialResume?.certifications.orEmpty()) }
    }
    val suggestedCerts = remember {
        listOf("گواهینامه فنی و حرفه‌ای", "مجوز شرکت آسانسور", "بیمه مسئولیت مدنی", "تخصص موتورخانه و مشعل", "تابلو برق صنعتی")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 760.dp)
                .testTag("edit_technician_resume_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("ویرایش رزومه و مدارک سرویس‌کار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(technician.fullName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = yearsText,
                            onValueChange = { yearsText = PersianDateUtil.toLatinDigits(it).filter { ch -> ch.isDigit() } },
                            label = { Text("سابقه فعالیت (سال)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("resume_years_input")
                        )
                        OutlinedTextField(
                            value = serviceHours,
                            onValueChange = { serviceHours = it },
                            label = { Text("ساعات پاسخ‌گویی") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("معرفی و خلاصه سوابق کاری") },
                        placeholder = { Text("توضیح پروژه‌های مشابه، تخصص‌های ویژه و سابقه همکاری با مجتمع‌ها...") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("resume_bio_input")
                    )
                    OutlinedTextField(
                        value = baseFeeNote,
                        onValueChange = { baseFeeNote = it },
                        label = { Text("توضیح تعرفه پایه / ایاب‌وذهاب") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = warrantyPolicy,
                        onValueChange = { warrantyPolicy = it },
                        label = { Text("تعهد گارانتی خدمات پس از تعمیر") },
                        placeholder = { Text("مثلاً ۳ ماه ضمانت تعمیر و ۶ ماه ضمانت قطعات اصلی") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("مدارک و گواهینامه‌های فنی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCertInput,
                            onValueChange = { newCertInput = it },
                            placeholder = { Text("افزودن مدرک یا مجوز...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("resume_cert_input")
                        )
                        Button(
                            onClick = {
                                val trimmed = newCertInput.trim()
                                if (trimmed.isNotBlank() && trimmed !in certs) {
                                    certs.add(trimmed)
                                    newCertInput = ""
                                }
                            },
                            enabled = newCertInput.isNotBlank(),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("resume_add_cert_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "افزودن مدرک", modifier = Modifier.size(18.dp))
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestedCerts.filter { it !in certs }.forEach { preset ->
                            FilterChip(
                                selected = false,
                                onClick = { certs.add(preset) },
                                label = { Text("+ $preset", fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (certs.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            certs.forEach { cert ->
                                FilterChip(
                                    selected = true,
                                    onClick = { certs.remove(cert) },
                                    label = { Text(cert, fontSize = 11.sp) },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "حذف مدرک", modifier = Modifier.size(14.dp)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("انصراف") }
                    Button(
                        onClick = {
                            onSave(
                                TechnicianResumeProfile(
                                    technicianId = technician.id,
                                    buildingId = initialResume?.buildingId.orEmpty(),
                                    yearsOfExperience = (PersianDateUtil.toLatinDigits(yearsText).toIntOrNull() ?: 0).coerceIn(0, 60),
                                    bio = bio.trim(),
                                    certifications = certs.toList(),
                                    serviceHours = serviceHours.trim().ifBlank { "۸ تا ۲۲" },
                                    baseFeeNote = baseFeeNote.trim(),
                                    warrantyPolicy = warrantyPolicy.trim()
                                )
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_technician_resume_button")
                    ) {
                        Text("ذخیره رزومه", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
