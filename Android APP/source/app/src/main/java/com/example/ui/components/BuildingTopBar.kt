package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil

@Composable
fun BuildingTopBar(
    buildingName: String,
    currentRole: UserRole,
    isManagerOnline: Boolean,
    isCloudConnected: Boolean = false,
    pendingPaymentsCount: Int,
    pendingUnitsCount: Int = 0,
    activeVisitorsCount: Int = 0,
    isDarkTheme: Boolean = false,
    onToggleDarkTheme: () -> Unit = {},
    allowRoleSwitch: Boolean = BuildConfig.DEBUG,
    onRoleSwitchClick: () -> Unit = {},
    onSelectRole: ((UserRole) -> Unit)? = null,
    onServerStatusClick: () -> Unit,
    onQrActionClick: () -> Unit,
    onPendingUnitsClick: () -> Unit = {},
    onVisitorLogClick: () -> Unit = {},
    onPresenceMapClick: () -> Unit = {},
    livePresenceCount: Int = 0,
    onSecuritySettingsClick: () -> Unit,
    onBuildingSettingsClick: () -> Unit,
    onAiAssistantClick: () -> Unit = {},
    notificationCount: Int = 0,
    unreadNotificationCount: Int = notificationCount,
    hasHighPriorityNotifications: Boolean = false,
    onNotificationCenterClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    val glass = LocalGlassColors.current

    val roleLabel = when (currentRole) {
        UserRole.MANAGER -> "مدیر ساختمان"
        UserRole.RESIDENT -> "ساکن واحد"
        UserRole.TECHNICIAN -> "تعمیرکار متخصص"
    }
    val roleAccent = when (currentRole) {
        UserRole.MANAGER -> MaterialTheme.colorScheme.primary
        UserRole.RESIDENT -> MaterialTheme.colorScheme.secondary
        UserRole.TECHNICIAN -> MaterialTheme.colorScheme.tertiary
    }
    val rolePillContainer = when (currentRole) {
        UserRole.MANAGER -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        UserRole.RESIDENT -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
        UserRole.TECHNICIAN -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
    }
    val rolePillContent = when (currentRole) {
        UserRole.MANAGER -> MaterialTheme.colorScheme.onPrimaryContainer
        UserRole.RESIDENT -> MaterialTheme.colorScheme.onSecondaryContainer
        UserRole.TECHNICIAN -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val statusText = when {
        isManagerOnline && isCloudConnected -> "آنلاین ابری"
        isManagerOnline -> "آنلاین محلی"
        else -> "آفلاین"
    }

    // Floating translucent Liquid Glass header capsule
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(30.dp),
                    tier = GlassTier.FLOATING,
                    elevation = 16.dp,
                    borderWidth = 1.25.dp
                )
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Building Identity & Compact Live Status Trigger (>= 48dp height touch target)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .pressScaleClickable(
                        pressedScale = 0.96f,
                        onClick = onServerStatusClick
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("server_status_pill")
            ) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PHomeBrandIcon(
                        size = 38.dp,
                        shape = RoundedCornerShape(12.dp),
                        contentDescription = "P-Home",
                        borderWidth = 1.dp,
                        borderColor = roleAccent.copy(alpha = 0.40f)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildingName.ifBlank { "مدیریت ساختمان" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = rolePillContainer,
                            modifier = Modifier.testTag("topbar_role_pill")
                        ) {
                            Text(
                                text = roleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = rolePillContent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isManagerOnline) StatusSuccess else StatusError)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isManagerOnline) MaterialTheme.colorScheme.primary else StatusError,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Frosted Circular Action Controls (48dp touch targets)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (onNotificationCenterClick != null && (currentRole == UserRole.MANAGER || currentRole == UserRole.RESIDENT)) {
                    val hasUnread = unreadNotificationCount > 0
                    val bellAccent = when {
                        hasUnread && hasHighPriorityNotifications -> StatusError
                        hasUnread -> StatusWarning
                        else -> null
                    }
                    val bellTint = when {
                        hasUnread && hasHighPriorityNotifications -> StatusError
                        hasUnread -> StatusWarning
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val badgeLabel = if (unreadNotificationCount > 99) "۹۹+" else PersianDateUtil.formatInt(unreadNotificationCount)
                    val a11yDescription = when {
                        hasUnread && hasHighPriorityNotifications -> "مرکز اعلان‌ها ($badgeLabel خوانده‌نشده، دارای هشدار فوری)"
                        hasUnread -> "مرکز اعلان‌ها ($badgeLabel خوانده‌نشده)"
                        notificationCount > 0 -> "مرکز اعلان‌ها (همه موارد بررسی شده)"
                        else -> "مرکز اعلان‌ها"
                    }
                    val bellInteractionSource = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onNotificationCenterClick,
                        interactionSource = bellInteractionSource,
                        modifier = Modifier
                            .size(48.dp)
                            .pressScaleFeedback(interactionSource = bellInteractionSource, pressedScale = 0.89f)
                            .testTag("topbar_notification_center_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .liquidGlassSurface(
                                    shape = CircleShape,
                                    tier = GlassTier.SUBTLE,
                                    accentTint = bellAccent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasUnread) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = if (hasHighPriorityNotifications) StatusError else MaterialTheme.colorScheme.primary,
                                            contentColor = if (hasHighPriorityNotifications) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = a11yDescription,
                                        tint = bellTint,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = a11yDescription,
                                    tint = bellTint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                if (currentRole == UserRole.MANAGER && pendingUnitsCount > 0 && onNotificationCenterClick == null) {
                    val pendingInteractionSource = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onPendingUnitsClick,
                        interactionSource = pendingInteractionSource,
                        modifier = Modifier
                            .size(48.dp)
                            .pressScaleFeedback(interactionSource = pendingInteractionSource, pressedScale = 0.89f)
                            .testTag("topbar_pending_units_notification")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .liquidGlassSurface(
                                    shape = CircleShape,
                                    tier = GlassTier.SUBTLE,
                                    accentTint = StatusWarning
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = StatusError,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ) {
                                        Text(
                                            text = PersianDateUtil.formatInt(pendingUnitsCount),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Apartment,
                                    contentDescription = "کارتابل تأیید واحدها (${PersianDateUtil.formatInt(pendingUnitsCount)} در انتظار)",
                                    tint = StatusWarning,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                val mapInteractionSource = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onPresenceMapClick,
                    interactionSource = mapInteractionSource,
                    modifier = Modifier
                        .size(48.dp)
                        .pressScaleFeedback(interactionSource = mapInteractionSource, pressedScale = 0.89f)
                        .testTag("topbar_presence_map_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlassSurface(
                                shape = CircleShape,
                                tier = GlassTier.SUBTLE,
                                accentTint = MaterialTheme.colorScheme.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (livePresenceCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = PersianDateUtil.formatInt(livePresenceCount),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = "نقشه حضور نفرات و تعمیرکاران",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = "نقشه حضور نفرات و تعمیرکاران",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                val aiInteractionSource = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onAiAssistantClick,
                    interactionSource = aiInteractionSource,
                    modifier = Modifier
                        .size(48.dp)
                        .pressScaleFeedback(interactionSource = aiInteractionSource, pressedScale = 0.89f)
                        .testTag("topbar_ai_assistant_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlassSurface(
                                shape = CircleShape,
                                tier = GlassTier.SUBTLE,
                                accentTint = MaterialTheme.colorScheme.secondary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "دستیار هوشمند P-Home",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Box {
                    val menuInteractionSource = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = { overflowExpanded = true },
                        interactionSource = menuInteractionSource,
                        modifier = Modifier
                            .size(48.dp)
                            .pressScaleFeedback(interactionSource = menuInteractionSource, pressedScale = 0.89f)
                            .testTag("topbar_overflow_menu_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .liquidGlassSurface(
                                    shape = CircleShape,
                                    tier = GlassTier.SUBTLE
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (activeVisitorsCount > 0 || pendingPaymentsCount > 0 || (currentRole == UserRole.MANAGER && pendingUnitsCount > 0)) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = StatusWarning,
                                            contentColor = OnStatusWarningContainer
                                        )
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "منوی بیشتر و تنظیمات",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "منوی بیشتر و تنظیمات",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                        shape = RoundedCornerShape(22.dp),
                        containerColor = glass.denseFillTop,
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                brush = glassSpecularBorderBrush(glass = glass),
                                shape = RoundedCornerShape(22.dp)
                            )
                            .testTag("topbar_overflow_dropdown")
                    ) {
                        DropdownMenuItem(
                            text = { Text("وضعیت شبکه و همگام‌سازی ($statusText)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isManagerOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = if (isManagerOnline) StatusSuccess else StatusError
                                )
                            },
                            onClick = {
                                overflowExpanded = false
                                onServerStatusClick()
                            },
                            modifier = Modifier.testTag("menu_server_status")
                        )

                        if (currentRole == UserRole.MANAGER) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (pendingUnitsCount > 0) "کارتابل تأیید واحدها (${PersianDateUtil.formatInt(pendingUnitsCount)} در انتظار)"
                                        else "مدیریت و کارتابل واحدها",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (pendingUnitsCount > 0) Icons.Default.NotificationsActive else Icons.Default.Apartment,
                                        contentDescription = null,
                                        tint = if (pendingUnitsCount > 0) StatusWarning else MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onPendingUnitsClick()
                                },
                                modifier = Modifier.testTag("menu_pending_units_cartable")
                            )
                        }

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (currentRole == UserRole.MANAGER) "تولید کد QR دعوت ساکنین"
                                    else "اسکن کد دعوت / QR",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onQrActionClick()
                            },
                            modifier = Modifier.testTag("qr_action_button")
                        )

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (activeVisitorsCount > 0) "تردد مراجعین (${PersianDateUtil.formatInt(activeVisitorsCount)} داخل)"
                                    else "تردد مراجعین و کش ساکنان",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onVisitorLogClick()
                            },
                            modifier = Modifier.testTag("topbar_visitor_log_button")
                        )

                        if (currentRole == UserRole.MANAGER) {
                            DropdownMenuItem(
                                text = { Text("مشخصات و قواعد ساختمان", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = {
                                    overflowExpanded = false
                                    onBuildingSettingsClick()
                                },
                                modifier = Modifier.testTag("topbar_building_settings_button")
                            )
                        }

                        DropdownMenuItem(
                            text = { Text("تنظیمات امنیتی و رمز عبور", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(Icons.Default.Security, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onSecuritySettingsClick()
                            },
                            modifier = Modifier.testTag("security_settings_button")
                        )

                        DropdownMenuItem(
                            text = { Text(if (isDarkTheme) "تغییر به تم روشن شیشه‌ای" else "تغییر به تم تاریک شیشه‌ای", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) StatusWarning else MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                overflowExpanded = false
                                onToggleDarkTheme()
                            },
                            modifier = Modifier.testTag("theme_toggle_button")
                        )

                        if (allowRoleSwitch) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            if (onSelectRole != null) {
                                DropdownMenuItem(
                                    text = { Text("تغییر نقش: مدیر ساختمان", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    onClick = {
                                        overflowExpanded = false
                                        onSelectRole(UserRole.MANAGER)
                                    },
                                    modifier = Modifier.testTag("role_menu_manager")
                                )
                                DropdownMenuItem(
                                    text = { Text("تغییر نقش: ساکن واحد", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    onClick = {
                                        overflowExpanded = false
                                        onSelectRole(UserRole.RESIDENT)
                                    },
                                    modifier = Modifier.testTag("role_menu_resident")
                                )
                                DropdownMenuItem(
                                    text = { Text("تغییر نقش: تعمیرکار متخصص", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Default.Engineering, contentDescription = null) },
                                    onClick = {
                                        overflowExpanded = false
                                        onSelectRole(UserRole.TECHNICIAN)
                                    },
                                    modifier = Modifier.testTag("role_menu_technician")
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("تغییر نقش ($roleLabel)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    onClick = {
                                        overflowExpanded = false
                                        onRoleSwitchClick()
                                    },
                                    modifier = Modifier.testTag("role_switch_button")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
