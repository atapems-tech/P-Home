package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.BuildingEntity
import com.example.data.sync.StoreAndForwardRelay
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.viewmodel.ManagerQrState
import com.example.util.QrShareHelper
import com.example.util.rememberQrBitmap

@Composable
fun QrInvitationGeneratorDialog(
    building: BuildingEntity?,
    qrState: ManagerQrState,
    onRegenerateQr: (validDays: Int) -> Unit,
    onCopyFeedback: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val relay = remember { StoreAndForwardRelay() }
    val now = System.currentTimeMillis()
    val expiresAt = qrState.expiresAt
    val isExpired = expiresAt == 0L || now > expiresAt

    val bldName = building?.name?.takeIf { it.isNotBlank() } ?: qrState.buildingName.ifBlank { "ساختمان" }
    val bldId = building?.id?.takeIf { it.isNotBlank() } ?: qrState.buildingId
    val parsed = remember(qrState.payload) { relay.parseInvitationQr(qrState.payload) }
    val qrContentForBitmap = qrState.webInviteLink.ifBlank { qrState.payload }
    val inviteCode = qrState.inviteCode.ifBlank { parsed.inviteCode }
    val webLink = qrState.webInviteLink.ifBlank { parsed.webInviteLink }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = "دعوت ساکنان به $bldName", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "ساکنان جدید با اسکن کد QR یا باز کردن لینک/کد دعوت اختصاصی زیر می‌توانند مستقیم به همین ساختمان بپیوندند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                InviteValidityChipsRow(
                    selectedDays = qrState.validDays,
                    onSelectDays = { days -> onRegenerateQr(days) }
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SpecKeyVal("شناسه یکتای ساختمان:", bldId, MaterialTheme.colorScheme.primary)
                        SpecKeyVal("نام مجتمع:", bldName)
                        SpecKeyVal("مدت اعتبار:", "${qrState.validDays} روز (${qrState.validDays * 24} ساعت)")
                        if (expiresAt > 0) {
                            SpecKeyVal("تاریخ انقضا:", relay.formatPersianTimestamp(expiresAt))
                        }
                    }
                }

                QrValidityStatusBanner(
                    isValid = !isExpired,
                    title = if (!isExpired) "وضعیت: فعال و قابل استفاده" else "وضعیت: منقضی شده",
                    subtitle = if (!isExpired) parsed.remainingTimeFormatted() else "برای صدور لینک و کد جدید، دکمه بازتولید را بزنید."
                )

                // Crisp pure-white quiet zone so camera scanners decode reliably in light/dark themes
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .size(200.dp)
                        .border(2.dp, if (isExpired) StatusError else MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val qrBitmap = rememberQrBitmap(content = qrContentForBitmap, sizePx = 512, isExpired = isExpired)
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "کد QR دعوت اختصاصی ساختمان",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .testTag("qr_invite_bitmap_image")
                            )
                        } else {
                            Text(
                                text = "در حال تولید QR...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (inviteCode.isNotBlank()) {
                    InviteCopyableFieldCard(
                        title = "کد دعوت یکتا (برای ورود سریع ساکن)",
                        value = inviteCode,
                        icon = Icons.Default.VpnKey,
                        copyButtonTag = "btn_copy_invite_code",
                        valueTag = "text_invite_code_value",
                        monospace = true,
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(inviteCode))
                            onCopyFeedback("کد دعوت «$inviteCode» کپی شد.")
                        }
                    )
                }

                if (webLink.isNotBlank()) {
                    InviteCopyableFieldCard(
                        title = "لینک دعوت اختصاصی این ساختمان",
                        value = webLink,
                        icon = Icons.Default.Link,
                        copyButtonTag = "btn_copy_invite_link",
                        valueTag = "text_invite_link_value",
                        monospace = false,
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(webLink))
                            onCopyFeedback("لینک دعوت اختصاصی ساختمان کپی شد.")
                        }
                    )
                }

                Button(
                    onClick = { onRegenerateQr(qrState.validDays) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("regenerate_qr_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isExpired) "بازتولید لینک و کد دعوت جدید" else "تولید کد و لینک یکتای جدید",
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { QrShareHelper.shareQrCodeImage(context, bldName, bldId, qrState) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_share_qr_image"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تصویر QR")
                    }
                    Button(
                        onClick = { QrShareHelper.shareInviteText(context, bldName, bldId, qrState) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_share_invite_link"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("اشتراک لینک")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("بستن")
            }
        }
    )
}

@Composable
internal fun InviteValidityChipsRow(
    selectedDays: Int,
    onSelectDays: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        listOf(1 to "۲۴ ساعت", 3 to "۳ روز", 7 to "۷ روز").forEach { (days, label) ->
            FilterChip(
                selected = selectedDays == days,
                onClick = { onSelectDays(days) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("chip_validity_${days}d")
            )
        }
    }
}

@Composable
internal fun InviteCopyableFieldCard(
    title: String,
    value: String,
    icon: ImageVector,
    copyButtonTag: String,
    valueTag: String,
    monospace: Boolean,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag(valueTag)
                    )
                }
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(copyButtonTag)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "کپی", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
internal fun SpecKeyVal(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
internal fun QrValidityStatusBanner(isValid: Boolean, title: String, subtitle: String) {
    QrInlineBanner(
        containerColor = if (isValid) StatusSuccessContainer.copy(alpha = 0.65f) else StatusErrorContainer.copy(alpha = 0.65f),
        borderColor = (if (isValid) StatusSuccess else StatusError).copy(alpha = 0.4f),
        tint = if (isValid) OnStatusSuccessContainer else OnStatusErrorContainer,
        icon = if (isValid) Icons.Default.Timer else Icons.Default.ReportProblem,
        title = title,
        subtitle = subtitle
    )
}

@Composable
internal fun QrInlineBanner(
    containerColor: Color,
    borderColor: Color,
    tint: Color,
    icon: ImageVector,
    title: String,
    subtitle: String?
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = tint)
                if (!subtitle.isNullOrBlank()) {
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
