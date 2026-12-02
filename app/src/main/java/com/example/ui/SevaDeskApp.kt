package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.PortalRoute
import com.example.ui.components.SupabaseSetupModal
import com.example.ui.screens.AdminControlScreen
import com.example.ui.screens.AdminPinGate
import com.example.ui.screens.CustomerAuthScreen
import com.example.ui.screens.CustomerBookingScreen
import com.example.ui.screens.PartnerAuthScreen
import com.example.ui.screens.PartnerLedgerScreen
import com.example.ui.screens.WelcomeScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SevaDeskApp(
    viewModel: SevaDeskViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isLoggedInPortal = uiState.route == PortalRoute.CUSTOMER_DASHBOARD ||
        uiState.route == PortalRoute.PARTNER_DASHBOARD ||
        uiState.route == PortalRoute.ADMIN_DASHBOARD

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (isLoggedInPortal) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        val subtitle = when (uiState.route) {
                            PortalRoute.CUSTOMER_DASHBOARD ->
                                "Customer • ${uiState.loggedInCustomer?.fullName ?: "Guest"}"
                            PortalRoute.PARTNER_DASHBOARD ->
                                "Service Partner Dashboard"
                            PortalRoute.ADMIN_DASHBOARD ->
                                "Admin Control Panel"
                            else -> ""
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { viewModel.logout() },
                            modifier = Modifier.testTag("portal_logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.cd_logout),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Logout", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState.route) {
                PortalRoute.WELCOME -> WelcomeScreen(
                    supabaseConfig = uiState.supabaseConfig,
                    onSelectCustomer = { viewModel.navigateTo(PortalRoute.CUSTOMER_AUTH) },
                    onSelectPartner = { viewModel.navigateTo(PortalRoute.PARTNER_AUTH) },
                    onOpenAdminPortal = { viewModel.navigateTo(PortalRoute.ADMIN_PIN_GATE) },
                    onOpenSupabaseModal = { viewModel.setSupabaseModalVisible(true) }
                )

                PortalRoute.CUSTOMER_AUTH -> CustomerAuthScreen(
                    onLogin = viewModel::loginCustomer,
                    onSignup = viewModel::registerCustomer,
                    onDemoQuickEnter = viewModel::enterDemoCustomer,
                    onBack = { viewModel.navigateTo(PortalRoute.WELCOME) }
                )

                PortalRoute.PARTNER_AUTH -> PartnerAuthScreen(
                    categories = uiState.categories,
                    existingPartners = uiState.partners,
                    onRegisterPartner = viewModel::registerPartnerWithKyc,
                    onLoginExistingPartner = viewModel::loginAsExistingPartner,
                    onBack = { viewModel.navigateTo(PortalRoute.WELCOME) }
                )

                PortalRoute.CUSTOMER_DASHBOARD -> CustomerBookingScreen(
                    uiState = uiState,
                    onRequestServiceNow = viewModel::requestServiceNow,
                    onRespondToExtraItem = viewModel::respondToExtraItem,
                    onCancelActiveBooking = viewModel::cancelActiveBooking,
                    onCompleteCheckout = viewModel::completeCustomerCheckout
                )

                PortalRoute.PARTNER_DASHBOARD -> PartnerLedgerScreen(
                    uiState = uiState,
                    onToggleOnline = viewModel::togglePartnerOnline,
                    onAcceptBooking = viewModel::acceptBookingAsSelectedPartner,
                    onRejectIncomingBooking = viewModel::rejectIncomingBooking,
                    onSimulateIncomingBooking = viewModel::triggerIncomingBookingAlertDemo,
                    onVerifyStartOtp = viewModel::verifyStartOtp,
                    onAddExtraWork = viewModel::addExtraWork,
                    onCompleteBooking = viewModel::completeBookingFromPartner,
                    onSettleCommission = viewModel::settleCommission
                )

                PortalRoute.ADMIN_PIN_GATE -> AdminPinGate(
                    errorMessage = uiState.pinErrorMessage,
                    onVerifyPin = viewModel::verifyAdminPin,
                    onClearError = viewModel::clearPinError,
                    onBack = { viewModel.navigateTo(PortalRoute.WELCOME) }
                )

                PortalRoute.ADMIN_DASHBOARD -> AdminControlScreen(
                    uiState = uiState,
                    onSelectSubTab = viewModel::selectAdminTab,
                    onForceCancelOrResetBooking = viewModel::forceCancelOrResetBooking,
                    onResolveDispute = viewModel::resolveDispute,
                    onApprovePartner = viewModel::approvePartner,
                    onRejectPartner = viewModel::rejectPartner,
                    onSettlePartnerDues = viewModel::settleCommission,
                    onUpdateAdminPin = viewModel::updateAdminPin,
                    onUpdateBankUpiSettings = viewModel::updateBankUpiSettings,
                    onUpdateCommissionPercent = viewModel::updateCommissionPercent,
                    onUpdateSearchRadius = viewModel::updateSearchRadius,
                    onAddCategory = viewModel::addCategory,
                    onEditCategory = viewModel::editCategory,
                    onRemoveCategory = viewModel::removeCategory,
                    onOpenSupabaseModal = { viewModel.setSupabaseModalVisible(true) }
                )
            }
        }
    }

    if (uiState.showSupabaseModal) {
        SupabaseSetupModal(
            config = uiState.supabaseConfig,
            onSaveAndTest = viewModel::saveAndTestSupabase,
            onResetDemo = viewModel::resetToDemoData,
            onDismiss = { viewModel.setSupabaseModalVisible(false) }
        )
    }
}
