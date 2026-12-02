package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.KycStatus
import com.example.data.MAX_SEARCH_RADIUS_KM
import com.example.data.MIN_SEARCH_RADIUS_KM
import com.example.data.Partner
import com.example.data.PlatformSettings
import com.example.data.ServiceCategory
import com.example.data.SupabaseConfig
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.HybridAssetImage
import com.example.ui.components.KycStatusPill
import com.example.ui.components.SupabaseStatusChip
import com.example.ui.components.formatInr
import com.example.ui.theme.LocalSevaColors
import com.example.ui.theme.MonoAmountMedium
import kotlin.math.roundToInt

// ============================================================================
// 1. VERIFICATION QUEUE TAB + FULL-SCREEN DOCUMENT INSPECTOR
// ============================================================================

@Composable
fun VerificationQueueTab(
    partners: List<Partner>,
    onApprovePartner: (partnerId: String, partnerName: String) -> Unit,
    onRejectPartner: (partnerId: String, partnerName: String, reason: String) -> Unit
) {
    var statusFilter by remember { mutableStateOf<KycStatus?>(KycStatus.PENDING) }
    var inspectingPartner by remember { mutableStateOf<Pair<Partner, Int>?>(null) }

    val visiblePartners = remember(partners, statusFilter) {
        if (statusFilter == null) partners else partners.filter { it.kycStatus == statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == KycStatus.PENDING,
                        onClick = { statusFilter = KycStatus.PENDING },
                        modifier = Modifier.testTag("kyc_filter_pending"),
                        label = { Text("Pending (${partners.count { it.kycStatus == KycStatus.PENDING }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == KycStatus.APPROVED,
                        onClick = { statusFilter = KycStatus.APPROVED },
                        modifier = Modifier.testTag("kyc_filter_approved"),
                        label = { Text("Verified (${partners.count { it.kycStatus == KycStatus.APPROVED }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == KycStatus.REJECTED,
                        onClick = { statusFilter = KycStatus.REJECTED },
                        modifier = Modifier.testTag("kyc_filter_rejected"),
                        label = { Text("Rejected (${partners.count { it.kycStatus == KycStatus.REJECTED }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        modifier = Modifier.testTag("kyc_filter_all"),
                        label = { Text("All (${partners.size})") }
                    )
                }
            }
        }

        if (visiblePartners.isEmpty()) {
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
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = LocalSevaColors.current.success,
                            modifier = Modifier.size(34.dp)
                        )
                        Text("Verification Queue Clear", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "No partner KYC submissions in this filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(visiblePartners, key = { it.id }) { partner ->
            KycPartnerReviewCard(
                partner = partner,
                onInspectDocument = { docIndex -> inspectingPartner = partner to docIndex },
                onApprove = { onApprovePartner(partner.id, partner.fullName) },
                onReject = { reason -> onRejectPartner(partner.id, partner.fullName, reason) }
            )
        }
    }

    inspectingPartner?.let { (partner, initialTab) ->
        FullScreenKycViewerDialog(
            partner = partner,
            initialDocTab = initialTab,
            onApprove = {
                onApprovePartner(partner.id, partner.fullName)
                inspectingPartner = null
            },
            onReject = { reason ->
                onRejectPartner(partner.id, partner.fullName, reason)
                inspectingPartner = null
            },
            onDismiss = { inspectingPartner = null }
        )
    }
}

@Composable
private fun KycPartnerReviewCard(
    partner: Partner,
    onInspectDocument: (docIndex: Int) -> Unit,
    onApprove: () -> Unit,
    onReject: (String) -> Unit
) {
    val seva = LocalSevaColors.current
    var showRejectDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kyc_card_${partner.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, seva.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(partner.fullName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${partner.collegeName} • ${partner.categoryName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${partner.phone} • Aadhaar: ${partner.aadhaarMasked} • ${partner.submittedAtLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                KycStatusPill(status = partner.kycStatus)
            }

            // 3 Document Preview Thumbnails: Aadhaar, College ID, Live Selfie
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KycThumbnailTile(
                    label = "Aadhaar",
                    uriOrUrl = partner.aadhaarDoc.remoteOrLocalUri,
                    fallbackResId = partner.aadhaarDoc.fallbackResId,
                    onClick = { onInspectDocument(0) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kyc_thumb_aadhaar_${partner.id}")
                )
                if (partner.collegeIdDoc != null) {
                    KycThumbnailTile(
                        label = "College ID",
                        uriOrUrl = partner.collegeIdDoc.remoteOrLocalUri,
                        fallbackResId = partner.collegeIdDoc.fallbackResId,
                        onClick = { onInspectDocument(1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kyc_thumb_college_${partner.id}")
                    )
                }
                KycThumbnailTile(
                    label = "Live Selfie",
                    uriOrUrl = partner.liveSelfieDoc.remoteOrLocalUri,
                    fallbackResId = partner.liveSelfieDoc.fallbackResId,
                    onClick = { onInspectDocument(2) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kyc_thumb_selfie_${partner.id}")
                )
            }

            if (!partner.rejectionReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = seva.dangerContainer
                ) {
                    Text(
                        text = "Blocked reason: ${partner.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = seva.onDangerContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showRejectDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = seva.danger),
                    border = BorderStroke(1.dp, seva.danger.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kyc_reject_${partner.id}")
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reject / Block")
                }
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = seva.success, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kyc_approve_${partner.id}")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve")
                }
            }
        }
    }

    if (showRejectDialog) {
        RejectReasonDialog(
            partnerName = partner.fullName,
            onConfirm = { reason ->
                showRejectDialog = false
                onReject(reason)
            },
            onDismiss = { showRejectDialog = false }
        )
    }
}

@Composable
private fun KycThumbnailTile(
    label: String,
    uriOrUrl: String?,
    fallbackResId: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.15f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            HybridAssetImage(
                uriOrUrl = uriOrUrl,
                fallbackResId = fallbackResId,
                contentDescription = "$label document preview",
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp),
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "Inspect full screen",
                    tint = Color.White,
                    modifier = Modifier
                        .padding(3.dp)
                        .size(14.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun FullScreenKycViewerDialog(
    partner: Partner,
    initialDocTab: Int,
    onApprove: () -> Unit,
    onReject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedDoc by remember { mutableIntStateOf(initialDocTab.coerceIn(0, 2)) }
    var showRejectDialog by remember { mutableStateOf(false) }
    val seva = LocalSevaColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color(0xFF0A0F1D)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = partner.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${partner.collegeName} • Aadhaar ${partner.aadhaarMasked}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_fullscreen_kyc_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = Color.White
                        )
                    }
                }

                // 3-Document Switcher Tabs
                TabRow(
                    selectedTabIndex = selectedDoc,
                    containerColor = Color(0xFF141B30),
                    contentColor = Color.White
                ) {
                    Tab(
                        selected = selectedDoc == 0,
                        onClick = { selectedDoc = 0 },
                        text = { Text("Aadhaar") },
                        icon = { Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedDoc == 1,
                        onClick = { selectedDoc = 1 },
                        text = { Text("College ID") },
                        icon = { Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedDoc == 2,
                        onClick = { selectedDoc = 2 },
                        text = { Text("Live Selfie") },
                        icon = { Icon(Icons.Rounded.Face, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                // Full-screen Document Canvas
                val activeAsset = when (selectedDoc) {
                    0 -> partner.aadhaarDoc
                    1 -> partner.collegeIdDoc ?: partner.aadhaarDoc
                    else -> partner.liveSelfieDoc
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HybridAssetImage(
                        uriOrUrl = activeAsset.remoteOrLocalUri,
                        fallbackResId = activeAsset.fallbackResId,
                        contentDescription = stringResource(R.string.cd_kyc_document),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                // Bottom Decision Bar
                Surface(color = Color(0xFF141B30)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { showRejectDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = seva.danger,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("fullscreen_kyc_reject_button")
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Reject / Block")
                        }
                        Button(
                            onClick = onApprove,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = seva.success,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("fullscreen_kyc_approve_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Approve Partner")
                        }
                    }
                }
            }
        }
    }

    if (showRejectDialog) {
        RejectReasonDialog(
            partnerName = partner.fullName,
            onConfirm = { reason ->
                showRejectDialog = false
                onReject(reason)
            },
            onDismiss = { showRejectDialog = false }
        )
    }
}

@Composable
private fun RejectReasonDialog(
    partnerName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("Blurry Aadhaar / College ID mismatch") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reject / Block $partnerName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Provide a reason for rejecting or blocking this partner:")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Reject / Block")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ============================================================================
// 2. PLATFORM SETTINGS TAB (ADMIN PIN, UPI QR, COMMISSION %, RADIUS, CATEGORIES)
// ============================================================================

@Composable
fun PlatformSettingsTab(
    settings: PlatformSettings,
    categories: List<ServiceCategory>,
    supabaseConfig: SupabaseConfig,
    onUpdateAdminPin: (currentPin: String, newPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onUpdateBankUpiSettings: (upiId: String, accountLabel: String, qrUri: String?) -> Unit,
    onUpdateCommissionPercent: (Int) -> Unit,
    onUpdateSearchRadius: (Int) -> Unit,
    onAddCategory: (String, Double, String, String) -> Unit,
    onEditCategory: (String, String, Double) -> Unit,
    onRemoveCategory: (String, String) -> Unit,
    onOpenSupabaseModal: () -> Unit
) {
    val seva = LocalSevaColors.current
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ServiceCategory?>(null) }
    var upiIdInput by remember(settings.bankUpiId) { mutableStateOf(settings.bankUpiId) }
    var accountLabelInput by remember(settings.bankAccountLabel) { mutableStateOf(settings.bankAccountLabel) }
    var commissionSlider by remember(settings.commissionPercent) { mutableFloatStateOf(settings.commissionPercent.toFloat()) }
    var radiusSlider by remember(settings.searchRadiusKm) { mutableFloatStateOf(settings.searchRadiusKm.toFloat()) }

    // Zero-permission Android Photo Picker for Admin Bank UPI QR Code
    val qrPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateBankUpiSettings(upiIdInput, accountLabelInput, uri.toString())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Card 1: Supabase Backend & Editable Admin PIN
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, seva.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Security & Backend", style = MaterialTheme.typography.titleMedium)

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
                                imageVector = Icons.Rounded.Pin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Admin 4-Digit PIN", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Update owner dashboard PIN anytime",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showChangePinDialog = true },
                            modifier = Modifier.testTag("change_admin_pin_button")
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Change PIN")
                        }
                    }

                    HorizontalDivider()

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
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Supabase Connection & SQL", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    supabaseConfig.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        SupabaseStatusChip(
                            connectionState = supabaseConfig.connectionState,
                            onClick = onOpenSupabaseModal,
                            modifier = Modifier.testTag("settings_open_supabase_button")
                        )
                    }
                }
            }
        }

        // Card 2: Single Main Bank UPI QR Code
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, seva.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Main Bank UPI QR Code", style = MaterialTheme.typography.titleMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(112.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, seva.cardBorder)
                        ) {
                            HybridAssetImage(
                                uriOrUrl = settings.bankUpiQrUri,
                                fallbackResId = settings.fallbackUpiQrResId,
                                contentDescription = stringResource(R.string.cd_upi_qr),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Shown to Customers for UPI payments and to Partners settling Cash Commission balances.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    qrPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("upload_upi_qr_button")
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload / Update QR")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = upiIdInput,
                        onValueChange = { upiIdInput = it },
                        label = { Text("Merchant Bank UPI ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = accountLabelInput,
                        onValueChange = { accountLabelInput = it },
                        label = { Text("Beneficiary Account Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onUpdateBankUpiSettings(upiIdInput, accountLabelInput, settings.bankUpiQrUri) },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("save_upi_details_button")
                    ) {
                        Text("Save UPI Details")
                    }
                }
            }
        }

        // Card 3: Commission Percentage (Default 10%) & Search Radius (5 km - 15 km)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, seva.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Commission & Coverage Rules", style = MaterialTheme.typography.titleMedium)

                    // Commission %
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Platform Commission %", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${commissionSlider.roundToInt()}%",
                                style = MonoAmountMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = commissionSlider,
                            onValueChange = {
                                commissionSlider = it
                                onUpdateCommissionPercent(it.roundToInt())
                            },
                            valueRange = 1f..35f,
                            steps = 33,
                            modifier = Modifier.testTag("commission_percent_slider")
                        )
                        Text(
                            text = "On a ₹1,000 Cash job, ₹${commissionSlider.roundToInt() * 10} is auto-added to Partner's Due Commission Balance (auto-blocked above ₹300).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider()

                    // Search Radius (5 km to 15 km)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Radar,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Partner Search Radius", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "${radiusSlider.roundToInt()} km",
                                style = MonoAmountMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = radiusSlider,
                            onValueChange = {
                                radiusSlider = it
                                onUpdateSearchRadius(it.roundToInt())
                            },
                            valueRange = MIN_SEARCH_RADIUS_KM.toFloat()..MAX_SEARCH_RADIUS_KM.toFloat(),
                            steps = (MAX_SEARCH_RADIUS_KM - MIN_SEARCH_RADIUS_KM) - 1,
                            modifier = Modifier.testTag("search_radius_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("5 km (Campus Tight)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("15 km (City Wide)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Card 4: Service Categories & Base Charges
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Service Categories & Base Charges", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${categories.size} active categories synced to Customer Hub",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddCategoryDialog = true },
                    modifier = Modifier.testTag("add_category_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        items(categories, key = { it.id }) { category ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, seva.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryIconBadge(iconKey = category.iconKey)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(category.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Base Charge: ${formatInr(category.baseChargeInr)}",
                            style = MonoAmountMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { editingCategory = category },
                        modifier = Modifier.testTag("edit_category_${category.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_category)
                        )
                    }
                    IconButton(
                        onClick = { onRemoveCategory(category.id, category.name) },
                        modifier = Modifier.testTag("delete_category_${category.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_category),
                            tint = seva.danger
                        )
                    }
                }
            }
        }
    }

    if (showChangePinDialog) {
        ChangeAdminPinDialog(
            onUpdatePin = onUpdateAdminPin,
            onDismiss = { showChangePinDialog = false }
        )
    }

    if (showAddCategoryDialog) {
        AddOrEditCategoryDialog(
            existing = null,
            onSave = { name, charge, desc, iconKey ->
                onAddCategory(name, charge, desc, iconKey)
                showAddCategoryDialog = false
            },
            onDismiss = { showAddCategoryDialog = false }
        )
    }

    editingCategory?.let { cat ->
        AddOrEditCategoryDialog(
            existing = cat,
            onSave = { name, charge, _, _ ->
                onEditCategory(cat.id, name, charge)
                editingCategory = null
            },
            onDismiss = { editingCategory = null }
        )
    }
}

@Composable
private fun ChangeAdminPinDialog(
    onUpdatePin: (currentPin: String, newPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change 4-Digit Admin PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) currentPin = it },
                    label = { Text("Current 4-Digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("current_pin_input")
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("New 4-Digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("new_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("confirm_new_pin_input")
                )
                if (feedback != null) {
                    Text(
                        text = feedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length != 4) {
                        feedback = "New PIN must be 4 digits."
                        return@Button
                    }
                    if (newPin != confirmPin) {
                        feedback = "New PIN and confirmation do not match."
                        return@Button
                    }
                    onUpdatePin(currentPin, newPin) { ok, msg ->
                        if (ok) onDismiss() else feedback = msg
                    }
                },
                modifier = Modifier.testTag("save_new_pin_button")
            ) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddOrEditCategoryDialog(
    existing: ServiceCategory?,
    onSave: (name: String, baseCharge: Double, description: String, iconKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var chargeText by remember { mutableStateOf(existing?.baseChargeInr?.toInt()?.toString() ?: "299") }
    var description by remember { mutableStateOf(existing?.description ?: "Verified student & technician visit") }
    var selectedIcon by remember { mutableStateOf(existing?.iconKey ?: "build") }
    val iconChoices = listOf("build", "bolt", "ac", "plumbing", "laptop", "cleaning", "local_shipping", "school")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Service Category" else "Edit Base Charge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Home Cleaning") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("category_name_input")
                )
                OutlinedTextField(
                    value = chargeText,
                    onValueChange = { chargeText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Base Visit Charge (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("category_charge_input")
                )
                if (existing == null) {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Short Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(iconChoices) { key ->
                            FilterChip(
                                selected = selectedIcon == key,
                                onClick = { selectedIcon = key },
                                label = { Text(key.replace("_", " ")) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = chargeText.toDoubleOrNull() ?: 0.0
                    onSave(name, parsed, description, selectedIcon)
                },
                modifier = Modifier.testTag("save_category_dialog_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
