package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminSubTab
import com.example.data.BillLineItem
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.CommissionLedgerEntry
import com.example.data.CustomerAccount
import com.example.data.ExtraWorkType
import com.example.data.KycStatus
import com.example.data.Partner
import com.example.data.PaymentMethod
import com.example.data.PlatformSettings
import com.example.data.PortalRoute
import com.example.data.PreferencesStore
import com.example.data.ServiceCategory
import com.example.data.SevaDeskRepository
import com.example.data.SupabaseConfig
import com.example.data.SupabaseResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SevaDeskUiState(
    val route: PortalRoute = PortalRoute.WELCOME,
    val activeAdminTab: AdminSubTab = AdminSubTab.OVERVIEW,
    val isAdminUnlocked: Boolean = false,
    val pinErrorMessage: String? = null,
    val loggedInCustomer: CustomerAccount? = null,
    val selectedPartnerId: String = "partner_rohan",
    val showSupabaseModal: Boolean = false,
    val incomingAlertBookingId: String? = null,
    val rejectedBookingIds: Set<String> = emptySet(),
    val settings: PlatformSettings,
    val categories: List<ServiceCategory>,
    val partners: List<Partner>,
    val bookings: List<Booking>,
    val ledgerEntries: List<CommissionLedgerEntry>,
    val supabaseConfig: SupabaseConfig
) {
    val selectedPartner: Partner?
        get() = partners.find { it.id == selectedPartnerId } ?: partners.firstOrNull()

    val incomingAlertBooking: Booking?
        get() {
            val partner = selectedPartner ?: return null
            if (!partner.isOnline || partner.kycStatus != KycStatus.APPROVED) return null
            return incomingAlertBookingId?.let { id ->
                bookings.find {
                    it.id == id &&
                        it.status == BookingStatus.REQUESTED &&
                        it.id !in rejectedBookingIds
                }
            }
        }

    val pendingKycCount: Int
        get() = partners.count { it.kycStatus == KycStatus.PENDING }

    val openDisputeCount: Int
        get() = bookings.count { it.isDisputeAlert }

    val activeBookingsCount: Int
        get() = bookings.count { it.isActiveForCustomer }
}

private data class NavSessionState(
    val route: PortalRoute = PortalRoute.WELCOME,
    val activeAdminTab: AdminSubTab = AdminSubTab.OVERVIEW,
    val isAdminUnlocked: Boolean = false,
    val pinErrorMessage: String? = null,
    val loggedInCustomer: CustomerAccount? = null,
    val selectedPartnerId: String = "partner_rohan",
    val showSupabaseModal: Boolean = false,
    val incomingAlertBookingId: String? = null,
    val rejectedBookingIds: Set<String> = emptySet()
)

class SevaDeskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SevaDeskRepository(PreferencesStore(application.applicationContext))
    private val navState = MutableStateFlow(NavSessionState())

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val uiState: StateFlow<SevaDeskUiState> = combine(
        repository.state,
        navState
    ) { repo, nav ->
        SevaDeskUiState(
            route = nav.route,
            activeAdminTab = nav.activeAdminTab,
            isAdminUnlocked = nav.isAdminUnlocked,
            pinErrorMessage = nav.pinErrorMessage,
            loggedInCustomer = nav.loggedInCustomer,
            selectedPartnerId = nav.selectedPartnerId,
            showSupabaseModal = nav.showSupabaseModal,
            incomingAlertBookingId = nav.incomingAlertBookingId,
            rejectedBookingIds = nav.rejectedBookingIds,
            settings = repo.settings,
            categories = repo.categories,
            partners = repo.partners,
            bookings = repo.bookings,
            ledgerEntries = repo.ledgerEntries,
            supabaseConfig = repo.supabaseConfig
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = repository.state.value.let { repo ->
            SevaDeskUiState(
                settings = repo.settings,
                categories = repo.categories,
                partners = repo.partners,
                bookings = repo.bookings,
                ledgerEntries = repo.ledgerEntries,
                supabaseConfig = repo.supabaseConfig
            )
        }
    )

    init {
        viewModelScope.launch {
            repository.hydrateFromLocalStore()
        }
    }

    // --- Portal Navigation & Logout ---
    fun navigateTo(route: PortalRoute) {
        navState.update { it.copy(route = route, pinErrorMessage = null) }
    }

    fun logout() {
        navState.update {
            it.copy(
                route = PortalRoute.WELCOME,
                isAdminUnlocked = false,
                pinErrorMessage = null,
                loggedInCustomer = null
            )
        }
        emitToast("Logged out safely.")
    }

    fun selectAdminTab(tab: AdminSubTab) {
        navState.update { it.copy(activeAdminTab = tab) }
    }

    fun selectPartner(partnerId: String) {
        navState.update { it.copy(selectedPartnerId = partnerId) }
    }

    fun setSupabaseModalVisible(visible: Boolean) {
        navState.update { it.copy(showSupabaseModal = visible) }
    }

    // --- Instant Customer Auth (No Email OTP) ---
    fun loginCustomer(contact: String, password: String, onError: (String) -> Unit) {
        repository.loginCustomer(contact, password)
            .onSuccess { account ->
                navState.update {
                    it.copy(
                        loggedInCustomer = account,
                        route = PortalRoute.CUSTOMER_DASHBOARD
                    )
                }
                emitToast("Welcome, ${account.fullName}!")
            }
            .onFailure { err -> onError(err.message ?: "Sign in failed") }
    }

    fun registerCustomer(fullName: String, contact: String, password: String, onError: (String) -> Unit) {
        repository.registerCustomer(fullName, contact, password)
            .onSuccess { account ->
                navState.update {
                    it.copy(
                        loggedInCustomer = account,
                        route = PortalRoute.CUSTOMER_DASHBOARD
                    )
                }
                emitToast("Account created! Welcome, ${account.fullName}.")
            }
            .onFailure { err -> onError(err.message ?: "Sign up failed") }
    }

    fun enterDemoCustomer() {
        val demo = repository.state.value.customers.firstOrNull()
        navState.update {
            it.copy(
                loggedInCustomer = demo,
                route = PortalRoute.CUSTOMER_DASHBOARD
            )
        }
    }

    // --- Instant Partner Auth & KYC Signup ---
    fun loginAsExistingPartner(partnerId: String) {
        navState.update {
            it.copy(
                selectedPartnerId = partnerId,
                route = PortalRoute.PARTNER_DASHBOARD
            )
        }
    }

    fun registerPartnerWithKyc(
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
    ) {
        repository.submitPartnerKycApplication(
            fullName = fullName,
            email = email,
            phone = phone,
            isStudent = isStudent,
            collegeName = collegeName,
            categoryName = categoryName,
            aadhaarLast4 = aadhaarLast4,
            aadhaarUri = aadhaarUri,
            collegeIdUri = collegeIdUri,
            selfieUri = selfieUri
        ).onSuccess { partner ->
            navState.update {
                it.copy(
                    selectedPartnerId = partner.id,
                    route = PortalRoute.PARTNER_DASHBOARD
                )
            }
            emitToast("Registered! Account status is Pending until Admin approves KYC.")
        }.onFailure { err ->
            onError(err.message ?: "Please check all required fields.")
        }
    }

    // --- Admin PIN (Default 1234, Editable in Settings) ---
    fun verifyAdminPin(pin: String) {
        viewModelScope.launch {
            val ok = repository.verifyAdminPin(pin)
            if (ok) {
                navState.update {
                    it.copy(
                        isAdminUnlocked = true,
                        route = PortalRoute.ADMIN_DASHBOARD,
                        pinErrorMessage = null
                    )
                }
            } else {
                navState.update { it.copy(pinErrorMessage = "Incorrect 4-digit PIN. Try again.") }
            }
        }
    }

    fun clearPinError() {
        navState.update { it.copy(pinErrorMessage = null) }
    }

    fun updateAdminPin(currentPin: String, newPin: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            repository.updateAdminPin(currentPin, newPin)
                .onSuccess {
                    emitToast("Admin 4-digit PIN updated successfully.")
                    onResult(true, "Admin PIN updated.")
                }
                .onFailure { err ->
                    onResult(false, err.message ?: "Could not update PIN")
                }
        }
    }

    // --- Supabase Setup ---
    fun saveAndTestSupabase(projectUrl: String, anonKey: String) {
        viewModelScope.launch {
            when (val res = repository.connectSupabase(projectUrl, anonKey)) {
                is SupabaseResult.Success -> emitToast(res.data)
                is SupabaseResult.Error -> emitToast(res.message)
            }
        }
    }

    fun resetToDemoData() {
        viewModelScope.launch {
            repository.resetToDemoFallback()
            emitToast("Demo & fallback data restored.")
        }
    }

    // --- Admin Settings & Categories ---
    fun updateBankUpiSettings(upiId: String, accountLabel: String, qrUri: String?) {
        viewModelScope.launch {
            repository.updatePlatformSettings(
                bankUpiId = upiId,
                bankAccountLabel = accountLabel,
                bankUpiQrUri = qrUri
            )
            emitToast("Single Admin Bank UPI QR settings saved.")
        }
    }

    fun updateCommissionPercent(percent: Int) {
        viewModelScope.launch {
            repository.updatePlatformSettings(commissionPercent = percent)
        }
    }

    fun updateSearchRadius(radiusKm: Int) {
        viewModelScope.launch {
            repository.updatePlatformSettings(searchRadiusKm = radiusKm)
        }
    }

    fun addCategory(name: String, baseCharge: Double, description: String, iconKey: String) {
        repository.addServiceCategory(name, baseCharge, description, iconKey)
            .onSuccess { emitToast("Added '$name' (₹${baseCharge.toInt()}).") }
            .onFailure { emitToast(it.message ?: "Failed to add category") }
    }

    fun editCategory(categoryId: String, name: String, baseCharge: Double) {
        repository.updateCategoryBaseCharge(categoryId, baseCharge, name)
            .onSuccess { emitToast("Updated '$name' to ₹${baseCharge.toInt()}.") }
            .onFailure { emitToast(it.message ?: "Failed to update category") }
    }

    fun removeCategory(categoryId: String, categoryName: String) {
        repository.removeServiceCategory(categoryId)
        emitToast("Removed category '$categoryName'.")
    }

    // --- Admin Verification Queue & Dispute / Force Reset ---
    fun approvePartner(partnerId: String, partnerName: String) {
        repository.approvePartner(partnerId)
        emitToast("$partnerName approved for live HelpRide jobs.")
    }

    fun rejectPartner(partnerId: String, partnerName: String, reason: String) {
        repository.rejectOrBlockPartner(partnerId, reason)
        emitToast("$partnerName rejected / blocked.")
    }

    fun forceCancelOrResetBooking(bookingId: String, bookingCode: String, resetToOpen: Boolean) {
        repository.forceCancelOrResetBooking(bookingId, resetToOpen)
        val actionLabel = if (resetToOpen) "reset to open queue" else "force cancelled"
        emitToast("Booking $bookingCode $actionLabel.")
    }

    fun resolveDispute(bookingId: String, bookingCode: String) {
        repository.resolveDispute(bookingId)
        emitToast("Dispute on $bookingCode marked resolved.")
    }

    // --- Partner Actions: Online Toggle, Ring Alert, Start OTP, Extra Work, Net Earnings & Ledger ---
    fun togglePartnerOnline(online: Boolean) {
        val partner = uiState.value.selectedPartner ?: return
        repository.togglePartnerOnline(partner.id, online)
        emitToast(if (online) "You are now ONLINE for nearby jobs." else "You are now OFFLINE.")
    }

    fun acceptBookingAsSelectedPartner(bookingId: String) {
        val partnerId = uiState.value.selectedPartner?.id ?: return
        navState.update { state ->
            if (state.incomingAlertBookingId == bookingId) {
                state.copy(incomingAlertBookingId = null)
            } else state
        }
        repository.acceptBookingAsPartner(bookingId, partnerId)
            .onSuccess { emitToast("Job accepted! Enter Customer's 4-digit Start OTP on arrival.") }
            .onFailure { emitToast(it.message ?: "Cannot accept job") }
    }

    fun rejectIncomingBooking(bookingId: String) {
        navState.update { state ->
            state.copy(
                incomingAlertBookingId = if (state.incomingAlertBookingId == bookingId) null else state.incomingAlertBookingId,
                rejectedBookingIds = state.rejectedBookingIds + bookingId
            )
        }
        emitToast("Incoming booking rejected. Alert silenced.")
    }

    fun triggerIncomingBookingAlertDemo() {
        val snapshot = uiState.value
        val partner = snapshot.selectedPartner
        if (partner != null && !partner.isOnline) {
            emitToast("Go Online first to receive incoming booking alerts.")
            return
        }
        if (partner != null && partner.kycStatus != KycStatus.APPROVED) {
            emitToast("Account pending Admin KYC approval. Approve in Admin Portal first.")
            return
        }
        val category = snapshot.categories.firstOrNull() ?: return
        val distance = (snapshot.settings.searchRadiusKm.toDouble() * 0.35).coerceAtLeast(1.4)
        repository.createCustomerBooking(
            category = category,
            customerName = "Aarav Mehta",
            customerPhone = "+91 98114 70239",
            customerAddress = "Sector 18 Main Crossing, Near Petrol Pump",
            distanceKm = kotlin.math.round(distance * 10.0) / 10.0,
            isUrgent = true,
            paymentMethod = PaymentMethod.CASH
        ).onSuccess { booking ->
            navState.update { it.copy(incomingAlertBookingId = booking.id) }
        }.onFailure { err ->
            emitToast(err.message ?: "Could not dispatch booking")
        }
    }

    fun verifyStartOtp(bookingId: String, otp: String) {
        repository.verifyStartOtp(bookingId, otp)
            .onSuccess { emitToast("Start OTP verified! Work started.") }
            .onFailure { emitToast(it.message ?: "Invalid Start OTP") }
    }

    fun addExtraWork(bookingId: String, label: String, amount: Double, workType: ExtraWorkType, onSuccess: () -> Unit) {
        repository.addExtraWorkItem(bookingId, label, amount, workType)
            .onSuccess {
                val commNote = if (workType == ExtraWorkType.SPARE_PARTS) "0% commission" else "commissionable labour"
                emitToast("Sent '$label' (₹${amount.toInt()}, $commNote) to customer for live approval.")
                onSuccess()
            }
            .onFailure { emitToast(it.message ?: "Check extra work inputs") }
    }

    fun markJobReadyForCheckout(bookingId: String) {
        repository.markReadyForCheckout(bookingId)
        emitToast("Bill sent to customer for Admin UPI QR or Cash checkout.")
    }

    fun completeBookingFromPartner(bookingId: String, paymentMethod: PaymentMethod) {
        repository.completeBookingCheckout(bookingId, paymentMethod)
            .onSuccess { msg -> emitToast(msg) }
            .onFailure { emitToast(it.message ?: "Could not complete job") }
    }

    fun settleCommission(partnerId: String, amount: Double, utr: String, onSuccess: () -> Unit) {
        repository.settlePartnerCommission(partnerId, amount, utr)
            .onSuccess { msg ->
                emitToast(msg)
                onSuccess()
            }
            .onFailure { emitToast(it.message ?: "Settlement failed") }
    }

    // --- Customer Dashboard Actions ---
    fun requestServiceNow(
        category: ServiceCategory,
        address: String,
        isUrgent: Boolean,
        paymentMethod: PaymentMethod
    ) {
        val customer = uiState.value.loggedInCustomer
        val name = customer?.fullName ?: "Riya Malhotra"
        val phone = customer?.contact?.takeIf { it.any(Char::isDigit) } ?: "+91 98112 34901"

        repository.createCustomerBooking(
            category = category,
            customerName = name,
            customerPhone = phone,
            customerAddress = address,
            distanceKm = 2.4,
            isUrgent = isUrgent,
            paymentMethod = paymentMethod
        ).onSuccess { booking ->
            navState.update { it.copy(incomingAlertBookingId = booking.id) }
            emitToast("Requested ${booking.bookingCode}! Share Start OTP ${booking.startOtp} when partner arrives.")
        }.onFailure { err ->
            emitToast(err.message ?: "Request failed")
        }
    }

    fun respondToExtraItem(bookingId: String, itemId: String, approved: Boolean) {
        repository.respondToExtraItem(bookingId, itemId, approved)
        emitToast(if (approved) "Extra item approved & added to bill." else "Extra item declined.")
    }

    fun cancelActiveBooking(bookingId: String, bookingCode: String) {
        repository.cancelBookingByCustomer(bookingId)
        navState.update {
            if (it.incomingAlertBookingId == bookingId) it.copy(incomingAlertBookingId = null) else it
        }
        emitToast("Booking $bookingCode cancelled.")
    }

    fun completeCustomerCheckout(
        bookingId: String,
        paymentMethod: PaymentMethod,
        ratingStars: Int,
        reviewNote: String
    ) {
        repository.completeBookingCheckout(
            bookingId = bookingId,
            paymentMethod = paymentMethod,
            ratingStars = ratingStars,
            complaintNote = reviewNote
        ).onSuccess { msg ->
            if (ratingStars <= 2) {
                emitToast("Checkout complete. $ratingStars★ alert sent to Admin Dispute Control.")
            } else {
                emitToast(msg)
            }
        }.onFailure { err ->
            emitToast(err.message ?: "Checkout failed")
        }
    }

    fun submitCustomerRating(bookingId: String, stars: Int, note: String) {
        repository.submitBookingRating(bookingId, stars, note)
        if (stars <= 2) {
            emitToast("Low rating ($stars★) flagged in Admin Bookings & Disputes.")
        } else {
            emitToast("Thanks! Rated $stars★.")
        }
    }

    private fun emitToast(message: String) {
        _snackbarEvents.tryEmit(message)
    }
}
