package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AdminSubTab
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.ExtraApprovalStatus
import com.example.data.ExtraWorkType
import com.example.data.KycStatus
import com.example.data.LedgerEntryType
import com.example.data.Partner
import com.example.data.PaymentMethod
import com.example.ui.SevaDeskUiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.SupabaseStatusChip
import com.example.ui.components.formatInr
import com.example.ui.theme.LocalSevaColors
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium

@Composable
fun AdminControlScreen(
    uiState: SevaDeskUiState,
    onSelectSubTab: (AdminSubTab) -> Unit,
    onForceCancelOrResetBooking: (bookingId: String, bookingCode: String, resetToOpen: Boolean) -> Unit,
    onResolveDispute: (bookingId: String, bookingCode: String) -> Unit,
    onApprovePartner: (partnerId: String, partnerName: String) -> Unit,
    onRejectPartner: (partnerId: String, partnerName: String, reason: String) -> Unit,
    onSettlePartnerDues: (partnerId: String, amount: Double, utr: String, onSuccess: () -> Unit) -> Unit,
    onUpdateAdminPin: (currentPin: String, newPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onUpdateBankUpiSettings: (upiId: String, accountLabel: String, qrUri: String?) -> Unit,
    onUpdateCommissionPercent: (Int) -> Unit,
    onUpdateSearchRadius: (Int) -> Unit,
    onAddCategory: (String, Double, String, String) -> Unit,
    onEditCategory: (String, String, Double) -> Unit,
    onRemoveCategory: (String, String) -> Unit,
    onOpenSupabaseModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // 4 Neat Admin Tabs: Overview, KYC Queue, Bookings, Settings
        TabRow(
            selectedTabIndex = uiState.activeAdminTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AdminSubTab.entries.forEach { tab ->
                val countSuffix = when (tab) {
                    AdminSubTab.VERIFICATION -> if (uiState.pendingKycCount > 0) " (${uiState.pendingKycCount})" else ""
                    AdminSubTab.BOOKINGS -> if (uiState.openDisputeCount > 0) " (${uiState.openDisputeCount})" else ""
                    else -> ""
                }
                Tab(
                    selected = uiState.activeAdminTab == tab,
                    onClick = { onSelectSubTab(tab) },
                    modifier = Modifier.testTag("admin_subtab_${tab.name.lowercase()}"),
                    text = {
                        Text(
                            text = "${tab.label}$countSuffix",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        when (uiState.activeAdminTab) {
            AdminSubTab.OVERVIEW -> AdminOverviewStatsTab(
                uiState = uiState,
                onSelectSubTab = onSelectSubTab,
                onClearDues = { partner ->
                    onSettlePartnerDues(partner.id, partner.dueCommissionBalance, "ADMIN-VERIFIED-QR") {}
                },
                onOpenSupabaseModal = onOpenSupabaseModal
            )
            AdminSubTab.VERIFICATION -> VerificationQueueTab(
                partners = uiState.partners,
                onApprovePartner = onApprovePartner,
                onRejectPartner = onRejectPartner
            )
            AdminSubTab.BOOKINGS -> LiveBookingsAndDisputesTab(
                bookings = uiState.bookings,
                onForceCancelOrResetBooking = onForceCancelOrResetBooking,
                onResolveDispute = onResolveDispute
            )
            AdminSubTab.SETTINGS -> PlatformSettingsTab(
                settings = uiState.settings,
                categories = uiState.categories,
                supabaseConfig = uiState.supabaseConfig,
                onUpdateAdminPin = onUpdateAdminPin,
                onUpdateBankUpiSettings = onUpdateBankUpiSettings,
                onUpdateCommissionPercent = onUpdateCommissionPercent,
                onUpdateSearchRadius = onUpdateSearchRadius,
                onAddCategory = onAddCategory,
                onEditCategory = onEditCategory,
                onRemoveCategory = onRemoveCategory,
                onOpenSupabaseModal = onOpenSupabaseModal
            )
        }
    }
}

// ============================================================================
// TAB 1: OVERVIEW STATS
// ============================================================================

@Composable
private fun AdminOverviewStatsTab(
    uiState: SevaDeskUiState,
    onSelectSubTab: (AdminSubTab) -> Unit,
    onClearDues: (Partner) -> Unit,
    onOpenSupabaseModal: () -> Unit
) {
    val seva = LocalSevaColors.current
    val totalCashDue = uiState.partners.sumOf { it.dueCommissionBalance }
    val onlinePartners = uiState.partners.count { it.isOnline && it.kycStatus == KycStatus.APPROVED }
    val blockedPartners = uiState.partners.count { it.isAutoBlockedForCommission }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 2x2 Clean Stat Cards Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OverviewStatCard(
                        title = "Active Bookings",
                        value = uiState.activeBookingsCount.toString(),
                        subtitle = "${uiState.bookings.size} total orders",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onSelectSubTab(AdminSubTab.BOOKINGS) },
                        modifier = Modifier.weight(1f)
                    )
                    OverviewStatCard(
                        title = "KYC Pending",
                        value = uiState.pendingKycCount.toString(),
                        subtitle = "$onlinePartners verified online",
                        accent = seva.warning,
                        onClick = { onSelectSubTab(AdminSubTab.VERIFICATION) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OverviewStatCard(
                        title = "1-2★ Disputes",
                        value = uiState.openDisputeCount.toString(),
                        subtitle = "Needs review",
                        accent = if (uiState.openDisputeCount > 0) seva.danger else seva.success,
                        onClick = { onSelectSubTab(AdminSubTab.BOOKINGS) },
                        modifier = Modifier.weight(1f)
                    )
                    OverviewStatCard(
                        title = "Cash Due Pool",
                        value = formatInr(totalCashDue),
                        subtitle = "$blockedPartners locked (>₹300)",
                        accent = seva.success,
                        onClick = null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Supabase Status Shortcut Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, seva.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Supabase Backend & SQL Schema", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Radius ${uiState.settings.searchRadiusKm} km • Commission ${uiState.settings.commissionPercent}% (0% Spare Parts)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SupabaseStatusChip(
                        connectionState = uiState.supabaseConfig.connectionState,
                        onClick = onOpenSupabaseModal
                    )
                }
            }
        }

        // Partner Cash Commission Oversight
        item {
            SectionHeaderRow(
                title = "Partner Due Commission Balances",
                subtitle = "Partners above ₹300 are auto-locked until settled to Admin QR"
            )
        }

        items(uiState.partners.sortedByDescending { it.dueCommissionBalance }, key = { it.id }) { partner ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (partner.isAutoBlockedForCommission) 1.5.dp else 1.dp,
                    color = if (partner.isAutoBlockedForCommission) seva.danger.copy(alpha = 0.65f) else seva.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(partner.fullName, style = MaterialTheme.typography.titleSmall)
                            if (partner.isAutoBlockedForCommission) {
                                Icon(Icons.Rounded.GppBad, contentDescription = "Auto locked", tint = seva.danger, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            "${partner.categoryName} • ${if (partner.isOnline) "Online" else "Offline"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = formatInr(partner.dueCommissionBalance),
                            style = MonoAmountMedium,
                            color = if (partner.isAutoBlockedForCommission) seva.danger else MaterialTheme.colorScheme.onSurface
                        )
                        if (partner.dueCommissionBalance > 0.0) {
                            OutlinedButton(
                                onClick = { onClearDues(partner) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("admin_clear_dues_${partner.id}")
                            ) {
                                Text("Mark Paid", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Recent Cash Ledger Activity
        if (uiState.ledgerEntries.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "Recent Ledger Audit Trail")
            }
            items(uiState.ledgerEntries.take(5), key = { it.id }) { entry ->
                val isCredit = entry.entryType == LedgerEntryType.UPI_SETTLEMENT_CREDIT
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, seva.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (isCredit) seva.success else seva.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("${entry.partnerName} • ${entry.entryType.label}", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${entry.referenceNote} • ${entry.timestampLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = (if (isCredit) "-" else "+") + formatInr(entry.amountInr),
                            style = MonoAmountMedium,
                            color = if (isCredit) seva.success else seva.danger
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewStatCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val seva = LocalSevaColors.current
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, seva.cardBorder)
        ) {
            OverviewStatCardBody(title, value, subtitle, accent)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, seva.cardBorder)
        ) {
            OverviewStatCardBody(title, value, subtitle, accent)
        }
    }
}

@Composable
private fun OverviewStatCardBody(
    title: String,
    value: String,
    subtitle: String,
    accent: Color
) {
    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoAmountLarge, color = accent)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ============================================================================
// TAB 3: BOOKINGS & FORCE RESET
// ============================================================================

private enum class BookingFilter(val label: String) {
    ALL("All"),
    ACTIVE_STUCK("Active / Stuck"),
    DISPUTES("1-2★ Alerts"),
    COMPLETED("Completed")
}

@Composable
private fun LiveBookingsAndDisputesTab(
    bookings: List<Booking>,
    onForceCancelOrResetBooking: (bookingId: String, bookingCode: String, resetToOpen: Boolean) -> Unit,
    onResolveDispute: (bookingId: String, bookingCode: String) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(BookingFilter.ALL) }
    var targetResetBooking by remember { mutableStateOf<Booking?>(null) }

    val filteredBookings = remember(bookings, selectedFilter) {
        when (selectedFilter) {
            BookingFilter.ALL -> bookings
            BookingFilter.DISPUTES -> bookings.filter { it.rating != null && it.rating <= 2 }
            BookingFilter.ACTIVE_STUCK -> bookings.filter { it.isActiveForCustomer }
            BookingFilter.COMPLETED -> bookings.filter { it.status == BookingStatus.COMPLETED }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BookingFilter.entries) { filter ->
                    val count = when (filter) {
                        BookingFilter.DISPUTES -> bookings.count { it.isDisputeAlert }
                        BookingFilter.ACTIVE_STUCK -> bookings.count { it.isActiveForCustomer }
                        else -> 0
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        modifier = Modifier.testTag("booking_filter_${filter.name.lowercase()}"),
                        label = {
                            Text(if (count > 0) "${filter.label} ($count)" else filter.label)
                        }
                    )
                }
            }
        }

        if (filteredBookings.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalSevaColors.current.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = LocalSevaColors.current.success,
                            modifier = Modifier.size(34.dp)
                        )
                        Text("No bookings in this view", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        items(filteredBookings, key = { it.id }) { booking ->
            AdminBookingDisputeCard(
                booking = booking,
                onRequestForceCancelReset = { targetResetBooking = booking },
                onResolveDispute = { onResolveDispute(booking.id, booking.bookingCode) }
            )
        }
    }

    targetResetBooking?.let { booking ->
        AlertDialog(
            onDismissRequest = { targetResetBooking = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Force Cancel / Reset ${booking.bookingCode}") },
            text = {
                Text(
                    "Choose how to handle this booking for ${booking.customerName}:\n\n" +
                        "• Reset to Open Queue: Unassigns ${booking.partnerName ?: "partner"} and broadcasts back to online partners.\n" +
                        "• Force Cancel: Terminates the stuck booking immediately."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onForceCancelOrResetBooking(booking.id, booking.bookingCode, true)
                        targetResetBooking = null
                    },
                    modifier = Modifier.testTag("confirm_reset_booking_button")
                ) {
                    Text("Reset to Queue")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { targetResetBooking = null }) { Text("Dismiss") }
                    OutlinedButton(
                        onClick = {
                            onForceCancelOrResetBooking(booking.id, booking.bookingCode, false)
                            targetResetBooking = null
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("confirm_force_cancel_button")
                    ) {
                        Text("Force Cancel")
                    }
                }
            }
        )
    }
}

@Composable
private fun AdminBookingDisputeCard(
    booking: Booking,
    onRequestForceCancelReset: () -> Unit,
    onResolveDispute: () -> Unit
) {
    val seva = LocalSevaColors.current
    var showBillDetails by remember { mutableStateOf(booking.status == BookingStatus.STUCK || booking.isDisputeAlert) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_booking_card_${booking.bookingCode}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (booking.isDisputeAlert || booking.status == BookingStatus.STUCK) 1.5.dp else 1.dp,
            color = if (booking.isDisputeAlert || booking.status == BookingStatus.STUCK) seva.danger.copy(alpha = 0.65f) else seva.cardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(booking.bookingCode, style = MonoAmountMedium, color = MaterialTheme.colorScheme.primary)
                    BookingStatusPill(status = booking.status)
                }
                Text(formatInr(booking.totalBillInr), style = MonoAmountMedium)
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${booking.categoryName} • ${booking.customerName}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${booking.customerAddress} (${booking.distanceKm} km) • OTP ${booking.startOtp}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    StatusPill(
                        text = booking.paymentMethod.label,
                        containerColor = if (booking.paymentMethod == PaymentMethod.CASH) seva.warningContainer else seva.successContainer,
                        contentColor = if (booking.paymentMethod == PaymentMethod.CASH) seva.onWarningContainer else seva.onSuccessContainer
                    )
                    Text(
                        text = "Partner: ${booking.partnerName ?: "Unassigned"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1-2 Star Complaint Box
            if (booking.rating != null && booking.rating <= 2) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (booking.disputeResolved) seva.successContainer else seva.dangerContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (booking.disputeResolved) Icons.Rounded.CheckCircle else Icons.Rounded.ReportProblem,
                                    contentDescription = null,
                                    tint = if (booking.disputeResolved) seva.onSuccessContainer else seva.onDangerContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (booking.disputeResolved) "Dispute Resolved (${booking.rating}★)" else "DISPUTE ALERT • ${booking.rating}★ Complaint",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (booking.disputeResolved) seva.onSuccessContainer else seva.onDangerContainer
                                )
                            }
                            Row {
                                repeat(booking.rating) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = seva.danger, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        if (!booking.complaintNote.isNullOrBlank()) {
                            Text(
                                text = "\"${booking.complaintNote}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (booking.disputeResolved) seva.onSuccessContainer else seva.onDangerContainer
                            )
                        }
                        if (!booking.disputeResolved) {
                            OutlinedButton(
                                onClick = onResolveDispute,
                                border = BorderStroke(1.dp, seva.onDangerContainer.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = seva.onDangerContainer)
                            ) {
                                Text("Mark Resolved")
                            }
                        }
                    }
                }
            }

            // Expandable Full Itemized Bill
            Surface(
                onClick = { showBillDetails = !showBillDetails },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Full Itemized Bill", style = MaterialTheme.typography.labelMedium)
                    }
                    Icon(
                        imageVector = if (showBillDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showBillDetails) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    BillLineRow(label = "Base Charge (${booking.categoryName})", amount = booking.baseChargeInr)
                    if (booking.urgentFeeInr > 0) {
                        BillLineRow(label = "Urgent Priority Fee", amount = booking.urgentFeeInr)
                    }
                    booking.extraItems
                        .filter { it.approvalStatus == ExtraApprovalStatus.APPROVED }
                        .forEach { item ->
                            val tag = if (item.workType == ExtraWorkType.SPARE_PARTS) " [Parts • 0%]" else " [Labour]"
                            BillLineRow(label = "${item.label}$tag", amount = item.amountInr)
                        }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    BillLineRow(label = "Total Bill", amount = booking.totalBillInr, bold = true)
                    BillLineRow(
                        label = "Admin Commission (${booking.commissionPercentApplied}% on Base+Labour)",
                        amount = booking.platformCommissionInr,
                        highlightColor = MaterialTheme.colorScheme.secondary
                    )
                    BillLineRow(
                        label = "Partner Net Earning",
                        amount = booking.partnerNetEarningInr,
                        highlightColor = seva.success
                    )
                }
            }

            if (booking.isActiveForCustomer) {
                Button(
                    onClick = onRequestForceCancelReset,
                    colors = ButtonDefaults.buttonColors(containerColor = seva.danger, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("force_cancel_reset_${booking.bookingCode}")
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Force Cancel / Reset Booking")
                }
            }
        }
    }
}

@Composable
private fun BillLineRow(
    label: String,
    amount: Double,
    bold: Boolean = false,
    highlightColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatInr(amount),
            style = MonoAmountMedium.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium),
            color = highlightColor
        )
    }
}
