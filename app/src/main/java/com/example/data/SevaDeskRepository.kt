package com.example.data

import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class RepositorySnapshot(
    val settings: PlatformSettings,
    val categories: List<ServiceCategory>,
    val partners: List<Partner>,
    val bookings: List<Booking>,
    val ledgerEntries: List<CommissionLedgerEntry>,
    val customers: List<CustomerAccount>,
    val supabaseConfig: SupabaseConfig
)

class SevaDeskRepository(
    private val preferencesStore: PreferencesStore,
    private val supabaseRestClient: SupabaseRestClient = SupabaseRestClient()
) {
    private val _state = MutableStateFlow(createInitialDemoSnapshot())
    val state: StateFlow<RepositorySnapshot> = _state.asStateFlow()

    private val random = SecureRandom()

    suspend fun hydrateFromLocalStore() {
        preferencesStore.ensureDefaultAdminPinIfUnset()
        val persisted = preferencesStore.persistedFlow.first()

        _state.update { current ->
            val updatedSettings = current.settings.copy(
                bankUpiId = persisted.bankUpiId ?: current.settings.bankUpiId,
                bankAccountLabel = persisted.bankAccountLabel ?: current.settings.bankAccountLabel,
                bankUpiQrUri = persisted.bankUpiQrUri ?: current.settings.bankUpiQrUri,
                commissionPercent = persisted.commissionPercent ?: current.settings.commissionPercent,
                searchRadiusKm = persisted.searchRadiusKm ?: current.settings.searchRadiusKm
            )
            val updatedConfig = if (persisted.supabaseUrl.isNotBlank() && persisted.supabaseAnonKey.isNotBlank()) {
                current.supabaseConfig.copy(
                    projectUrl = persisted.supabaseUrl,
                    anonKey = persisted.supabaseAnonKey,
                    connectionState = SupabaseConnectionState.CONNECTED,
                    statusMessage = "Supabase credentials saved (${persisted.supabaseUrl})."
                )
            } else {
                current.supabaseConfig
            }
            current.copy(
                settings = updatedSettings,
                supabaseConfig = updatedConfig
            )
        }
    }

    // --- Instant Customer Auth (No Email OTP) ---
    fun registerCustomer(fullName: String, contact: String, password: String): Result<CustomerAccount> {
        val cleanName = fullName.trim()
        val cleanContact = contact.trim().lowercase()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Enter your full name."))
        if (cleanContact.length < 5) return Result.failure(IllegalArgumentException("Enter a valid Email or Mobile number."))
        if (password.length < 4) return Result.failure(IllegalArgumentException("Password must be at least 4 characters."))

        val existing = _state.value.customers.find { it.contact.equals(cleanContact, ignoreCase = true) }
        if (existing != null) {
            return Result.failure(IllegalArgumentException("Account already exists. Please use Sign In."))
        }

        val salt = PreferencesStore.generateSaltHex()
        val hash = PreferencesStore.sha256Hex(salt, password)
        val account = CustomerAccount(
            id = "cust_${UUID.randomUUID().toString().take(8)}",
            fullName = cleanName,
            contact = cleanContact,
            passwordSalt = salt,
            passwordHash = hash
        )
        _state.update { it.copy(customers = it.customers + account) }
        return Result.success(account)
    }

    fun loginCustomer(contact: String, password: String): Result<CustomerAccount> {
        val cleanContact = contact.trim().lowercase()
        if (cleanContact.length < 5 || password.length < 4) {
            return Result.failure(IllegalArgumentException("Enter Email/Mobile and password (min 4 chars)."))
        }
        val existing = _state.value.customers.find { it.contact.equals(cleanContact, ignoreCase = true) }
        if (existing != null) {
            val computed = PreferencesStore.sha256Hex(existing.passwordSalt, password)
            return if (PreferencesStore.constantTimeEquals(existing.passwordHash, computed)) {
                Result.success(existing)
            } else {
                Result.failure(IllegalArgumentException("Incorrect password."))
            }
        }
        // Instant login / auto-create for smooth no-OTP onboarding
        val inferredName = cleanContact.substringBefore('@').replace('.', ' ').replaceFirstChar { it.uppercase() }
        return registerCustomer(inferredName.ifBlank { "Customer" }, cleanContact, password)
    }

    // --- Admin PIN Management (Default 1234, Salted SHA-256) ---
    suspend fun verifyAdminPin(pin: String): Boolean {
        return preferencesStore.verifyAdminPin(pin)
    }

    suspend fun updateAdminPin(currentPin: String, newPin: String): Result<Unit> {
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("New PIN must be 4 digits"))
        }
        if (!preferencesStore.verifyAdminPin(currentPin)) {
            return Result.failure(IllegalArgumentException("Current PIN is incorrect"))
        }
        preferencesStore.saveAdminPin(newPin)
        return Result.success(Unit)
    }

    // --- Supabase Setup ---
    suspend fun connectSupabase(projectUrl: String, anonKey: String): SupabaseResult<String> {
        _state.update {
            it.copy(
                supabaseConfig = it.supabaseConfig.copy(
                    projectUrl = projectUrl.trim(),
                    anonKey = anonKey.trim(),
                    connectionState = SupabaseConnectionState.TESTING,
                    statusMessage = "Testing Supabase PostgREST endpoint..."
                )
            )
        }
        val result = supabaseRestClient.testConnection(projectUrl, anonKey)
        when (result) {
            is SupabaseResult.Success -> {
                preferencesStore.saveSupabaseCredentials(projectUrl, anonKey)
                val remoteSettings = supabaseRestClient.fetchRemotePlatformSettings(projectUrl, anonKey)
                _state.update { current ->
                    val mergedSettings = if (remoteSettings is SupabaseResult.Success && remoteSettings.data != null) {
                        val json = remoteSettings.data
                        current.settings.copy(
                            bankUpiId = json.optString("bank_upi_id", current.settings.bankUpiId),
                            bankAccountLabel = json.optString("bank_account_label", current.settings.bankAccountLabel),
                            commissionPercent = json.optInt("commission_percent", current.settings.commissionPercent)
                                .coerceIn(1, 35),
                            searchRadiusKm = json.optInt("search_radius_km", current.settings.searchRadiusKm)
                                .coerceIn(MIN_SEARCH_RADIUS_KM, MAX_SEARCH_RADIUS_KM)
                        )
                    } else current.settings
                    current.copy(
                        settings = mergedSettings,
                        supabaseConfig = SupabaseConfig(
                            projectUrl = projectUrl.trim().trimEnd('/'),
                            anonKey = anonKey.trim(),
                            connectionState = SupabaseConnectionState.CONNECTED,
                            statusMessage = result.data
                        )
                    )
                }
            }
            is SupabaseResult.Error -> {
                _state.update {
                    it.copy(
                        supabaseConfig = SupabaseConfig(
                            projectUrl = projectUrl.trim(),
                            anonKey = anonKey.trim(),
                            connectionState = SupabaseConnectionState.ERROR,
                            statusMessage = result.message
                        )
                    )
                }
            }
        }
        return result
    }

    suspend fun resetToDemoFallback() {
        preferencesStore.clearSupabaseCredentials()
        _state.value = createInitialDemoSnapshot()
    }

    // --- Platform Settings Mutations ---
    suspend fun updatePlatformSettings(
        bankUpiId: String? = null,
        bankAccountLabel: String? = null,
        bankUpiQrUri: String? = null,
        commissionPercent: Int? = null,
        searchRadiusKm: Int? = null
    ) {
        var latestSettings: PlatformSettings? = null
        var config: SupabaseConfig? = null
        _state.update { current ->
            val updated = current.settings.copy(
                bankUpiId = bankUpiId?.trim()?.takeIf { it.isNotBlank() } ?: current.settings.bankUpiId,
                bankAccountLabel = bankAccountLabel?.trim()?.takeIf { it.isNotBlank() } ?: current.settings.bankAccountLabel,
                bankUpiQrUri = bankUpiQrUri ?: current.settings.bankUpiQrUri,
                commissionPercent = (commissionPercent ?: current.settings.commissionPercent).coerceIn(1, 35),
                searchRadiusKm = (searchRadiusKm ?: current.settings.searchRadiusKm)
                    .coerceIn(MIN_SEARCH_RADIUS_KM, MAX_SEARCH_RADIUS_KM)
            )
            latestSettings = updated
            config = current.supabaseConfig
            current.copy(settings = updated)
        }
        latestSettings?.let { s ->
            preferencesStore.savePlatformOverrides(
                bankUpiId = s.bankUpiId,
                bankAccountLabel = s.bankAccountLabel,
                bankUpiQrUri = s.bankUpiQrUri,
                commissionPercent = s.commissionPercent,
                searchRadiusKm = s.searchRadiusKm
            )
            val cfg = config
            if (cfg != null && cfg.connectionState == SupabaseConnectionState.CONNECTED) {
                supabaseRestClient.syncPlatformSettings(cfg.projectUrl, cfg.anonKey, s)
            }
        }
    }

    fun addServiceCategory(name: String, baseChargeInr: Double, description: String, iconKey: String): Result<Unit> {
        val cleanName = name.trim().take(40)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Category name cannot be empty"))
        if (baseChargeInr <= 0.0) return Result.failure(IllegalArgumentException("Base charge must be greater than ₹0"))

        val newCat = ServiceCategory(
            id = "cat_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            baseChargeInr = baseChargeInr,
            iconKey = iconKey,
            description = description.trim().ifBlank { "Verified doorstep service" }
        )
        _state.update { it.copy(categories = it.categories + newCat) }
        return Result.success(Unit)
    }

    fun updateCategoryBaseCharge(categoryId: String, newBaseChargeInr: Double, newName: String? = null): Result<Unit> {
        if (newBaseChargeInr <= 0.0) return Result.failure(IllegalArgumentException("Base charge must be greater than ₹0"))
        _state.update { current ->
            current.copy(
                categories = current.categories.map { cat ->
                    if (cat.id == categoryId) {
                        cat.copy(
                            name = newName?.trim()?.takeIf { it.isNotBlank() }?.take(40) ?: cat.name,
                            baseChargeInr = newBaseChargeInr
                        )
                    } else cat
                }
            )
        }
        return Result.success(Unit)
    }

    fun removeServiceCategory(categoryId: String) {
        _state.update { current ->
            current.copy(categories = current.categories.filterNot { it.id == categoryId })
        }
    }

    // --- Partner Registration, Online Toggle & Verification Queue ---
    fun togglePartnerOnline(partnerId: String, online: Boolean) {
        _state.update { current ->
            current.copy(
                partners = current.partners.map { p ->
                    if (p.id == partnerId) p.copy(isOnline = online) else p
                }
            )
        }
    }

    fun approvePartner(partnerId: String) {
        _state.update { current ->
            current.copy(
                partners = current.partners.map { partner ->
                    if (partner.id == partnerId) {
                        partner.copy(kycStatus = KycStatus.APPROVED, rejectionReason = null)
                    } else partner
                }
            )
        }
    }

    fun rejectOrBlockPartner(partnerId: String, reason: String) {
        val cleanReason = reason.trim().ifBlank { "Document mismatch or verification rejected by Admin" }
        _state.update { current ->
            current.copy(
                partners = current.partners.map { partner ->
                    if (partner.id == partnerId) {
                        partner.copy(kycStatus = KycStatus.REJECTED, rejectionReason = cleanReason)
                    } else partner
                }
            )
        }
    }

    fun submitPartnerKycApplication(
        fullName: String,
        email: String,
        phone: String,
        isStudent: Boolean,
        collegeName: String,
        categoryName: String,
        aadhaarLast4: String,
        aadhaarUri: String?,
        collegeIdUri: String?,
        selfieUri: String?
    ): Result<Partner> {
        val cleanName = fullName.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Enter partner full name."))
        if (phone.trim().length < 7) return Result.failure(IllegalArgumentException("Enter a valid mobile number."))
        val digits = aadhaarLast4.filter { it.isDigit() }.takeLast(4).padStart(4, '0')
        val newPartner = Partner(
            id = "partner_${UUID.randomUUID().toString().take(8)}",
            fullName = cleanName,
            email = email.trim().ifBlank { "${cleanName.lowercase().replace(" ", ".")}@helpride.in" },
            phone = phone.trim(),
            collegeName = if (isStudent) collegeName.trim().ifBlank { "University Campus Student" } else "Independent Verified Pro",
            isStudent = isStudent,
            categoryName = categoryName,
            kycStatus = KycStatus.PENDING,
            aadhaarMasked = "XXXX XXXX $digits",
            aadhaarDoc = DocumentAsset(aadhaarUri, R.drawable.img_demo_aadhaar),
            collegeIdDoc = if (isStudent) DocumentAsset(collegeIdUri, R.drawable.img_demo_college_id) else null,
            liveSelfieDoc = DocumentAsset(selfieUri, R.drawable.img_demo_selfie),
            isOnline = true,
            dueCommissionBalance = 0.0,
            completedCashJobs = 0,
            completedUpiJobs = 0,
            ratingAverage = 5.0,
            distanceKm = 2.1,
            submittedAtLabel = "Just now"
        )
        _state.update { it.copy(partners = listOf(newPartner) + it.partners) }
        return Result.success(newPartner)
    }

    // --- Bookings, Start OTP, Live Extra Work Approval, Checkout & Cash Commission Ledger ---
    fun createCustomerBooking(
        category: ServiceCategory,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        distanceKm: Double,
        isUrgent: Boolean,
        paymentMethod: PaymentMethod,
        extraItems: List<BillLineItem> = emptyList()
    ): Result<Booking> {
        val snapshot = _state.value
        if (distanceKm > snapshot.settings.searchRadiusKm) {
            return Result.failure(
                IllegalArgumentException(
                    "Location (${String.format(Locale.US, "%.1f", distanceKm)} km) exceeds active search radius (${snapshot.settings.searchRadiusKm} km)."
                )
            )
        }
        val codeNumber = 5100 + snapshot.bookings.size + 1
        val otp = (1000 + random.nextInt(9000)).toString()
        val booking = Booking(
            id = "bk_${UUID.randomUUID().toString().take(8)}",
            bookingCode = "HR-$codeNumber",
            categoryId = category.id,
            categoryName = category.name,
            customerName = customerName.trim().ifBlank { "Customer" },
            customerPhone = customerPhone.trim().ifBlank { "+91 98110 44210" },
            customerAddress = customerAddress.trim().ifBlank { "Live GPS • Sector 14 Main Road" },
            distanceKm = distanceKm,
            partnerId = null,
            partnerName = null,
            partnerPhone = null,
            status = BookingStatus.REQUESTED,
            paymentMethod = paymentMethod,
            baseChargeInr = category.baseChargeInr,
            urgentFeeInr = if (isUrgent) URGENT_DISPATCH_FEE_INR else 0.0,
            extraItems = extraItems,
            startOtp = otp,
            otpVerified = false,
            commissionPercentApplied = snapshot.settings.commissionPercent,
            createdAtLabel = currentTimeLabel()
        )
        _state.update { it.copy(bookings = listOf(booking) + it.bookings) }
        return Result.success(booking)
    }

    fun acceptBookingAsPartner(bookingId: String, partnerId: String): Result<Unit> {
        val snapshot = _state.value
        val partner = snapshot.partners.find { it.id == partnerId }
            ?: return Result.failure(IllegalArgumentException("Partner not found"))

        if (partner.kycStatus != KycStatus.APPROVED) {
            return Result.failure(IllegalStateException("Account is pending Admin KYC approval."))
        }
        if (!partner.isOnline) {
            return Result.failure(IllegalStateException("Switch your status to Online to accept bookings."))
        }
        if (partner.isAutoBlockedForCommission) {
            return Result.failure(
                IllegalStateException(
                    "Auto-Locked: Unpaid Cash Commission (₹${formatRupees(partner.dueCommissionBalance)}) exceeds ₹300. Settle to Admin UPI QR first."
                )
            )
        }

        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { booking ->
                    if (booking.id == bookingId && booking.status == BookingStatus.REQUESTED) {
                        booking.copy(
                            partnerId = partner.id,
                            partnerName = partner.fullName,
                            partnerPhone = partner.phone,
                            status = BookingStatus.ASSIGNED
                        )
                    } else booking
                }
            )
        }
        return Result.success(Unit)
    }

    fun verifyStartOtp(bookingId: String, enteredOtp: String): Result<Unit> {
        val booking = _state.value.bookings.find { it.id == bookingId }
            ?: return Result.failure(IllegalArgumentException("Booking not found"))
        if (enteredOtp.trim() != booking.startOtp) {
            return Result.failure(IllegalArgumentException("Incorrect 4-digit Start OTP. Ask the customer for their code."))
        }
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { b ->
                    if (b.id == bookingId) b.copy(otpVerified = true, status = BookingStatus.IN_PROGRESS) else b
                }
            )
        }
        return Result.success(Unit)
    }

    fun addExtraWorkItem(
        bookingId: String,
        label: String,
        amountInr: Double,
        workType: ExtraWorkType
    ): Result<Unit> {
        val cleanLabel = label.trim()
        if (cleanLabel.isBlank()) return Result.failure(IllegalArgumentException("Enter item or work description."))
        if (amountInr <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than ₹0."))

        val newItem = BillLineItem(
            id = "ext_${UUID.randomUUID().toString().take(8)}",
            label = cleanLabel,
            amountInr = amountInr,
            workType = workType,
            approvalStatus = ExtraApprovalStatus.PENDING
        )
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { b ->
                    if (b.id == bookingId) b.copy(extraItems = b.extraItems + newItem) else b
                }
            )
        }
        return Result.success(Unit)
    }

    fun respondToExtraItem(bookingId: String, itemId: String, approved: Boolean) {
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { b ->
                    if (b.id == bookingId) {
                        b.copy(
                            extraItems = b.extraItems.map { item ->
                                if (item.id == itemId) {
                                    item.copy(
                                        approvalStatus = if (approved) ExtraApprovalStatus.APPROVED else ExtraApprovalStatus.DECLINED
                                    )
                                } else item
                            }
                        )
                    } else b
                }
            )
        }
    }

    fun markReadyForCheckout(bookingId: String) {
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { b ->
                    if (b.id == bookingId) b.copy(status = BookingStatus.AWAITING_PAYMENT) else b
                }
            )
        }
    }

    fun cancelBookingByCustomer(bookingId: String) {
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { b ->
                    if (b.id == bookingId && b.isActiveForCustomer) {
                        b.copy(status = BookingStatus.CANCELLED)
                    } else b
                }
            )
        }
    }

    /**
     * Completes payment & closes the booking (callable from Partner Collect or Customer Final Checkout).
     * Commission applies strictly to Base + Urgent + Approved Labour (0% on Spare Parts).
     * If paid in Cash, adds Admin's commission to Partner's Due Cash Commission Balance
     * (auto-locking new jobs above ₹300).
     */
    fun completeBookingCheckout(
        bookingId: String,
        paymentMethod: PaymentMethod,
        ratingStars: Int? = null,
        complaintNote: String? = null
    ): Result<String> {
        val snapshot = _state.value
        val booking = snapshot.bookings.find { it.id == bookingId }
            ?: return Result.failure(IllegalArgumentException("Booking not found"))
        val partner = snapshot.partners.find { it.id == booking.partnerId }
            ?: return Result.failure(IllegalStateException("Assign a partner before completing checkout."))

        val appliedPercent = snapshot.settings.commissionPercent
        val clampedStars = ratingStars?.coerceIn(1, 5)
        val updatedBooking = booking.copy(
            status = BookingStatus.COMPLETED,
            paymentMethod = paymentMethod,
            commissionPercentApplied = appliedPercent,
            rating = clampedStars ?: booking.rating,
            complaintNote = complaintNote?.trim()?.takeIf { it.isNotBlank() } ?: booking.complaintNote,
            disputeResolved = if (clampedStars != null) clampedStars > 2 else booking.disputeResolved
        )
        val commissionDue = updatedBooking.platformCommissionInr

        var resultMessage = "Booking ${booking.bookingCode} completed."
        _state.update { current ->
            val updatedPartners = current.partners.map { p ->
                if (p.id == partner.id) {
                    if (paymentMethod == PaymentMethod.CASH) {
                        val newDue = kotlin.math.round((p.dueCommissionBalance + commissionDue) * 100.0) / 100.0
                        resultMessage = if (newDue > COMMISSION_AUTO_BLOCK_LIMIT_INR) {
                            "Paid in Cash! +₹${formatRupees(commissionDue)} commission added (Due: ₹${formatRupees(newDue)}). Partner AUTO-LOCKED (>₹300)."
                        } else {
                            "Paid in Cash! +₹${formatRupees(commissionDue)} (${appliedPercent}% on Base+Labour; 0% on Parts) added to Due Ledger."
                        }
                        p.copy(
                            dueCommissionBalance = newDue,
                            completedCashJobs = p.completedCashJobs + 1
                        )
                    } else {
                        resultMessage = "Paid via Admin UPI QR! Net ₹${formatRupees(updatedBooking.partnerNetEarningInr)} earned."
                        p.copy(completedUpiJobs = p.completedUpiJobs + 1)
                    }
                } else p
            }

            val updatedLedger = if (paymentMethod == PaymentMethod.CASH && commissionDue > 0.0) {
                val newBalance = updatedPartners.find { it.id == partner.id }?.dueCommissionBalance ?: 0.0
                val entry = CommissionLedgerEntry(
                    id = "led_${UUID.randomUUID().toString().take(8)}",
                    partnerId = partner.id,
                    partnerName = partner.fullName,
                    bookingCode = booking.bookingCode,
                    entryType = LedgerEntryType.CASH_COMMISSION_DEBIT,
                    amountInr = commissionDue,
                    balanceAfterInr = newBalance,
                    referenceNote = "Cash ${appliedPercent}% on ₹${formatRupees(updatedBooking.commissionableSubtotalInr)} labour/base (Parts ₹${formatRupees(updatedBooking.approvedPartsTotalInr)} at 0%)",
                    timestampLabel = currentTimeLabel()
                )
                listOf(entry) + current.ledgerEntries
            } else {
                current.ledgerEntries
            }

            current.copy(
                bookings = current.bookings.map { if (it.id == bookingId) updatedBooking else it },
                partners = updatedPartners,
                ledgerEntries = updatedLedger
            )
        }
        return Result.success(resultMessage)
    }

    fun settlePartnerCommission(partnerId: String, amountInr: Double, utrReference: String): Result<String> {
        val partner = _state.value.partners.find { it.id == partnerId }
            ?: return Result.failure(IllegalArgumentException("Partner not found"))
        if (amountInr <= 0.0) return Result.failure(IllegalArgumentException("Enter a valid settlement amount"))
        val cleanUtr = utrReference.trim()
        if (cleanUtr.length < 6) return Result.failure(IllegalArgumentException("Enter a valid UPI UTR / Reference ID (min 6 chars)"))

        val settled = amountInr.coerceAtMost(partner.dueCommissionBalance)
        val remaining = kotlin.math.round((partner.dueCommissionBalance - settled).coerceAtLeast(0.0) * 100.0) / 100.0

        _state.update { current ->
            val updatedPartners = current.partners.map { p ->
                if (p.id == partnerId) p.copy(dueCommissionBalance = remaining) else p
            }
            val entry = CommissionLedgerEntry(
                id = "led_${UUID.randomUUID().toString().take(8)}",
                partnerId = partner.id,
                partnerName = partner.fullName,
                bookingCode = null,
                entryType = LedgerEntryType.UPI_SETTLEMENT_CREDIT,
                amountInr = settled,
                balanceAfterInr = remaining,
                referenceNote = "Paid to Admin Bank UPI QR • UTR: $cleanUtr",
                timestampLabel = currentTimeLabel()
            )
            current.copy(
                partners = updatedPartners,
                ledgerEntries = listOf(entry) + current.ledgerEntries
            )
        }

        val unlockedMsg = if (partner.isAutoBlockedForCommission && remaining <= COMMISSION_AUTO_BLOCK_LIMIT_INR) {
            "Settlement ₹${formatRupees(settled)} verified! Partner UNLOCKED for new jobs."
        } else {
            "Settlement ₹${formatRupees(settled)} recorded. Remaining due: ₹${formatRupees(remaining)}."
        }
        return Result.success(unlockedMsg)
    }

    fun submitBookingRating(bookingId: String, stars: Int, note: String) {
        val clampedStars = stars.coerceIn(1, 5)
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { booking ->
                    if (booking.id == bookingId) {
                        booking.copy(
                            rating = clampedStars,
                            complaintNote = note.trim().takeIf { it.isNotBlank() },
                            disputeResolved = clampedStars > 2
                        )
                    } else booking
                }
            )
        }
    }

    fun resolveDispute(bookingId: String) {
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { booking ->
                    if (booking.id == bookingId) booking.copy(disputeResolved = true) else booking
                }
            )
        }
    }

    fun forceCancelOrResetBooking(bookingId: String, resetToOpenQueue: Boolean) {
        _state.update { current ->
            current.copy(
                bookings = current.bookings.map { booking ->
                    if (booking.id == bookingId) {
                        if (resetToOpenQueue) {
                            booking.copy(
                                status = BookingStatus.REQUESTED,
                                partnerId = null,
                                partnerName = null,
                                partnerPhone = null,
                                otpVerified = false
                            )
                        } else {
                            booking.copy(
                                status = BookingStatus.FORCE_CANCELLED,
                                disputeResolved = true
                            )
                        }
                    } else booking
                }
            )
        }
    }

    private fun currentTimeLabel(): String {
        return SimpleDateFormat("hh:mm a", Locale.US).format(Date())
    }

    private fun formatRupees(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value)
    }

    private fun createInitialDemoSnapshot(): RepositorySnapshot {
        val categories = listOf(
            ServiceCategory(
                id = "cat_mechanic",
                name = "Auto Mechanic",
                baseChargeInr = 100.0,
                iconKey = "build",
                description = "Bike/car puncture, battery jumpstart, engine & brake rescue"
            ),
            ServiceCategory(
                id = "cat_student_helper",
                name = "Student Helper",
                baseChargeInr = 200.0,
                iconKey = "school",
                description = "Verified college helpers for shifting, errands, setup & tech help"
            ),
            ServiceCategory(
                id = "cat_elec",
                name = "Electrician",
                baseChargeInr = 199.0,
                iconKey = "bolt",
                description = "Fan, MCB, switchboard & inverter repair"
            ),
            ServiceCategory(
                id = "cat_ac",
                name = "AC & Cooler Repair",
                baseChargeInr = 399.0,
                iconKey = "ac",
                description = "Split/window AC servicing, jet wash & gas refill"
            ),
            ServiceCategory(
                id = "cat_plumb",
                name = "Plumbing",
                baseChargeInr = 179.0,
                iconKey = "plumbing",
                description = "Tap leakages, pipe fitting & RO filter service"
            )
        )

        val partners = listOf(
            Partner(
                id = "partner_rohan",
                fullName = "Rohan Kulkarni",
                email = "rohan.k@helpride.in",
                phone = "+91 97654 88102",
                collegeName = "COEP Technological Univ.",
                isStudent = true,
                categoryName = "Auto Mechanic",
                kycStatus = KycStatus.APPROVED,
                aadhaarMasked = "XXXX XXXX 7710",
                aadhaarDoc = DocumentAsset(null, R.drawable.img_demo_aadhaar),
                collegeIdDoc = DocumentAsset(null, R.drawable.img_demo_college_id),
                liveSelfieDoc = DocumentAsset(null, R.drawable.img_demo_selfie),
                isOnline = true,
                dueCommissionBalance = 240.0,
                completedCashJobs = 5,
                completedUpiJobs = 6,
                ratingAverage = 4.9,
                distanceKm = 1.9,
                submittedAtLabel = "Approved 18 days ago"
            ),
            Partner(
                id = "partner_arjun",
                fullName = "Arjun Deshmukh",
                email = "arjun.d@helpride.in",
                phone = "+91 98201 45219",
                collegeName = "NIT Surathkal • B.Tech Mech",
                isStudent = true,
                categoryName = "Auto Mechanic",
                kycStatus = KycStatus.APPROVED,
                aadhaarMasked = "XXXX XXXX 4821",
                aadhaarDoc = DocumentAsset(null, R.drawable.img_demo_aadhaar),
                collegeIdDoc = DocumentAsset(null, R.drawable.img_demo_college_id),
                liveSelfieDoc = DocumentAsset(null, R.drawable.img_demo_selfie),
                isOnline = true,
                dueCommissionBalance = 345.0, // Exceeds ₹300 -> Auto-Locked!
                completedCashJobs = 7,
                completedUpiJobs = 4,
                ratingAverage = 4.7,
                distanceKm = 2.8,
                submittedAtLabel = "Approved 12 days ago"
            ),
            Partner(
                id = "partner_kabir",
                fullName = "Kabir Sharma",
                email = "kabir.s@helpride.in",
                phone = "+91 98991 33412",
                collegeName = "DTU Delhi • B.Tech CS",
                isStudent = true,
                categoryName = "Student Helper",
                kycStatus = KycStatus.PENDING,
                aadhaarMasked = "XXXX XXXX 9104",
                aadhaarDoc = DocumentAsset(null, R.drawable.img_demo_aadhaar),
                collegeIdDoc = DocumentAsset(null, R.drawable.img_demo_college_id),
                liveSelfieDoc = DocumentAsset(null, R.drawable.img_demo_selfie),
                isOnline = true,
                dueCommissionBalance = 0.0,
                completedCashJobs = 0,
                completedUpiJobs = 0,
                ratingAverage = 5.0,
                distanceKm = 3.2,
                submittedAtLabel = "Submitted 15 mins ago"
            ),
            Partner(
                id = "partner_vikram",
                fullName = "Vikram Nair",
                email = "vikram.n@helpride.in",
                phone = "+91 98450 22918",
                collegeName = "Independent Auto Mechanic",
                isStudent = false,
                categoryName = "Auto Mechanic",
                kycStatus = KycStatus.PENDING,
                aadhaarMasked = "XXXX XXXX 3389",
                aadhaarDoc = DocumentAsset(null, R.drawable.img_demo_aadhaar),
                collegeIdDoc = null,
                liveSelfieDoc = DocumentAsset(null, R.drawable.img_demo_selfie),
                isOnline = false,
                dueCommissionBalance = 0.0,
                completedCashJobs = 0,
                completedUpiJobs = 0,
                ratingAverage = 5.0,
                distanceKm = 4.6,
                submittedAtLabel = "Submitted 1 hr ago"
            )
        )

        val bookings = listOf(
            Booking(
                id = "bk_5101",
                bookingCode = "HR-5101",
                categoryId = "cat_mechanic",
                categoryName = "Auto Mechanic",
                customerName = "Riya Malhotra",
                customerPhone = "+91 98112 34901",
                customerAddress = "Sector 14 Gate 2, Near Metro Pillar 48",
                distanceKm = 2.4,
                partnerId = "partner_rohan",
                partnerName = "Rohan Kulkarni",
                partnerPhone = "+91 97654 88102",
                status = BookingStatus.IN_PROGRESS,
                paymentMethod = PaymentMethod.CASH,
                baseChargeInr = 100.0,
                urgentFeeInr = 50.0,
                extraItems = listOf(
                    BillLineItem("li_1", "Carburetor Cleaning (Labour)", 150.0, ExtraWorkType.LABOUR, ExtraApprovalStatus.APPROVED),
                    BillLineItem("li_2", "Spark Plug Bosch OEM", 220.0, ExtraWorkType.SPARE_PARTS, ExtraApprovalStatus.PENDING)
                ),
                startOtp = "4829",
                otpVerified = true,
                commissionPercentApplied = 10,
                createdAtLabel = "08:10 PM"
            ),
            Booking(
                id = "bk_5102",
                bookingCode = "HR-5102",
                categoryId = "cat_student_helper",
                categoryName = "Student Helper",
                customerName = "Meera Iyer",
                customerPhone = "+91 98102 77341",
                customerAddress = "Block C-402, Green Park Residency",
                distanceKm = 4.2,
                partnerId = "partner_arjun",
                partnerName = "Arjun Deshmukh",
                partnerPhone = "+91 98201 45219",
                status = BookingStatus.STUCK,
                paymentMethod = PaymentMethod.CASH,
                baseChargeInr = 200.0,
                urgentFeeInr = 0.0,
                extraItems = listOf(
                    BillLineItem("li_3", "Extra 1 hr Hostel Shifting Labour", 150.0, ExtraWorkType.LABOUR, ExtraApprovalStatus.APPROVED)
                ),
                startOtp = "7314",
                otpVerified = false,
                commissionPercentApplied = 10,
                createdAtLabel = "06:15 PM (Stuck 52m)"
            ),
            Booking(
                id = "bk_5103",
                bookingCode = "HR-5103",
                categoryId = "cat_mechanic",
                categoryName = "Auto Mechanic",
                customerName = "Ananya Bose",
                customerPhone = "+91 98301 55890",
                customerAddress = "Flat 9, Lakeview Enclave",
                distanceKm = 5.4,
                partnerId = "partner_arjun",
                partnerName = "Arjun Deshmukh",
                partnerPhone = "+91 98201 45219",
                status = BookingStatus.COMPLETED,
                paymentMethod = PaymentMethod.CASH,
                baseChargeInr = 100.0,
                urgentFeeInr = 50.0,
                extraItems = listOf(
                    BillLineItem("li_4", "Brake Pad Replacement Labour", 180.0, ExtraWorkType.LABOUR, ExtraApprovalStatus.APPROVED),
                    BillLineItem("li_5", "Front Disc Brake Pads", 320.0, ExtraWorkType.SPARE_PARTS, ExtraApprovalStatus.APPROVED)
                ),
                startOtp = "6092",
                otpVerified = true,
                commissionPercentApplied = 10,
                rating = 1,
                complaintNote = "Partner arrived 45 mins late and didn't bring spare bill receipt.",
                disputeResolved = false,
                createdAtLabel = "Yesterday, 04:20 PM"
            ),
            Booking(
                id = "bk_5104",
                bookingCode = "HR-5104",
                categoryId = "cat_student_helper",
                categoryName = "Student Helper",
                customerName = "Pranav Joshi",
                customerPhone = "+91 96501 11294",
                customerAddress = "Hostel 7, Room 214",
                distanceKm = 1.6,
                partnerId = "partner_rohan",
                partnerName = "Rohan Kulkarni",
                partnerPhone = "+91 97654 88102",
                status = BookingStatus.COMPLETED,
                paymentMethod = PaymentMethod.UPI_ADMIN_QR,
                baseChargeInr = 200.0,
                urgentFeeInr = 0.0,
                extraItems = listOf(
                    BillLineItem("li_6", "Cat6 Patch Cable (5m)", 210.0, ExtraWorkType.SPARE_PARTS, ExtraApprovalStatus.APPROVED)
                ),
                startOtp = "2185",
                otpVerified = true,
                commissionPercentApplied = 10,
                rating = 2,
                complaintNote = "Wi-Fi router setup took longer than expected.",
                disputeResolved = false,
                createdAtLabel = "Yesterday, 01:10 PM"
            )
        )

        val ledger = listOf(
            CommissionLedgerEntry(
                id = "led_101",
                partnerId = "partner_arjun",
                partnerName = "Arjun Deshmukh",
                bookingCode = "HR-5103",
                entryType = LedgerEntryType.CASH_COMMISSION_DEBIT,
                amountInr = 165.0,
                balanceAfterInr = 345.0,
                referenceNote = "Cash 10% commission on Base+Labour jobs (Auto-Locked >₹300)",
                timestampLabel = "Yesterday, 05:05 PM"
            ),
            CommissionLedgerEntry(
                id = "led_102",
                partnerId = "partner_arjun",
                partnerName = "Arjun Deshmukh",
                bookingCode = "HR-5089",
                entryType = LedgerEntryType.CASH_COMMISSION_DEBIT,
                amountInr = 180.0,
                balanceAfterInr = 180.0,
                referenceNote = "Cash 10% commission on Base+Labour service",
                timestampLabel = "2 days ago"
            ),
            CommissionLedgerEntry(
                id = "led_103",
                partnerId = "partner_rohan",
                partnerName = "Rohan Kulkarni",
                bookingCode = "HR-5095",
                entryType = LedgerEntryType.CASH_COMMISSION_DEBIT,
                amountInr = 240.0,
                balanceAfterInr = 240.0,
                referenceNote = "Cash 10% commission on Base+Labour service",
                timestampLabel = "Yesterday, 11:30 AM"
            ),
            CommissionLedgerEntry(
                id = "led_104",
                partnerId = "partner_rohan",
                partnerName = "Rohan Kulkarni",
                bookingCode = null,
                entryType = LedgerEntryType.UPI_SETTLEMENT_CREDIT,
                amountInr = 310.0,
                balanceAfterInr = 0.0,
                referenceNote = "Paid to Admin Bank UPI QR • UTR: 632188492014",
                timestampLabel = "4 days ago"
            )
        )

        val demoSalt = PreferencesStore.generateSaltHex()
        val demoCustomers = listOf(
            CustomerAccount(
                id = "cust_riya",
                fullName = "Riya Malhotra",
                contact = "riya@helpride.in",
                passwordSalt = demoSalt,
                passwordHash = PreferencesStore.sha256Hex(demoSalt, "demo1234")
            )
        )

        return RepositorySnapshot(
            settings = PlatformSettings(
                bankUpiId = "helpride.ops@hdfcbank",
                bankAccountLabel = "HelpRide Operations Account",
                bankUpiQrUri = null,
                fallbackUpiQrResId = R.drawable.img_demo_upi_qr,
                commissionPercent = 10,
                searchRadiusKm = 10,
                commissionBlockLimitInr = COMMISSION_AUTO_BLOCK_LIMIT_INR
            ),
            categories = categories,
            partners = partners,
            bookings = bookings,
            ledgerEntries = ledger,
            customers = demoCustomers,
            supabaseConfig = SupabaseConfig()
        )
    }
}
