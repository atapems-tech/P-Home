package com.example.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildingApp
import com.example.data.security.BiometricAuthManager
import com.example.ui.components.ResidentFirstLoginQrDialog
import com.example.ui.screens.FirstLoginPasswordChangeScreen
import com.example.ui.screens.InitialBuildingSetupScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ResidentQrScanScreen
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.BuildingAiViewModel
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.UserRole

@Composable
fun MainAuthNavContainer(
    viewModel: BuildingViewModel,
    initialCommunityBoardMode: Int = 0,
    onConsumeCommunityBoardMode: () -> Unit = {}
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val isLocallyAuthenticated by viewModel.isLocallyAuthenticated.collectAsStateWithLifecycle()
    val isCloudConnected by viewModel.isCloudConnected.collectAsStateWithLifecycle()
    val currentRole by viewModel.currentRole.collectAsStateWithLifecycle()
    val isSigningInGoogle by viewModel.isSigningInGoogle.collectAsStateWithLifecycle()
    val authErrorMessage by viewModel.authErrorMessage.collectAsStateWithLifecycle()
    val building by viewModel.building.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val selectedUnitId by viewModel.selectedResidentUnitId.collectAsStateWithLifecycle()
    val userMessage by viewModel.userMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(userMessage) {
        userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissUserMessage()
        }
    }

    var isScanningResidentQr by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isBiometricAvailable = remember(context) { BiometricAuthManager.isBiometricAvailable(context) }

    val technicians by viewModel.technicians.collectAsStateWithLifecycle()
    val selectedTechnicianId by viewModel.selectedTechnicianId.collectAsStateWithLifecycle()
    val isBuildingSetupCompleted by viewModel.isBuildingSetupCompleted.collectAsStateWithLifecycle()
    val chargeRule by viewModel.chargeRule.collectAsStateWithLifecycle()
    val currentFinancialPeriod by viewModel.currentFinancialPeriod.collectAsStateWithLifecycle()
    val pendingInviteInput by viewModel.pendingInviteInput.collectAsStateWithLifecycle()
    val isDiscoveringCloudBuilding by viewModel.isDiscoveringCloudBuilding.collectAsStateWithLifecycle()

    val isAuthenticated = firebaseUser != null || isLocallyAuthenticated
    val currentSessionKey = if (isAuthenticated) {
        firebaseUser?.uid ?: "local_${currentRole.name}_$selectedUnitId"
    } else {
        "logged_out"
    }
    val aiViewModel: BuildingAiViewModel = viewModel()
    LaunchedEffect(currentSessionKey) {
        aiViewModel.resetSessionIfChanged(currentSessionKey)
    }

    val forceChangeState = authState as? AuthUiState.ForceChangePassword
    if (forceChangeState != null) {
        FirstLoginPasswordChangeScreen(
            state = forceChangeState,
            isBiometricAvailable = isBiometricAvailable,
            snackbarHostState = snackbarHostState,
            onSubmit = { newPass, confirmPass, enableBio ->
                viewModel.submitFirstTimePasswordChange(
                    role = forceChangeState.role,
                    unitId = forceChangeState.unitId,
                    newPassword = newPass,
                    confirmPassword = confirmPass,
                    enableBiometrics = enableBio
                )
            },
            onCancel = { viewModel.cancelFirstLoginChangePassword() }
        )
    } else if (!isAuthenticated) {
        LaunchedEffect(activity) {
            activity?.let { viewModel.attemptAutoGoogleSignIn(it) }
        }

        if (isScanningResidentQr) {
            BackHandler { isScanningResidentQr = false }
            ResidentQrScanScreen(
                building = building,
                units = units,
                relay = viewModel.relay,
                onLookupCloudInvite = viewModel::lookupCloudInviteCode,
                onNavigateBack = { isScanningResidentQr = false },
                onConfirmActivation = { qr, unitNum, name, phone ->
                    isScanningResidentQr = false
                    viewModel.processResidentFirstLoginWithQr(qr, unitNum, name, phone)
                }
            )
        } else {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    LoginScreen(
                        building = building,
                        units = units,
                        isSigningIn = isSigningInGoogle,
                        isBuildingSetupCompleted = isBuildingSetupCompleted,
                        selectedUnitIdInitial = selectedUnitId,
                        technicians = technicians,
                        selectedTechnicianId = selectedTechnicianId,
                        authErrorMessage = authErrorMessage,
                        onDismissAuthError = { viewModel.dismissAuthError() },
                        onSelectTechnician = { viewModel.selectTechnician(it) },
                        onRegisterTechnician = { existingId, fullName, phone, company, specialties, isOnline ->
                            viewModel.registerOrUpdateTechnician(existingId, fullName, phone, company, specialties, isOnline)
                        },
                        onLoginWithGoogle = { role, unitId ->
                            if (activity != null) viewModel.loginWithGoogle(activity, role, unitId)
                            else viewModel.showMessage("امکان اتصال به پنجره احراز هویت گوگل وجود ندارد.")
                        },
                        onLoginLocally = { role, unitId, password -> viewModel.loginLocally(role, unitId, password) },
                        onBiometricLocalLogin = { role, unitId ->
                            if (activity != null) viewModel.loginWithBiometricLocal(activity, role, unitId)
                            else viewModel.showMessage("پنجره احراز هویت بیومتریک در دسترس نیست.")
                        },
                        onResidentFirstLoginQrClick = { isScanningResidentQr = true }
                    )
                }
            }

            pendingInviteInput?.let { invitePayload ->
                ResidentFirstLoginQrDialog(
                    building = building,
                    units = units,
                    initialInviteInput = invitePayload,
                    activeInviteHint = building?.activeQrPayload,
                    onOpenCameraScanner = {
                        viewModel.consumePendingInviteInput()
                        isScanningResidentQr = true
                    },
                    onLookupCloudInvite = viewModel::lookupCloudInviteCode,
                    onDismiss = { viewModel.consumePendingInviteInput() },
                    onSubmit = { qr, unitNum, name, phone ->
                        viewModel.consumePendingInviteInput()
                        viewModel.processResidentFirstLoginWithQr(qr, unitNum, name, phone)
                    }
                )
            }
        }
    } else if (currentRole == UserRole.MANAGER && !isBuildingSetupCompleted) {
        var showJoinFromSetupDialog by remember { mutableStateOf(false) }
        var isScanningSetupQr by remember { mutableStateOf(false) }
        if (isScanningSetupQr) {
            BackHandler { isScanningSetupQr = false }
            ResidentQrScanScreen(
                building = building,
                units = units,
                relay = viewModel.relay,
                onLookupCloudInvite = viewModel::lookupCloudInviteCode,
                onNavigateBack = { isScanningSetupQr = false },
                onConfirmActivation = { qr, unitNum, name, phone ->
                    isScanningSetupQr = false
                    viewModel.processResidentFirstLoginWithQr(qr, unitNum, name, phone)
                }
            )
        } else {
            InitialBuildingSetupScreen(
                building = building,
                chargeRule = chargeRule,
                currentPeriod = currentFinancialPeriod,
                snackbarHostState = snackbarHostState,
                onSubmitSetup = { input -> viewModel.completeInitialBuildingSetup(input) },
                onShowMessage = { viewModel.showMessage(it) },
                onLogoutClick = { viewModel.logout() },
                isCloudConnected = isCloudConnected,
                isDiscoveringCloudBuilding = isDiscoveringCloudBuilding,
                onRecoverFromCloud = { viewModel.recoverBuildingFromCloud() },
                onJoinWithInviteClick = { showJoinFromSetupDialog = true }
            )
            val setupInvite = if (showJoinFromSetupDialog) "" else pendingInviteInput
            if (showJoinFromSetupDialog || !pendingInviteInput.isNullOrBlank()) {
                ResidentFirstLoginQrDialog(
                    building = building,
                    units = units,
                    initialInviteInput = setupInvite.orEmpty(),
                    activeInviteHint = building?.activeQrPayload,
                    onOpenCameraScanner = {
                        showJoinFromSetupDialog = false
                        viewModel.consumePendingInviteInput()
                        isScanningSetupQr = true
                    },
                    onLookupCloudInvite = viewModel::lookupCloudInviteCode,
                    onDismiss = {
                        showJoinFromSetupDialog = false
                        viewModel.consumePendingInviteInput()
                    },
                    onSubmit = { qr, unitNum, name, phone ->
                        showJoinFromSetupDialog = false
                        viewModel.consumePendingInviteInput()
                        viewModel.processResidentFirstLoginWithQr(qr, unitNum, name, phone)
                    }
                )
            }
        }
    } else {
        val activeUser = firebaseUser
        val sessionKey = activeUser?.uid ?: "local_${currentRole.name}_$selectedUnitId"
        val displayAccount = activeUser?.displayName ?: activeUser?.email
        key(sessionKey) {
            BuildingApp(
                viewModel = viewModel,
                accountDisplayName = displayAccount,
                isCloudConnected = isCloudConnected,
                onConnectGoogleAccount = {
                    if (activity != null) viewModel.loginWithGoogle(activity, currentRole, selectedUnitId)
                    else viewModel.showMessage("پنجره احراز هویت گوگل در دسترس نیست.")
                },
                initialCommunityBoardMode = initialCommunityBoardMode,
                onConsumeCommunityBoardMode = onConsumeCommunityBoardMode
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
