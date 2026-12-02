package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Partner
import com.example.data.ServiceCategory
import com.example.data.SupabaseConfig
import com.example.ui.components.KycStatusPill
import com.example.ui.components.SupabaseStatusChip
import com.example.ui.components.formatInr
import com.example.ui.theme.LocalSevaColors

// ============================================================================
// 1. CLEAN WELCOME SCREEN (2 BIG SELECTION BOXES + DISCREET ADMIN LINK)
// ============================================================================

@Composable
fun WelcomeScreen(
    supabaseConfig: SupabaseConfig,
    onSelectCustomer: () -> Unit,
    onSelectPartner: () -> Unit,
    onOpenAdminPortal: () -> Unit,
    onOpenSupabaseModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seva = LocalSevaColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Utility Row (Discreet Supabase Setup chip)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SupabaseStatusChip(
                    connectionState = supabaseConfig.connectionState,
                    onClick = onOpenSupabaseModal,
                    modifier = Modifier.testTag("welcome_supabase_chip")
                )
            }

            // Welcoming Brand Header Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(seva.headerDeep, seva.headerDeepAccent)
                        )
                    )
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_sevadesk_mark),
                            contentDescription = "HelpRide emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "HelpRide",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Fast Local Help & Services",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFFCD34D)
                            )
                        }
                    }
                    Text(
                        text = "Instant verified mechanics, student helpers & local technicians — transparent bills, Start OTP safety, and zero Email OTP delays.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.84f)
                    )
                }
            }

            Text(
                text = "Choose how you want to continue",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Big Selection Box 1: Customer
            RoleSelectionBox(
                title = "Book a Service | सेवा बुक करें",
                subtitle = "Get verified mechanics & helpers at your doorstep",
                badgeText = "Instant Login • No Email OTP",
                icon = Icons.Rounded.Build,
                accentColor = MaterialTheme.colorScheme.primary,
                accentContainer = MaterialTheme.colorScheme.primaryContainer,
                onClick = onSelectCustomer,
                modifier = Modifier.testTag("welcome_customer_box")
            )

            // Big Selection Box 2: Service Partner
            RoleSelectionBox(
                title = "Join as a Service Partner | सर्विस पार्टनर बनें",
                subtitle = "Register your skills, accept jobs, and earn daily",
                badgeText = "0% Commission on Spare Parts • Daily Payouts",
                icon = Icons.Rounded.Engineering,
                accentColor = MaterialTheme.colorScheme.secondary,
                accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                onClick = onSelectPartner,
                modifier = Modifier.testTag("welcome_partner_box")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Discreet Admin Portal Link at the very bottom
            HorizontalDivider(color = seva.cardBorder.copy(alpha = 0.6f))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TextButton(
                    onClick = onOpenAdminPortal,
                    modifier = Modifier.testTag("welcome_admin_portal_link")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Admin Portal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleSelectionBox(
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    accentContainer: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seva = LocalSevaColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, seva.cardBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = accentColor
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentContainer.copy(alpha = 0.55f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

// ============================================================================
// 2. INSTANT CUSTOMER LOGIN / SIGNUP (NO EMAIL OTP)
// ============================================================================

@Composable
fun CustomerAuthScreen(
    onLogin: (contact: String, password: String, onError: (String) -> Unit) -> Unit,
    onSignup: (fullName: String, contact: String, password: String, onError: (String) -> Unit) -> Unit,
    onDemoQuickEnter: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Login, 1 = Sign Up
    var fullName by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("customer_auth_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Column {
                    Text("Customer Portal", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Direct Email/Mobile + Password (No Email OTP)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, LocalSevaColors.current.cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0; errorMessage = null },
                            text = { Text("Instant Login") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1; errorMessage = null },
                            text = { Text("Create Account") }
                        )
                    }

                    if (selectedTab == 1) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; errorMessage = null },
                            label = { Text("Full Name") },
                            placeholder = { Text("e.g. Riya Malhotra") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("customer_signup_name")
                        )
                    }

                    OutlinedTextField(
                        value = contact,
                        onValueChange = { contact = it; errorMessage = null },
                        label = { Text("Email or Mobile Number") },
                        placeholder = { Text("you@example.com or 98XXXXXXXX") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("customer_auth_contact")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMessage = null },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("customer_auth_password")
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            if (selectedTab == 0) {
                                onLogin(contact, password) { errorMessage = it }
                            } else {
                                onSignup(fullName, contact, password) { errorMessage = it }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("customer_auth_submit")
                    ) {
                        Text(if (selectedTab == 0) "Login to Book Service" else "Sign Up & Continue")
                    }

                    OutlinedButton(
                        onClick = onDemoQuickEnter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("customer_demo_instant_enter")
                    ) {
                        Text("Continue as Demo Customer (Riya)")
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. SERVICE PARTNER SIGNUP (KYC DOCS) & INSTANT LOGIN
// ============================================================================

@Composable
fun PartnerAuthScreen(
    categories: List<ServiceCategory>,
    existingPartners: List<Partner>,
    onRegisterPartner: (
        fullName: String,
        email: String,
        phone: String,
        isStudent: Boolean,
        collegeName: String,
        categoryName: String,
        aadhaarLast4: String,
        aadhaarUri: String?,
        collegeIdUri: String?,
        selfieUri: String?,
        onError: (String) -> Unit
    ) -> Unit,
    onLoginExistingPartner: (partnerId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Register Partner, 1 = Partner Login
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull()?.name ?: "Auto Mechanic") }
    var isStudent by remember { mutableStateOf(true) }
    var collegeName by remember { mutableStateOf("") }
    var aadhaarLast4 by remember { mutableStateOf("") }
    var aadhaarUri by remember { mutableStateOf<String?>(null) }
    var collegeIdUri by remember { mutableStateOf<String?>(null) }
    var selfieUri by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val aadhaarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) aadhaarUri = uri.toString()
    }
    val collegePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) collegeIdUri = uri.toString()
    }
    val selfiePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selfieUri = uri.toString()
    }

    val seva = LocalSevaColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("partner_auth_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Column {
                    Text("Service Partner Portal", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Register with KYC or sign in to your partner account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0; errorMessage = null },
                    modifier = Modifier.testTag("partner_tab_signup"),
                    text = { Text("Partner Signup") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; errorMessage = null },
                    modifier = Modifier.testTag("partner_tab_login"),
                    text = { Text("Partner Login") }
                )
            }

            if (selectedTab == 0) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, seva.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; errorMessage = null },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("partner_signup_name")
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it; errorMessage = null },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("+91 98XXXXXXXX") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth().testTag("partner_signup_phone")
                        )

                        Text("Select Primary Skill Category", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(categories, key = { it.id }) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat.name,
                                    onClick = { selectedCategory = cat.name },
                                    label = { Text(cat.name) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("I am a College Student", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Attach College ID for verified student helper badge",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = isStudent, onCheckedChange = { isStudent = it })
                        }

                        if (isStudent) {
                            OutlinedTextField(
                                value = collegeName,
                                onValueChange = { collegeName = it },
                                label = { Text("College / University Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = aadhaarLast4,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) aadhaarLast4 = it },
                            label = { Text("Aadhaar Number (Last 4 Digits)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Upload Verification Documents", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KycUploadChipButton(
                                label = "Aadhaar",
                                uploaded = aadhaarUri != null,
                                icon = Icons.Rounded.Badge,
                                onClick = {
                                    aadhaarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (isStudent) {
                                KycUploadChipButton(
                                    label = "College ID",
                                    uploaded = collegeIdUri != null,
                                    icon = Icons.Rounded.School,
                                    onClick = {
                                        collegePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            KycUploadChipButton(
                                label = "Live Selfie",
                                uploaded = selfieUri != null,
                                icon = Icons.Rounded.Face,
                                onClick = {
                                    selfiePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                onRegisterPartner(
                                    fullName, email, phone, isStudent, collegeName,
                                    selectedCategory, aadhaarLast4, aadhaarUri, collegeIdUri, selfieUri
                                ) { errorMessage = it }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("partner_signup_submit")
                        ) {
                            Text("Submit KYC & Open Partner Dashboard")
                        }
                    }
                }
            } else {
                // Existing Partner Instant Login Selector
                Text(
                    text = "Select a registered Partner account to enter the Partner Dashboard immediately:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                existingPartners.forEach { partner ->
                    Surface(
                        onClick = { onLoginExistingPartner(partner.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("partner_quick_login_${partner.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, seva.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(partner.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${partner.categoryName} • ${partner.phone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Cash Due: ${formatInr(partner.dueCommissionBalance)}" +
                                        if (partner.isAutoBlockedForCommission) " (Auto-Locked >₹300)" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (partner.isAutoBlockedForCommission) seva.danger else MaterialTheme.colorScheme.primary
                                )
                            }
                            KycStatusPill(status = partner.kycStatus)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KycUploadChipButton(
    label: String,
    uploaded: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seva = LocalSevaColors.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (uploaded) seva.successContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, if (uploaded) seva.success else seva.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (uploaded) Icons.Rounded.CheckCircle else icon,
                contentDescription = label,
                tint = if (uploaded) seva.success else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = if (uploaded) "$label ✓" else label,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                color = if (uploaded) seva.onSuccessContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
