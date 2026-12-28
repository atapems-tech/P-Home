package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BuildingEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.security.BiometricAuthManager
import com.example.ui.components.AuthErrorBanner
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassAmbientBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassSegmentedBar
import com.example.ui.components.LiquidGlassTabItem
import com.example.ui.components.LocalOfflineLoginCard
import com.example.ui.components.PHomeBrandIcon
import com.example.ui.components.ResidentQrInvitePromptCard
import com.example.ui.components.TechnicianLoginSelectorCard
import com.example.ui.components.TechnicianRegistrationDialog
import com.example.ui.components.liquidCardEntrance
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidGlassTextFieldColors
import com.example.ui.components.liquidTabTransitionSpec
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.LocalUiAppearance
import com.example.ui.viewmodel.UserRole

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    building: BuildingEntity?,
    units: List<UnitEntity>,
    isSigningIn: Boolean,
    isBuildingSetupCompleted: Boolean = true,
    selectedUnitIdInitial: String = "",
    technicians: List<TechnicianEntity> = emptyList(),
    selectedTechnicianId: String = "",
    authErrorMessage: String? = null,
    onDismissAuthError: () -> Unit = {},
    onSelectTechnician: (String) -> Unit = {},
    onRegisterTechnician: (
        existingId: String?,
        fullName: String,
        phoneNumber: String,
        companyName: String,
        specialties: List<String>,
        isOnline: Boolean
    ) -> Unit = { _, _, _, _, _, _ -> },
    onLoginWithGoogle: (role: UserRole, unitId: String) -> Unit,
    onLoginLocally: (role: UserRole, unitId: String, password: String) -> Unit = { _, _, _ -> },
    onBiometricLocalLogin: (role: UserRole, unitId: String) -> Unit = { _, _ -> },
    onResidentFirstLoginQrClick: () -> Unit
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val isBiometricAvailable = remember(context) { BiometricAuthManager.isBiometricAvailable(context) }
    val roleTabs = remember {
        listOf(
            LiquidGlassTabItem("مدیر", "tab_login_manager", icon = Icons.Default.AdminPanelSettings),
            LiquidGlassTabItem("ساکن", "tab_login_resident", icon = Icons.Default.Person),
            LiquidGlassTabItem("تعمیرکار", "tab_login_technician", icon = Icons.Default.Engineering)
        )
    }
    var selectedRole by remember { mutableStateOf(UserRole.MANAGER) }
    var selectedUnitId by remember(units, selectedUnitIdInitial) {
        mutableStateOf(
            selectedUnitIdInitial.ifBlank {
                units.firstOrNull { it.unitNumber == 1 }?.id ?: units.firstOrNull()?.id ?: ""
            }
        )
    }
    var unitDropdownExpanded by remember { mutableStateOf(false) }
    var showTechnicianRegisterDialog by remember { mutableStateOf(false) }

    val currentUnit = units.find { it.id == selectedUnitId }

    LiquidGlassAmbientBackground(
        modifier = Modifier
            .fillMaxSize()
            .testTag("login_screen_container")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Liquid Glass Logo Pedestal
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .liquidCardEntrance(index = 0)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(28.dp),
                            tier = GlassTier.FLOATING,
                            accentTint = MaterialTheme.colorScheme.primary,
                            elevation = 14.dp,
                            borderWidth = 1.4.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PHomeBrandIcon(
                        size = 76.dp,
                        shape = RoundedCornerShape(22.dp),
                        contentDescription = stringResource(R.string.app_name)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                building?.let { bld ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                tier = GlassTier.SUBTLE,
                                accentTint = MaterialTheme.colorScheme.primary,
                                elevation = 4.dp
                            )
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = bld.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Main Frosted Liquid Glass Authentication Card
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidCardEntrance(index = 1)
                        .testTag("login_card"),
                    shape = RoundedCornerShape(28.dp),
                    tier = GlassTier.DENSE,
                    elevation = 16.dp,
                    borderWidth = 1.2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auth_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.auth_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                        )

                        val roleIndex = when (selectedRole) {
                            UserRole.MANAGER -> 0
                            UserRole.RESIDENT -> 1
                            UserRole.TECHNICIAN -> 2
                        }
                        LiquidGlassSegmentedBar(
                            items = roleTabs,
                            selectedIndex = roleIndex,
                            onSelect = { idx ->
                                selectedRole = when (idx) {
                                    0 -> UserRole.MANAGER
                                    1 -> UserRole.RESIDENT
                                    else -> UserRole.TECHNICIAN
                                }
                            },
                            labelFontSize = 11.5.sp
                        )

                    Spacer(modifier = Modifier.height(18.dp))

                    AnimatedContent(
                        targetState = roleIndex,
                        transitionSpec = { liquidTabTransitionSpec(isRtl, animationsEnabled) },
                        label = "login_role_panel_transition"
                    ) { activeRoleIdx ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                    if (activeRoleIdx == 0 && !isBuildingSetupCompleted) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).testTag("login_initial_setup_notice")
                        ) {
                            Text(
                                text = "پس از ورود اولیه مدیر، فرم ثبت اطلاعات ساختمان (واحدها، موقعیت و فرمول شارژ) نمایش داده می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (activeRoleIdx == 1) {
                        ResidentQrInvitePromptCard(
                            enabled = !isSigningIn,
                            onClick = onResidentFirstLoginQrClick
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "انتخاب واحد مسکونی",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )

                        if (units.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth().testTag("empty_units_resident_hint")
                            ) {
                                Text(
                                    text = "هنوز واحدی در سیستم ثبت نشده است؛ برای عضویت در ساختمان از دکمه کد یا لینک دعوت QR استفاده کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            ExposedDropdownMenuBox(
                                expanded = unitDropdownExpanded,
                                onExpandedChange = { unitDropdownExpanded = !unitDropdownExpanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = if (currentUnit != null) "واحد ${currentUnit.unitNumber} - ${currentUnit.residentName}" else "انتخاب واحد",
                                    onValueChange = {},
                                    readOnly = true,
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitDropdownExpanded) },
                                    leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = liquidGlassTextFieldColors(),
                                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("unit_select_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = unitDropdownExpanded,
                                    onDismissRequest = { unitDropdownExpanded = false }
                                ) {
                                    units.forEach { unit ->
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "واحد ${unit.unitNumber} - ${unit.residentName}",
                                                        fontWeight = if (unit.id == selectedUnitId) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                    if (unit.id == selectedUnitId) {
                                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            },
                                            onClick = {
                                                selectedUnitId = unit.id
                                                unitDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                    } else if (activeRoleIdx == 2) {
                        TechnicianLoginSelectorCard(
                            technicians = technicians,
                            selectedTechnicianId = selectedTechnicianId,
                            onSelectTechnician = onSelectTechnician,
                            onOpenRegisterDialog = { showTechnicianRegisterDialog = true }
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                    }
                    }

                    if (!authErrorMessage.isNullOrBlank()) {
                        AuthErrorBanner(
                            message = authErrorMessage,
                            onDismiss = onDismissAuthError
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Mandatory Google Sign-In Primary CTA
                    Button(
                        onClick = { onLoginWithGoogle(selectedRole, selectedUnitId) },
                        enabled = !isSigningIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.auth_signing_in),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Google Sign-In",
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when (selectedRole) {
                                    UserRole.MANAGER -> stringResource(R.string.auth_google_manager)
                                    UserRole.RESIDENT -> if (currentUnit != null) "${stringResource(R.string.auth_google_resident)} (واحد ${currentUnit.unitNumber})" else stringResource(R.string.auth_google_resident)
                                    UserRole.TECHNICIAN -> stringResource(R.string.auth_google_technician)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LocalOfflineLoginCard(
                        selectedRole = selectedRole,
                        selectedUnitId = selectedUnitId,
                        currentUnitNumber = currentUnit?.unitNumber,
                        isSigningIn = isSigningIn,
                        isBiometricAvailable = isBiometricAvailable,
                        onLoginLocally = onLoginLocally,
                        onBiometricLocalLogin = onBiometricLocalLogin
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "پشتیبانی همزمان از کارکرد آفلاین محلی و همگام‌سازی ابری امن گوگل",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                }
            }
        }
    }

    if (showTechnicianRegisterDialog) {
        TechnicianRegistrationDialog(
            editingTechnician = null,
            onDismiss = { showTechnicianRegisterDialog = false },
            onSubmit = { existingId, fullName, phone, company, specialties, isOnline ->
                onRegisterTechnician(existingId, fullName, phone, company, specialties, isOnline)
                showTechnicianRegisterDialog = false
            }
        )
    }
}
