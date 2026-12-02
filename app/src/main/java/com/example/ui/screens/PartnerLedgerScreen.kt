package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.COMMISSION_AUTO_BLOCK_LIMIT_INR
import com.example.data.ExtraApprovalStatus
import com.example.data.ExtraWorkType
import com.example.data.KycStatus
import com.example.data.LedgerEntryType
import com.example.data.Partner
import com.example.data.PaymentMethod
import com.example.data.PlatformSettings
import com.example.ui.SevaDeskUiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.HybridAssetImage
import com.example.ui.components.KycStatusPill
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.theme.LocalSevaColors
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium
import com.example.util.IncomingBookingAlertController

@Composable
fun PartnerLedgerScreen(
    uiState: SevaDeskUiState,
    onToggleOnline: (Boolean) -> Unit,
    onAcceptBooking: (String) -> Unit,
    onRejectIncomingBooking: (String) -> Unit,
    onSimulateIncomingBooking: () -> Unit,
    onVerifyStartOtp: (bookingId: String, otp: String) -> Unit,
    onAddExtraWork: (bookingId: String, label: String, amount: Double, workType: ExtraWorkType, onSuccess: () -> Unit) -> Unit,
    onCompleteBooking: (bookingId: String, paymentMethod: PaymentMethod) -> Unit,
    onSettleCommission: (partnerId: String, amount: Double, utr: String, onSuccess: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val alertController = remember(context) { IncomingBookingAlertController(context) }
    val incomingBooking = uiState.incomingAlertBooking

    // Start loud looping RingtoneManager.TYPE_RINGTONE + Vibrator whenever a new order arrives
    LaunchedEffect(incomingBooking?.id) {
        if (incomingBooking != null) {
            alertController.startLoopingAlert()
        } else {
            alertController.stopAlert()
        }
    }

    DisposableEffect(alertController) {
        onDispose {
            alertController.stopAlert()
        }
    }

    val seva = LocalSevaColors.current
    val activePartner = uiState.selectedPartner ?: return
    var showPayQrDialog by remember { mutableStateOf(false) }
    var addExtraTargetBooking by remember { mutableStateOf<Booking?>(null) }

    val partnerActiveJobs = remember(uiState.bookings, activePartner.id) {
        uiState.bookings.filter {
            it.partnerId == activePartner.id &&
                (it.status == BookingStatus.ASSIGNED ||
                    it.status == BookingStatus.IN_PROGRESS ||
                    it.status == BookingStatus.AWAITING_PAYMENT ||
                    it.status == BookingStatus.STUCK)
        }
    }

    val openNearbyJobs = remember(uiState.bookings, uiState.settings.searchRadiusKm, uiState.rejectedBookingIds) {
        uiState.bookings.filter {
            it.status == BookingStatus.REQUESTED &&
                it.distanceKm <= uiState.settings.searchRadiusKm &&
                it.id !in uiState.rejectedBookingIds
        }
    }

    val partnerLedger = remember(uiState.ledgerEntries, activePartner.id) {
        uiState.ledgerEntries.filter { it.partnerId == activePartner.id }
    }

    val lifetimeNetEarnings = remember(uiState.bookings, activePartner.id) {
        uiState.bookings
            .filter { it.partnerId == activePartner.id && it.status == BookingStatus.COMPLETED }
            .sumOf { it.partnerNetEarningInr }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. BIG ONLINE / OFFLINE TOGGLE CARD + LOUD RING TEST BUTTON
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("partner_online_toggle_card"),
                shape = RoundedCornerShape(18.dp),
                color = if (activePartner.isOnline) seva.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (activePartner.isOnline) seva.success else seva.cardBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = null,
                                tint = if (activePartner.isOnline) seva.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (activePartner.isOnline) "YOU ARE ONLINE" else "YOU ARE OFFLINE",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activePartner.isOnline) seva.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${activePartner.fullName} • ${activePartner.categoryName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (activePartner.isOnline) seva.onSuccessContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = activePartner.isOnline,
                            onCheckedChange = onToggleOnline,
                            modifier = Modifier.testTag("partner_online_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KycStatusPill(status = activePartner.kycStatus)
                        OutlinedButton(
                            onClick = onSimulateIncomingBooking,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("test_incoming_ring_alert_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Loud Order Alert", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // 2. PENDING KYC OR AUTO-LOCK (>₹300) BANNER
        if (activePartner.kycStatus != KycStatus.APPROVED) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = seva.warningContainer,
                    border = BorderStroke(1.5.dp, seva.warning)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = seva.onWarningContainer
                        )
                        Text(
                            text = if (activePartner.kycStatus == KycStatus.PENDING) {
                                "KYC Verification Pending: Your Aadhaar, College ID & Live Selfie are awaiting Admin approval before you can accept live bookings."
                            } else {
                                "Account Blocked/Rejected: ${activePartner.rejectionReason ?: "Contact Admin"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = seva.onWarningContainer
                        )
                    }
                }
            }
        } else if (activePartner.isAutoBlockedForCommission) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("partner_autoblock_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = seva.dangerContainer,
                    border = BorderStroke(1.5.dp, seva.danger)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = seva.danger,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "NEW JOBS AUTO-LOCKED (>₹300 DUE)",
                                style = MaterialTheme.typography.titleSmall,
                                color = seva.onDangerContainer
                            )
                            Text(
                                text = "Unpaid Cash Commission (${formatInr(activePartner.dueCommissionBalance)}) exceeds ₹300. Pay to the Single Admin UPI QR below to unlock immediately.",
                                style = MaterialTheme.typography.bodySmall,
                                color = seva.onDangerContainer
                            )
                        }
                    }
                }
            }
        }

        // 3. ACTIVE JOB CARD (Start OTP Box + '+ Add Extra Work' Labour vs 0% Spare Parts + Your Net Earning)
        if (partnerActiveJobs.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "Active Job & Net Earnings",
                    subtitle = "Verify 4-digit Start OTP, add Labour or 0% Spare Parts"
                )
            }
            items(partnerActiveJobs, key = { it.id }) { booking ->
                PartnerActiveJobCard(
                    booking = booking,
                    commissionPercent = uiState.settings.commissionPercent,
                    onVerifyOtp = { otp -> onVerifyStartOtp(booking.id, otp) },
                    onOpenAddExtra = { addExtraTargetBooking = booking },
                    onComplete = { method -> onCompleteBooking(booking.id, method) }
                )
            }
        }

        // 4. OPEN NEARBY BOOKINGS
        if (openNearbyJobs.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "Incoming Requests Within ${uiState.settings.searchRadiusKm} km (${openNearbyJobs.size})",
                    subtitle = "Tap Accept to lock the job"
                )
            }
            items(openNearbyJobs, key = { it.id }) { booking ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, seva.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${booking.bookingCode} • ${booking.categoryName}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                formatInr(booking.totalBillInr),
                                style = MonoAmountMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            "${booking.customerName} • ${booking.customerAddress} (${booking.distanceKm} km)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onAcceptBooking(booking.id) },
                            enabled = activePartner.canAcceptNewJobs,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("accept_job_${booking.bookingCode}")
                        ) {
                            Text(
                                when {
                                    activePartner.kycStatus != KycStatus.APPROVED -> "Pending Admin KYC Approval"
                                    activePartner.isAutoBlockedForCommission -> "Auto-Locked — Pay >₹300 Cash Dues"
                                    !activePartner.isOnline -> "Switch Online to Accept"
                                    else -> "Accept Job"
                                }
                            )
                        }
                    }
                }
            }
        }

        // 5. DUE CASH COMMISSION TRACKER & LIFETIME NET EARNINGS HERO CARD
        item {
            CashCommissionTrackerCard(
                partner = activePartner,
                lifetimeNetEarnings = lifetimeNetEarnings,
                commissionPercent = uiState.settings.commissionPercent,
                onPayToAdminQr = { showPayQrDialog = true }
            )
        }

        // 6. RECENT COMMISSION LEDGER ENTRIES
        if (partnerLedger.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "Cash Commission Ledger",
                    subtitle = "Automatic debits on Cash Base+Labour & Admin QR credits"
                )
            }
            items(partnerLedger, key = { it.id }) { entry ->
                val isSettlement = entry.entryType == LedgerEntryType.UPI_SETTLEMENT_CREDIT
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, seva.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (isSettlement) seva.success else seva.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(entry.entryType.label, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    entry.referenceNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Due after: ${formatInr(entry.balanceAfterInr)} • ${entry.timestampLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = (if (isSettlement) "-" else "+") + formatInr(entry.amountInr),
                            style = MonoAmountMedium,
                            color = if (isSettlement) seva.success else seva.danger
                        )
                    }
                }
            }
        }
    }

    if (showPayQrDialog) {
        PayCommissionAdminQrDialog(
            partner = activePartner,
            settings = uiState.settings,
            onSubmitSettlement = { amount, utr ->
                onSettleCommission(activePartner.id, amount, utr) {
                    showPayQrDialog = false
                }
            },
            onDismiss = { showPayQrDialog = false }
        )
    }

    addExtraTargetBooking?.let { booking ->
        AddExtraWorkDialog(
            booking = booking,
            commissionPercent = uiState.settings.commissionPercent,
            onConfirm = { label, amount, workType ->
                onAddExtraWork(booking.id, label, amount, workType) {
                    addExtraTargetBooking = null
                }
            },
            onDismiss = { addExtraTargetBooking = null }
        )
    }

    if (incomingBooking != null) {
        IncomingBookingAlertModal(
            booking = incomingBooking,
            activePartner = activePartner,
            commissionPercent = uiState.settings.commissionPercent,
            onAccept = {
                alertController.stopAlert()
                onAcceptBooking(incomingBooking.id)
            },
            onReject = {
                alertController.stopAlert()
                onRejectIncomingBooking(incomingBooking.id)
            }
        )
    }
}

@Composable
private fun PartnerActiveJobCard(
    booking: Booking,
    commissionPercent: Int,
    onVerifyOtp: (String) -> Unit,
    onOpenAddExtra: () -> Unit,
    onComplete: (PaymentMethod) -> Unit
) {
    val seva = LocalSevaColors.current
    var otpInput by remember(booking.id) { mutableStateOf("") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("partner_active_job_${booking.bookingCode}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "${booking.bookingCode} • ${booking.categoryName}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "${booking.customerName} • ${booking.customerAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BookingStatusPill(status = booking.status)
            }

            // START OTP BOX
            if (!booking.otpVerified) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = seva.warningContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, seva.warning)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Pin, contentDescription = null, tint = seva.warning, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Enter Customer's 4-Digit Start OTP (Demo: ${booking.startOtp})",
                                style = MaterialTheme.typography.labelMedium,
                                color = seva.onWarningContainer
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = otpInput,
                                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) otpInput = it },
                                placeholder = { Text("4-digit OTP") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("partner_start_otp_input")
                            )
                            Button(
                                onClick = { onVerifyOtp(otpInput) },
                                enabled = otpInput.length == 4,
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("partner_verify_otp_button")
                            ) {
                                Text("Start")
                            }
                        }
                    }
                }
            } else {
                StatusPill(
                    text = "Start OTP Verified • Work In Progress",
                    containerColor = seva.successContainer,
                    contentColor = seva.onSuccessContainer,
                    leadingDot = true
                )
            }

            // + ADD EXTRA WORK (Labour vs Spare Parts 0% Commission)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Itemized Work & Parts", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(
                    onClick = onOpenAddExtra,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("partner_add_extra_work_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+ Add Extra Work")
                }
            }

            if (booking.extraItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    booking.extraItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "${if (item.workType == ExtraWorkType.SPARE_PARTS) "Spare Parts (0% Comm.)" else "Labour ($commissionPercent% Comm.)"} • ${item.approvalStatus.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (item.approvalStatus) {
                                        ExtraApprovalStatus.APPROVED -> seva.success
                                        ExtraApprovalStatus.PENDING -> seva.warning
                                        ExtraApprovalStatus.DECLINED -> seva.danger
                                    }
                                )
                            }
                            Text(formatInr(item.amountInr), style = MonoAmountMedium)
                        }
                    }
                }
            }

            // YOUR NET EARNING DISPLAY
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = seva.successContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, seva.success.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EarningsBreakdownLine(
                        label = "Base + Urgent + Approved Labour",
                        value = formatInr(booking.commissionableSubtotalInr)
                    )
                    EarningsBreakdownLine(
                        label = "Platform Commission ($commissionPercent% on Labour/Base)",
                        value = "-${formatInr(booking.platformCommissionInr)}",
                        valueColor = seva.danger
                    )
                    EarningsBreakdownLine(
                        label = "Approved Spare Parts (0% Commission)",
                        value = "+${formatInr(booking.approvedPartsTotalInr)}",
                        valueColor = seva.success
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "YOUR NET EARNING",
                            style = MaterialTheme.typography.titleSmall,
                            color = seva.onSuccessContainer
                        )
                        Text(
                            text = formatInr(booking.partnerNetEarningInr),
                            style = MonoAmountLarge,
                            color = seva.onSuccessContainer,
                            modifier = Modifier.testTag("partner_net_earning_text")
                        )
                    }
                }
            }

            // Collect Cash / Complete UPI
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onComplete(PaymentMethod.CASH) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("partner_complete_cash_${booking.bookingCode}")
                ) {
                    Text("Collect Cash (${formatInr(booking.totalBillInr)})", maxLines = 1)
                }
                Button(
                    onClick = { onComplete(PaymentMethod.UPI_ADMIN_QR) },
                    colors = ButtonDefaults.buttonColors(containerColor = seva.success, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("partner_complete_upi_${booking.bookingCode}")
                ) {
                    Text("Paid via UPI QR", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EarningsBreakdownLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MonoAmountMedium,
            color = valueColor
        )
    }
}

@Composable
private fun AddExtraWorkDialog(
    booking: Booking,
    commissionPercent: Int,
    onConfirm: (label: String, amount: Double, workType: ExtraWorkType) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var workType by remember { mutableStateOf(ExtraWorkType.SPARE_PARTS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Extra Work • ${booking.bookingCode}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose item type — Spare Parts carry 0% commission so you keep 100% of part costs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = workType == ExtraWorkType.LABOUR,
                        onClick = { workType = ExtraWorkType.LABOUR },
                        modifier = Modifier.testTag("extra_type_labour"),
                        label = { Text("Labour ($commissionPercent%)") }
                    )
                    FilterChip(
                        selected = workType == ExtraWorkType.SPARE_PARTS,
                        onClick = { workType = ExtraWorkType.SPARE_PARTS },
                        modifier = Modifier.testTag("extra_type_parts"),
                        label = { Text("Spare Parts (0%)") }
                    )
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(if (workType == ExtraWorkType.SPARE_PARTS) "Spare Part Name" else "Extra Labour Description") },
                    placeholder = { Text(if (workType == ExtraWorkType.SPARE_PARTS) "e.g. Clutch Cable OEM" else "e.g. Full Engine Tune-up") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("extra_work_label_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("extra_work_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    onConfirm(label, amount, workType)
                },
                modifier = Modifier.testTag("confirm_add_extra_work_button")
            ) {
                Text("Send for Approval")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CashCommissionTrackerCard(
    partner: Partner,
    lifetimeNetEarnings: Double,
    commissionPercent: Int,
    onPayToAdminQr: () -> Unit
) {
    val seva = LocalSevaColors.current
    val progress = (partner.dueCommissionBalance / COMMISSION_AUTO_BLOCK_LIMIT_INR).toFloat().coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = if (partner.isAutoBlockedForCommission) {
                        listOf(Color(0xFF5A151D), Color(0xFF28122B))
                    } else {
                        listOf(seva.headerDeep, seva.headerDeepAccent)
                    }
                )
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "DUE CASH COMMISSION",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = formatInr(partner.dueCommissionBalance),
                        style = MonoAmountLarge,
                        color = if (partner.isAutoBlockedForCommission) Color(0xFFFCA5A5) else Color(0xFFFCD34D),
                        modifier = Modifier.testTag("partner_due_balance_text")
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "NET EARNED (COMPLETED)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = formatInr(lifetimeNetEarnings),
                        style = MonoAmountMedium,
                        color = Color(0xFF5EEAD4)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (partner.isAutoBlockedForCommission) Color(0xFFF87171) else Color(0xFFF59E0B),
                trackColor = Color.White.copy(alpha = 0.16f)
            )

            Text(
                text = "Auto-lock limit: ₹300 • $commissionPercent% on Cash Base+Labour (0% on Spare Parts)",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f)
            )

            Button(
                onClick = onPayToAdminQr,
                enabled = partner.dueCommissionBalance > 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFF59E0B),
                    contentColor = Color(0xFF1B1404),
                    disabledContainerColor = Color.White.copy(alpha = 0.14f),
                    disabledContentColor = Color.White.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pay_commission_admin_qr_button")
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (partner.dueCommissionBalance > 0.0) {
                        "Pay ${formatInr(partner.dueCommissionBalance)} to Admin UPI QR"
                    } else {
                        "All Cash Commissions Settled"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun IncomingBookingAlertModal(
    booking: Booking,
    activePartner: Partner,
    commissionPercent: Int,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val seva = LocalSevaColors.current
    val pulseTransition = rememberInfiniteTransition(label = "ring_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("incoming_booking_alert_modal"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.secondary),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(pulseScale)
                        .clip(RoundedCornerShape(999.dp))
                        .background(seva.warningContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Incoming order ringing",
                        tint = seva.warning,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(
                        text = "RINGING • NEW ORDER ARRIVED",
                        containerColor = seva.dangerContainer,
                        contentColor = seva.onDangerContainer,
                        leadingDot = true
                    )
                    Text(
                        text = "${booking.categoryName} • ${formatInr(booking.totalBillInr)}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${booking.bookingCode} • ${booking.distanceKm} km away" +
                            if (booking.urgentFeeInr > 0) " • URGENT +₹50" else "",
                        style = MonoAmountMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Customer: ${booking.customerName}", style = MaterialTheme.typography.titleSmall)
                        Text(booking.customerAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Est. Net Earning: ${formatInr(booking.partnerNetEarningInr)} ($commissionPercent% comm. on base/labour, 0% on parts)",
                            style = MaterialTheme.typography.labelSmall,
                            color = seva.success
                        )
                    }
                }

                if (activePartner.isAutoBlockedForCommission) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = seva.dangerContainer
                    ) {
                        Text(
                            text = "Auto-locked (>₹300 cash dues). Tap Reject to stop ringing, then pay Admin UPI QR.",
                            style = MaterialTheme.typography.bodySmall,
                            color = seva.onDangerContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = seva.danger),
                        border = BorderStroke(1.5.dp, seva.danger),
                        modifier = Modifier
                            .weight(0.8f)
                            .height(56.dp)
                            .testTag("incoming_alert_reject_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reject", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = seva.success, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(56.dp)
                            .testTag("incoming_alert_accept_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ACCEPT ORDER", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PayCommissionAdminQrDialog(
    partner: Partner,
    settings: PlatformSettings,
    onSubmitSettlement: (amount: Double, utr: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember { mutableStateOf(partner.dueCommissionBalance.toInt().toString()) }
    var utrText by remember { mutableStateOf("633490128475") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settle Commission to Admin QR") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier.size(176.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, LocalSevaColors.current.cardBorder)
                ) {
                    HybridAssetImage(
                        uriOrUrl = settings.bankUpiQrUri,
                        fallbackResId = settings.fallbackUpiQrResId,
                        contentDescription = stringResource(R.string.cd_upi_qr),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    text = "${settings.bankAccountLabel}\nUPI ID: ${settings.bankUpiId}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount Paid (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("settlement_amount_input")
                )
                OutlinedTextField(
                    value = utrText,
                    onValueChange = { utrText = it },
                    label = { Text("UPI UTR / Transaction Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settlement_utr_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    onSubmitSettlement(amount, utrText)
                },
                modifier = Modifier.testTag("confirm_settlement_button")
            ) {
                Text("Confirm Settlement")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
