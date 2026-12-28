package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.ManagerTab
import com.example.ui.viewmodel.ResidentTab
import com.example.ui.viewmodel.TechnicianTab
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil

private data class GlassNavItem(
    val selected: Boolean,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val label: String,
    val testTag: String,
    val badgeCount: Int = 0,
    val onClick: () -> Unit
)

@Composable
private fun navItemIcon(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    badgeCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val icon = if (selected) selectedIcon else unselectedIcon
    val iconContent = @Composable {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(21.dp)
        )
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = PersianDateUtil.formatInt(badgeCount),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        ) {
            iconContent()
        }
    } else {
        iconContent()
    }
}

/**
 * True Floating Liquid Glass Bottom Dock with an animated sliding refractive glass droplet
 * indicator, top specular arc highlight, caustic lower rim glow, and spring icon lift.
 */
@Composable
fun CompactBottomNavigationBar(
    currentRole: UserRole,
    managerTab: ManagerTab,
    residentTab: ResidentTab,
    technicianTab: TechnicianTab = TechnicianTab.OFFERS,
    pendingPaymentsCount: Int,
    pendingUnitsCount: Int,
    pendingTechnicianOffersCount: Int = 0,
    unreadOrderChatCount: Int = 0,
    onSelectManagerTab: (ManagerTab) -> Unit,
    onSelectResidentTab: (ResidentTab) -> Unit,
    onSelectTechnicianTab: (TechnicianTab) -> Unit = {}
) {
    val glass = LocalGlassColors.current
    val items = when (currentRole) {
        UserRole.MANAGER -> listOf(
            GlassNavItem(
                selected = managerTab == ManagerTab.DASHBOARD,
                selectedIcon = Icons.Filled.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard,
                label = stringResource(R.string.tab_dashboard),
                testTag = "nav_manager_dashboard",
                onClick = { onSelectManagerTab(ManagerTab.DASHBOARD) }
            ),
            GlassNavItem(
                selected = managerTab == ManagerTab.FINANCE,
                selectedIcon = Icons.Filled.Payments,
                unselectedIcon = Icons.Outlined.Payments,
                label = stringResource(R.string.tab_finance),
                testTag = "nav_manager_finance",
                badgeCount = pendingPaymentsCount,
                onClick = { onSelectManagerTab(ManagerTab.FINANCE) }
            ),
            GlassNavItem(
                selected = managerTab == ManagerTab.UNITS,
                selectedIcon = Icons.Filled.People,
                unselectedIcon = Icons.Outlined.People,
                label = stringResource(R.string.tab_units),
                testTag = "nav_manager_units",
                badgeCount = pendingUnitsCount,
                onClick = { onSelectManagerTab(ManagerTab.UNITS) }
            ),
            GlassNavItem(
                selected = managerTab == ManagerTab.TICKETS,
                selectedIcon = Icons.Filled.Handyman,
                unselectedIcon = Icons.Outlined.Handyman,
                label = stringResource(R.string.tab_tickets),
                testTag = "nav_manager_tickets",
                badgeCount = unreadOrderChatCount,
                onClick = { onSelectManagerTab(ManagerTab.TICKETS) }
            ),
            GlassNavItem(
                selected = managerTab == ManagerTab.ANNOUNCEMENTS,
                selectedIcon = Icons.Filled.Campaign,
                unselectedIcon = Icons.Outlined.Campaign,
                label = stringResource(R.string.tab_announcements),
                testTag = "nav_manager_announcements",
                onClick = { onSelectManagerTab(ManagerTab.ANNOUNCEMENTS) }
            )
        )

        UserRole.RESIDENT -> listOf(
            GlassNavItem(
                selected = residentTab == ResidentTab.HOME,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                label = stringResource(R.string.tab_resident_home),
                testTag = "nav_resident_home",
                onClick = { onSelectResidentTab(ResidentTab.HOME) }
            ),
            GlassNavItem(
                selected = residentTab == ResidentTab.MY_PAYMENTS || residentTab == ResidentTab.NEW_PAYMENT,
                selectedIcon = Icons.Filled.Receipt,
                unselectedIcon = Icons.Outlined.Receipt,
                label = stringResource(R.string.tab_payments),
                testTag = "nav_resident_payments",
                onClick = { onSelectResidentTab(ResidentTab.MY_PAYMENTS) }
            ),
            GlassNavItem(
                selected = residentTab == ResidentTab.MY_TICKETS,
                selectedIcon = Icons.Filled.Handyman,
                unselectedIcon = Icons.Outlined.Handyman,
                label = stringResource(R.string.tab_tickets),
                testTag = "nav_resident_tickets",
                badgeCount = unreadOrderChatCount,
                onClick = { onSelectResidentTab(ResidentTab.MY_TICKETS) }
            ),
            GlassNavItem(
                selected = residentTab == ResidentTab.ANNOUNCEMENTS,
                selectedIcon = Icons.Filled.Campaign,
                unselectedIcon = Icons.Outlined.Campaign,
                label = stringResource(R.string.tab_announcements),
                testTag = "nav_resident_announcements",
                onClick = { onSelectResidentTab(ResidentTab.ANNOUNCEMENTS) }
            )
        )

        UserRole.TECHNICIAN -> listOf(
            GlassNavItem(
                selected = technicianTab == TechnicianTab.OFFERS,
                selectedIcon = Icons.Filled.NotificationsActive,
                unselectedIcon = Icons.Outlined.NotificationsActive,
                label = stringResource(R.string.tab_tech_offers),
                testTag = "nav_tech_offers",
                badgeCount = pendingTechnicianOffersCount,
                onClick = { onSelectTechnicianTab(TechnicianTab.OFFERS) }
            ),
            GlassNavItem(
                selected = technicianTab == TechnicianTab.ACTIVE_JOBS,
                selectedIcon = Icons.Filled.Build,
                unselectedIcon = Icons.Outlined.Build,
                label = stringResource(R.string.tab_tech_jobs),
                testTag = "nav_tech_jobs",
                badgeCount = unreadOrderChatCount,
                onClick = { onSelectTechnicianTab(TechnicianTab.ACTIVE_JOBS) }
            ),
            GlassNavItem(
                selected = technicianTab == TechnicianTab.PROMOTIONS,
                selectedIcon = Icons.Filled.LocalOffer,
                unselectedIcon = Icons.Outlined.LocalOffer,
                label = stringResource(R.string.tab_tech_promotions),
                testTag = "nav_tech_promotions",
                onClick = { onSelectTechnicianTab(TechnicianTab.PROMOTIONS) }
            ),
            GlassNavItem(
                selected = technicianTab == TechnicianTab.PROFILE,
                selectedIcon = Icons.Filled.Engineering,
                unselectedIcon = Icons.Outlined.Engineering,
                label = stringResource(R.string.tab_tech_profile),
                testTag = "nav_tech_profile",
                onClick = { onSelectTechnicianTab(TechnicianTab.PROFILE) }
            )
        )
    }

    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val dockShape = RoundedCornerShape(34.dp)
    val lensShape = RoundedCornerShape(26.dp)
    val primaryColor = MaterialTheme.colorScheme.primary

    // Detached Floating Dock container hovering above the system gesture bar
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp, top = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .height(68.dp)
                .liquidGlassSurface(
                    shape = dockShape,
                    tier = GlassTier.FLOATING,
                    elevation = 20.dp,
                    borderWidth = 1.25.dp
                )
                .padding(6.dp)
                .testTag("floating_liquid_glass_dock")
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
            ) {
                val tabCount = items.size.coerceAtLeast(1)
                val slotWidth = maxWidth / tabCount
                val lensOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "floating_dock_lens_offset"
                )

                // Sliding Liquid Glass Lens Droplet behind the selected tab
                Box(
                    modifier = Modifier
                        .offset(x = lensOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = lensShape,
                            ambientColor = primaryColor.copy(alpha = if (glass.isDark) 0.38f else 0.22f),
                            spotColor = primaryColor.copy(alpha = if (glass.isDark) 0.45f else 0.28f),
                            clip = false
                        )
                        .clip(lensShape)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    glass.activePillTopSheen,
                                    glass.activePillBg,
                                    primaryColor.copy(alpha = if (glass.isDark) 0.22f else 0.12f)
                                )
                            ),
                            shape = lensShape
                        )
                        .drawBehind {
                            // Refracted upper lens meniscus highlight
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        glass.rimHighlight.copy(alpha = if (glass.isDark) 0.85f else 0.95f),
                                        Color.Transparent
                                    )
                                ),
                                start = Offset(size.width * 0.18f, 1.5.dp.toPx()),
                                end = Offset(size.width * 0.82f, 1.5.dp.toPx()),
                                strokeWidth = 1.4.dp.toPx()
                            )
                            // Soft radiant pool under active icon
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = if (glass.isDark) 0.34f else 0.16f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                                    radius = size.minDimension * 0.72f
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.45f),
                                radius = size.minDimension * 0.72f
                            )
                        }
                        .border(
                            width = 1.1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    glass.rimHighlight,
                                    glass.activePillBorder,
                                    primaryColor.copy(alpha = if (glass.isDark) 0.40f else 0.24f)
                                )
                            ),
                            shape = lensShape
                        )
                )

                // Foreground interactive tab slots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val activeTint by animateColorAsState(
                            targetValue = if (item.selected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "glass_nav_pill_tint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (item.selected) 1.13f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = 0.58f,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "glass_nav_icon_scale"
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .pressScaleFeedback(
                                    interactionSource = interactionSource,
                                    pressedScale = 0.91f
                                )
                                .clip(lensShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true, color = primaryColor),
                                    onClick = item.onClick
                                )
                                .padding(horizontal = 2.dp, vertical = 4.dp)
                                .testTag(item.testTag)
                        ) {
                            navItemIcon(
                                selected = item.selected,
                                selectedIcon = item.selectedIcon,
                                unselectedIcon = item.unselectedIcon,
                                contentDescription = item.label,
                                tint = activeTint,
                                badgeCount = item.badgeCount,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = activeTint,
                                fontWeight = if (item.selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdaptiveNavigationRail(
    currentRole: UserRole,
    managerTab: ManagerTab,
    residentTab: ResidentTab,
    technicianTab: TechnicianTab = TechnicianTab.OFFERS,
    pendingPaymentsCount: Int,
    pendingUnitsCount: Int,
    pendingTechnicianOffersCount: Int = 0,
    unreadOrderChatCount: Int = 0,
    onSelectManagerTab: (ManagerTab) -> Unit,
    onSelectResidentTab: (ResidentTab) -> Unit,
    onSelectTechnicianTab: (TechnicianTab) -> Unit = {},
    isDarkTheme: Boolean = false,
    onToggleDarkTheme: (() -> Unit)? = null
) {
    val glass = LocalGlassColors.current
    val railItemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = glass.activePillBg,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    val shortRoleTitle = when (currentRole) {
        UserRole.MANAGER -> "مدیر"
        UserRole.RESIDENT -> "ساکن"
        UserRole.TECHNICIAN -> "فنی"
    }

    Box(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            modifier = Modifier
                .width(86.dp)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(32.dp),
                    tier = GlassTier.FLOATING,
                    elevation = 16.dp,
                    borderWidth = 1.25.dp
                ),
            header = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                tier = GlassTier.SUBTLE,
                                accentTint = MaterialTheme.colorScheme.primary
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("rail_role_badge")
                    ) {
                        PHomeBrandIcon(
                            size = 26.dp,
                            shape = RoundedCornerShape(8.dp),
                            contentDescription = shortRoleTitle,
                            borderWidth = 0.8.dp,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = shortRoleTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        ) {
            Spacer(modifier = Modifier.weight(0.15f))
            when (currentRole) {
                UserRole.MANAGER -> {
                    val dashboardSelected = managerTab == ManagerTab.DASHBOARD
                    NavigationRailItem(
                        selected = dashboardSelected,
                        onClick = { onSelectManagerTab(ManagerTab.DASHBOARD) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = dashboardSelected,
                                selectedIcon = Icons.Filled.Dashboard,
                                unselectedIcon = Icons.Outlined.Dashboard,
                                contentDescription = stringResource(R.string.tab_dashboard),
                                tint = if (dashboardSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.tab_dashboard), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_manager_dashboard")
                    )
                    val financeSelected = managerTab == ManagerTab.FINANCE
                    NavigationRailItem(
                        selected = financeSelected,
                        onClick = { onSelectManagerTab(ManagerTab.FINANCE) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = financeSelected,
                                selectedIcon = Icons.Filled.Payments,
                                unselectedIcon = Icons.Outlined.Payments,
                                contentDescription = stringResource(R.string.tab_finance),
                                tint = if (financeSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                badgeCount = pendingPaymentsCount
                            )
                        },
                        label = { Text(stringResource(R.string.tab_finance), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_manager_finance")
                    )
                    val unitsSelected = managerTab == ManagerTab.UNITS
                    NavigationRailItem(
                        selected = unitsSelected,
                        onClick = { onSelectManagerTab(ManagerTab.UNITS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = unitsSelected,
                                selectedIcon = Icons.Filled.People,
                                unselectedIcon = Icons.Outlined.People,
                                contentDescription = stringResource(R.string.tab_units),
                                tint = if (unitsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                badgeCount = pendingUnitsCount
                            )
                        },
                        label = { Text(stringResource(R.string.tab_units), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_manager_units")
                    )
                    val ticketsSelected = managerTab == ManagerTab.TICKETS
                    NavigationRailItem(
                        selected = ticketsSelected,
                        onClick = { onSelectManagerTab(ManagerTab.TICKETS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = ticketsSelected,
                                selectedIcon = Icons.Filled.Handyman,
                                unselectedIcon = Icons.Outlined.Handyman,
                                contentDescription = stringResource(R.string.tab_tickets),
                                tint = if (ticketsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                badgeCount = unreadOrderChatCount
                            )
                        },
                        label = { Text(stringResource(R.string.tab_tickets), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_manager_tickets")
                    )
                    val announcementsSelected = managerTab == ManagerTab.ANNOUNCEMENTS
                    NavigationRailItem(
                        selected = announcementsSelected,
                        onClick = { onSelectManagerTab(ManagerTab.ANNOUNCEMENTS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = announcementsSelected,
                                selectedIcon = Icons.Filled.Campaign,
                                unselectedIcon = Icons.Outlined.Campaign,
                                contentDescription = stringResource(R.string.tab_announcements),
                                tint = if (announcementsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.tab_announcements), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_manager_announcements")
                    )
                }

                UserRole.RESIDENT -> {
                    val homeSelected = residentTab == ResidentTab.HOME
                    NavigationRailItem(
                        selected = homeSelected,
                        onClick = { onSelectResidentTab(ResidentTab.HOME) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = homeSelected,
                                selectedIcon = Icons.Filled.Home,
                                unselectedIcon = Icons.Outlined.Home,
                                contentDescription = stringResource(R.string.tab_resident_home),
                                tint = if (homeSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.tab_resident_home), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_resident_home")
                    )
                    val paymentsSelected = residentTab == ResidentTab.MY_PAYMENTS || residentTab == ResidentTab.NEW_PAYMENT
                    NavigationRailItem(
                        selected = paymentsSelected,
                        onClick = { onSelectResidentTab(ResidentTab.MY_PAYMENTS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = paymentsSelected,
                                selectedIcon = Icons.Filled.Receipt,
                                unselectedIcon = Icons.Outlined.Receipt,
                                contentDescription = stringResource(R.string.tab_payments),
                                tint = if (paymentsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.tab_payments), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_resident_payments")
                    )
                    val ticketsSelected = residentTab == ResidentTab.MY_TICKETS
                    NavigationRailItem(
                        selected = ticketsSelected,
                        onClick = { onSelectResidentTab(ResidentTab.MY_TICKETS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = ticketsSelected,
                                selectedIcon = Icons.Filled.Handyman,
                                unselectedIcon = Icons.Outlined.Handyman,
                                contentDescription = stringResource(R.string.tab_tickets),
                                tint = if (ticketsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                badgeCount = unreadOrderChatCount
                            )
                        },
                        label = { Text(stringResource(R.string.tab_tickets), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_resident_tickets")
                    )
                    val announcementsSelected = residentTab == ResidentTab.ANNOUNCEMENTS
                    NavigationRailItem(
                        selected = announcementsSelected,
                        onClick = { onSelectResidentTab(ResidentTab.ANNOUNCEMENTS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = announcementsSelected,
                                selectedIcon = Icons.Filled.Campaign,
                                unselectedIcon = Icons.Outlined.Campaign,
                                contentDescription = stringResource(R.string.tab_announcements),
                                tint = if (announcementsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.tab_announcements), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_resident_announcements")
                    )
                }

                UserRole.TECHNICIAN -> {
                    val offersSelected = technicianTab == TechnicianTab.OFFERS
                    NavigationRailItem(
                        selected = offersSelected,
                        onClick = { onSelectTechnicianTab(TechnicianTab.OFFERS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = offersSelected,
                                selectedIcon = Icons.Filled.NotificationsActive,
                                unselectedIcon = Icons.Outlined.NotificationsActive,
                                contentDescription = stringResource(R.string.tab_tech_offers),
                                tint = if (offersSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                badgeCount = pendingTechnicianOffersCount
                            )
                        },
                        label = { Text(stringResource(R.string.tab_tech_offers), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_tech_offers")
                    )
                    val jobsSelected = technicianTab == TechnicianTab.ACTIVE_JOBS
                    NavigationRailItem(
                        selected = jobsSelected,
                        onClick = { onSelectTechnicianTab(TechnicianTab.ACTIVE_JOBS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = jobsSelected,
                                selectedIcon = Icons.Filled.Build,
                                unselectedIcon = Icons.Outlined.Build,
                                contentDescription = stringResource(R.string.tab_tech_jobs),
                                tint = if (jobsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                badgeCount = unreadOrderChatCount
                            )
                        },
                        label = { Text(stringResource(R.string.tab_tech_jobs), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_tech_jobs")
                    )
                    val promosSelected = technicianTab == TechnicianTab.PROMOTIONS
                    NavigationRailItem(
                        selected = promosSelected,
                        onClick = { onSelectTechnicianTab(TechnicianTab.PROMOTIONS) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = promosSelected,
                                selectedIcon = Icons.Filled.LocalOffer,
                                unselectedIcon = Icons.Outlined.LocalOffer,
                                contentDescription = stringResource(R.string.tab_tech_promotions),
                                tint = if (promosSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.tab_tech_promotions), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_tech_promotions")
                    )
                    val profileSelected = technicianTab == TechnicianTab.PROFILE
                    NavigationRailItem(
                        selected = profileSelected,
                        onClick = { onSelectTechnicianTab(TechnicianTab.PROFILE) },
                        colors = railItemColors,
                        icon = {
                            navItemIcon(
                                selected = profileSelected,
                                selectedIcon = Icons.Filled.Engineering,
                                unselectedIcon = Icons.Outlined.Engineering,
                                contentDescription = stringResource(R.string.tab_tech_profile),
                                tint = if (profileSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.tab_tech_profile), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("nav_tech_profile")
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (onToggleDarkTheme != null) {
                val railThemeInteractionSource = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onToggleDarkTheme,
                    interactionSource = railThemeInteractionSource,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .size(48.dp)
                        .pressScaleFeedback(interactionSource = railThemeInteractionSource, pressedScale = 0.89f)
                        .testTag("rail_theme_toggle_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlassSurface(shape = CircleShape, tier = GlassTier.SUBTLE),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = stringResource(R.string.toggle_theme_action),
                            tint = if (isDarkTheme) StatusWarning else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
