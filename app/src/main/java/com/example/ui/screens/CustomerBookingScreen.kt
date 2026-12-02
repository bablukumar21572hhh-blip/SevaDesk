package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.ExtraApprovalStatus
import com.example.data.ExtraWorkType
import com.example.data.PaymentMethod
import com.example.data.PlatformSettings
import com.example.data.ServiceCategory
import com.example.data.URGENT_DISPATCH_FEE_INR
import com.example.ui.SevaDeskUiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.HybridAssetImage
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.theme.LocalSevaColors
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium
import java.util.Locale

@Composable
fun CustomerBookingScreen(
    uiState: SevaDeskUiState,
    onRequestServiceNow: (ServiceCategory, address: String, isUrgent: Boolean, PaymentMethod) -> Unit,
    onRespondToExtraItem: (bookingId: String, itemId: String, approved: Boolean) -> Unit,
    onCancelActiveBooking: (bookingId: String, bookingCode: String) -> Unit,
    onCompleteCheckout: (bookingId: String, PaymentMethod, ratingStars: Int, reviewNote: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val seva = LocalSevaColors.current

    var gpsAddress by remember { mutableStateOf("Sector 14 Gate 2, Near Metro Pillar 48") }
    var gpsStatusLabel by remember { mutableStateOf("GPS Ready • Tap icon to detect live location") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember(uiState.categories) {
        mutableStateOf(uiState.categories.firstOrNull()?.id ?: "")
    }
    var isUrgent by remember { mutableStateOf(false) }
    var preferredPayment by remember { mutableStateOf(PaymentMethod.UPI_ADMIN_QR) }
    var checkoutBooking by remember { mutableStateOf<Booking?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val coords = readLastKnownCoordinates(context)
            if (coords != null) {
                gpsAddress = "Live GPS (${coords.first}, ${coords.second})"
                gpsStatusLabel = "Live GPS locked • Within ${uiState.settings.searchRadiusKm} km zone"
            } else {
                gpsStatusLabel = "GPS enabled • Using current street address"
            }
        } else {
            gpsStatusLabel = "Location permission denied • Enter address manually"
        }
    }

    fun detectLiveGps() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            val coords = readLastKnownCoordinates(context)
            if (coords != null) {
                gpsAddress = "Live GPS (${coords.first}, ${coords.second})"
                gpsStatusLabel = "Live GPS locked • Within ${uiState.settings.searchRadiusKm} km zone"
            } else {
                gpsStatusLabel = "Live GPS active • Address confirmed"
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val filteredCategories = remember(uiState.categories, searchQuery) {
        if (searchQuery.isBlank()) uiState.categories
        else uiState.categories.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
        }
    }

    val selectedCategory = uiState.categories.find { it.id == selectedCategoryId }
        ?: filteredCategories.firstOrNull()
        ?: uiState.categories.firstOrNull()

    val customerName = uiState.loggedInCustomer?.fullName ?: "Riya Malhotra"
    val activeBooking = remember(uiState.bookings, customerName) {
        uiState.bookings.firstOrNull {
            it.isActiveForCustomer && it.customerName.equals(customerName, ignoreCase = true)
        } ?: uiState.bookings.firstOrNull { it.isActiveForCustomer }
    }

    val estimatedTotal = (selectedCategory?.baseChargeInr ?: 0.0) + if (isUrgent) URGENT_DISPATCH_FEE_INR else 0.0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live GPS Location Bar
        item {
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = null,
                                tint = seva.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = gpsStatusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = seva.success
                            )
                        }
                        TextButton(
                            onClick = { detectLiveGps() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("customer_detect_gps_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Detect GPS", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedTextField(
                        value = gpsAddress,
                        onValueChange = { gpsAddress = it },
                        label = { Text("Doorstep Location") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_location_input")
                    )
                }
            }
        }

        // 2. Active Job Box (Partner Name, Call, Cancel, 4-digit Start OTP, Live Approve Extra Item, Checkout)
        if (activeBooking != null) {
            item {
                ActiveCustomerJobCard(
                    booking = activeBooking,
                    onCallPartner = { phone ->
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                        runCatching { context.startActivity(dialIntent) }
                    },
                    onCancel = { onCancelActiveBooking(activeBooking.id, activeBooking.bookingCode) },
                    onRespondExtra = { itemId, approved ->
                        onRespondToExtraItem(activeBooking.id, itemId, approved)
                    },
                    onOpenCheckout = { checkoutBooking = activeBooking }
                )
            }
        }

        // 3. Search Box
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Auto Mechanic, Student Helper...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_search_input")
            )
        }

        // 4. Service Category Cards (Auto Mechanic ₹100, Student Helper ₹200, ...)
        item {
            SectionHeaderRow(
                title = "Select Service Category",
                subtitle = "Verified partners within ${uiState.settings.searchRadiusKm} km"
            )
        }

        items(filteredCategories, key = { it.id }) { category ->
            val isSelected = selectedCategory?.id == category.id
            Surface(
                onClick = { selectedCategoryId = category.id },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_category_card_${category.id}"),
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else seva.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryIconBadge(iconKey = category.iconKey)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(category.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatInr(category.baseChargeInr),
                            style = MonoAmountMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isSelected) "Selected" else "Base",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) seva.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 5. Optional 'Urgent +₹50' Toggle & Payment Preference
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (isUrgent) seva.warningContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isUrgent) seva.warning else seva.cardBorder)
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
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = seva.warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Urgent Priority Dispatch (+₹50)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Instant alert to closest available partner",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isUrgent,
                            onCheckedChange = { isUrgent = it },
                            modifier = Modifier.testTag("customer_urgent_toggle")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferredPayment == PaymentMethod.UPI_ADMIN_QR,
                            onClick = { preferredPayment = PaymentMethod.UPI_ADMIN_QR },
                            label = { Text("Admin UPI QR") }
                        )
                        FilterChip(
                            selected = preferredPayment == PaymentMethod.CASH,
                            onClick = { preferredPayment = PaymentMethod.CASH },
                            label = { Text("Cash After Service") }
                        )
                    }
                }
            }
        }

        // 6. Big 'Request Now' Button
        item {
            Button(
                onClick = {
                    selectedCategory?.let { cat ->
                        onRequestServiceNow(cat, gpsAddress, isUrgent, preferredPayment)
                    }
                },
                enabled = selectedCategory != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("customer_request_now_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (selectedCategory != null) {
                        "Request Now • ${formatInr(estimatedTotal)}"
                    } else {
                        "Request Now"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    checkoutBooking?.let { booking ->
        CustomerCheckoutDialog(
            booking = booking,
            settings = uiState.settings,
            onConfirmCheckout = { method, stars, note ->
                onCompleteCheckout(booking.id, method, stars, note)
                checkoutBooking = null
            },
            onDismiss = { checkoutBooking = null }
        )
    }
}

@Composable
private fun ActiveCustomerJobCard(
    booking: Booking,
    onCallPartner: (String) -> Unit,
    onCancel: () -> Unit,
    onRespondExtra: (itemId: String, approved: Boolean) -> Unit,
    onOpenCheckout: () -> Unit
) {
    val seva = LocalSevaColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_active_job_box"),
        shape = RoundedCornerShape(20.dp),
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
                        text = "ACTIVE JOB • ${booking.bookingCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = booking.categoryName,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                BookingStatusPill(status = booking.status)
            }

            // Partner Info + Call + Cancel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = booking.partnerName ?: "Finding nearest verified partner...",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (booking.partnerPhone != null) booking.partnerPhone else "Alert ringing on nearby partner phones",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (booking.partnerPhone != null) {
                        OutlinedButton(
                            onClick = { onCallPartner(booking.partnerPhone) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("customer_call_partner_button")
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Call")
                        }
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = seva.danger),
                        border = BorderStroke(1.dp, seva.danger.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("customer_cancel_job_button")
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel")
                    }
                }
            }

            // Prominent 4-Digit Start OTP Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (booking.otpVerified) "START OTP VERIFIED" else "4-DIGIT START OTP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (booking.otpVerified) "Work is now in progress" else "Share this code with partner to start work",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Text(
                        text = booking.startOtp,
                        style = MonoAmountLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("customer_start_otp_text")
                    )
                }
            }

            // Live Extra Work Approval Queue
            if (booking.extraItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Extra Items & Approvals",
                        style = MaterialTheme.typography.titleSmall
                    )
                    booking.extraItems.forEach { item ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = when (item.approvalStatus) {
                                ExtraApprovalStatus.PENDING -> seva.warningContainer.copy(alpha = 0.55f)
                                ExtraApprovalStatus.APPROVED -> seva.successContainer.copy(alpha = 0.45f)
                                ExtraApprovalStatus.DECLINED -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(1.dp, seva.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.label, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = if (item.workType == ExtraWorkType.SPARE_PARTS) "Spare Parts • 0% Platform Fee" else "Extra Labour",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(formatInr(item.amountInr), style = MonoAmountMedium)
                                }

                                if (item.approvalStatus == ExtraApprovalStatus.PENDING) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onRespondExtra(item.id, false) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("decline_extra_${item.id}")
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Decline")
                                        }
                                        Button(
                                            onClick = { onRespondExtra(item.id, true) },
                                            colors = ButtonDefaults.buttonColors(containerColor = seva.success, contentColor = Color.White),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("approve_extra_${item.id}")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Approve Extra")
                                        }
                                    }
                                } else {
                                    StatusPill(
                                        text = item.approvalStatus.label,
                                        containerColor = if (item.approvalStatus == ExtraApprovalStatus.APPROVED) seva.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (item.approvalStatus == ExtraApprovalStatus.APPROVED) seva.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Current Bill Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatInr(booking.totalBillInr), style = MonoAmountLarge, color = MaterialTheme.colorScheme.primary)
                }
                Button(
                    onClick = onOpenCheckout,
                    enabled = booking.partnerId != null,
                    colors = ButtonDefaults.buttonColors(containerColor = seva.success, contentColor = Color.White),
                    modifier = Modifier.testTag("customer_open_checkout_button")
                ) {
                    Icon(Icons.Rounded.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pay & Rate")
                }
            }
        }
    }
}

@Composable
private fun CustomerCheckoutDialog(
    booking: Booking,
    settings: PlatformSettings,
    onConfirmCheckout: (PaymentMethod, stars: Int, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI_ADMIN_QR) }
    var ratingStars by remember { mutableIntStateOf(5) }
    var reviewNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Final Checkout • ${formatInr(booking.totalBillInr)}") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = paymentMethod == PaymentMethod.UPI_ADMIN_QR,
                        onClick = { paymentMethod = PaymentMethod.UPI_ADMIN_QR },
                        label = { Text("Single Admin UPI QR") }
                    )
                    FilterChip(
                        selected = paymentMethod == PaymentMethod.CASH,
                        onClick = { paymentMethod = PaymentMethod.CASH },
                        label = { Text("Pay Cash") }
                    )
                }

                if (paymentMethod == PaymentMethod.UPI_ADMIN_QR) {
                    Surface(
                        modifier = Modifier.size(152.dp),
                        shape = RoundedCornerShape(14.dp),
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
                        text = "${settings.bankAccountLabel} • ${settings.bankUpiId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = "Hand ${formatInr(booking.totalBillInr)} Cash directly to ${booking.partnerName ?: "Partner"}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                Text("Rate Your Experience (1-2★ alerts Admin)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.Center) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { ratingStars = star }) {
                            Icon(
                                imageVector = if (star <= ratingStars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "$star stars",
                                tint = if (ratingStars <= 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = reviewNote,
                    onValueChange = { reviewNote = it },
                    label = { Text("Review / Complaint (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCheckout(paymentMethod, ratingStars, reviewNote) },
                modifier = Modifier.testTag("customer_confirm_checkout_button")
            ) {
                Text("Complete ${formatInr(booking.totalBillInr)}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@SuppressLint("MissingPermission")
private fun readLastKnownCoordinates(context: Context): Pair<String, String>? {
    return runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = lm.getProviders(true)
        var best: android.location.Location? = null
        for (p in providers) {
            val loc = lm.getLastKnownLocation(p) ?: continue
            if (best == null || loc.accuracy < best.accuracy) {
                best = loc
            }
        }
        best?.let {
            String.format(Locale.US, "%.4f", it.latitude) to String.format(Locale.US, "%.4f", it.longitude)
        }
    }.getOrNull()
}
