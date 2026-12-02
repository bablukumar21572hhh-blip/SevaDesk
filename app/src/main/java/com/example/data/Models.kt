package com.example.data

import androidx.annotation.DrawableRes

enum class PortalRoute {
    WELCOME,
    CUSTOMER_AUTH,
    PARTNER_AUTH,
    CUSTOMER_DASHBOARD,
    PARTNER_DASHBOARD,
    ADMIN_PIN_GATE,
    ADMIN_DASHBOARD
}

enum class AdminSubTab(val label: String) {
    OVERVIEW("Overview"),
    VERIFICATION("KYC Queue"),
    BOOKINGS("Bookings"),
    SETTINGS("Settings")
}

enum class KycStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Verified"),
    REJECTED("Rejected / Blocked")
}

enum class BookingStatus(val label: String) {
    REQUESTED("Searching Partner"),
    ASSIGNED("Partner Assigned"),
    IN_PROGRESS("Work Started"),
    AWAITING_PAYMENT("Ready for Checkout"),
    STUCK("Stuck / Delayed"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    FORCE_CANCELLED("Force Cancelled")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI_ADMIN_QR("Admin UPI QR")
}

enum class ExtraWorkType(val label: String, val commissionApplied: Boolean) {
    LABOUR("Labour (With Commission)", true),
    SPARE_PARTS("Spare Parts (0% Commission)", false)
}

enum class ExtraApprovalStatus(val label: String) {
    PENDING("Awaiting Customer"),
    APPROVED("Approved"),
    DECLINED("Declined")
}

enum class LedgerEntryType(val label: String) {
    CASH_COMMISSION_DEBIT("Cash Job Commission"),
    UPI_SETTLEMENT_CREDIT("Admin QR Settlement")
}

enum class SupabaseConnectionState {
    DEMO_FALLBACK,
    TESTING,
    CONNECTED,
    ERROR
}

data class CustomerAccount(
    val id: String,
    val fullName: String,
    val contact: String, // Email or Mobile
    val passwordSalt: String,
    val passwordHash: String
)

data class ServiceCategory(
    val id: String,
    val name: String,
    val baseChargeInr: Double,
    val iconKey: String,
    val description: String,
    val active: Boolean = true
)

data class DocumentAsset(
    val remoteOrLocalUri: String? = null,
    @DrawableRes val fallbackResId: Int
)

data class Partner(
    val id: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val collegeName: String,
    val isStudent: Boolean,
    val categoryName: String,
    val kycStatus: KycStatus,
    val rejectionReason: String? = null,
    val aadhaarMasked: String,
    val aadhaarDoc: DocumentAsset,
    val collegeIdDoc: DocumentAsset?,
    val liveSelfieDoc: DocumentAsset,
    val isOnline: Boolean = true,
    val dueCommissionBalance: Double,
    val completedCashJobs: Int,
    val completedUpiJobs: Int,
    val ratingAverage: Double,
    val distanceKm: Double,
    val submittedAtLabel: String
) {
    val isAutoBlockedForCommission: Boolean
        get() = dueCommissionBalance > COMMISSION_AUTO_BLOCK_LIMIT_INR

    val canAcceptNewJobs: Boolean
        get() = kycStatus == KycStatus.APPROVED && !isAutoBlockedForCommission && isOnline
}

data class BillLineItem(
    val id: String,
    val label: String,
    val amountInr: Double,
    val workType: ExtraWorkType = ExtraWorkType.LABOUR,
    val approvalStatus: ExtraApprovalStatus = ExtraApprovalStatus.APPROVED
)

data class Booking(
    val id: String,
    val bookingCode: String,
    val categoryId: String,
    val categoryName: String,
    val customerName: String,
    val customerPhone: String,
    val customerAddress: String,
    val distanceKm: Double,
    val partnerId: String?,
    val partnerName: String?,
    val partnerPhone: String? = null,
    val status: BookingStatus,
    val paymentMethod: PaymentMethod,
    val baseChargeInr: Double,
    val urgentFeeInr: Double = 0.0,
    val extraItems: List<BillLineItem>,
    val startOtp: String = "4829",
    val otpVerified: Boolean = false,
    val commissionPercentApplied: Int,
    val rating: Int? = null,
    val complaintNote: String? = null,
    val disputeResolved: Boolean = false,
    val createdAtLabel: String
) {
    val approvedLabourTotalInr: Double
        get() = extraItems
            .filter { it.approvalStatus == ExtraApprovalStatus.APPROVED && it.workType == ExtraWorkType.LABOUR }
            .sumOf { it.amountInr }

    val approvedPartsTotalInr: Double
        get() = extraItems
            .filter { it.approvalStatus == ExtraApprovalStatus.APPROVED && it.workType == ExtraWorkType.SPARE_PARTS }
            .sumOf { it.amountInr }

    val pendingExtraItems: List<BillLineItem>
        get() = extraItems.filter { it.approvalStatus == ExtraApprovalStatus.PENDING }

    val extrasTotalInr: Double
        get() = approvedLabourTotalInr + approvedPartsTotalInr

    val commissionableSubtotalInr: Double
        get() = baseChargeInr + urgentFeeInr + approvedLabourTotalInr

    val totalBillInr: Double
        get() = commissionableSubtotalInr + approvedPartsTotalInr

    /**
     * Admin commission applies strictly to Base + Urgent + Approved Labour.
     * Spare Parts carry 0% commission so the partner recovers 100% of parts cost.
     */
    val platformCommissionInr: Double
        get() = kotlin.math.round(commissionableSubtotalInr * (commissionPercentApplied / 100.0) * 100.0) / 100.0

    val partnerNetEarningInr: Double
        get() = kotlin.math.round((totalBillInr - platformCommissionInr) * 100.0) / 100.0

    val isDisputeAlert: Boolean
        get() = rating != null && rating <= 2 && !disputeResolved

    val isActiveForCustomer: Boolean
        get() = status == BookingStatus.REQUESTED ||
            status == BookingStatus.ASSIGNED ||
            status == BookingStatus.IN_PROGRESS ||
            status == BookingStatus.AWAITING_PAYMENT ||
            status == BookingStatus.STUCK
}

data class CommissionLedgerEntry(
    val id: String,
    val partnerId: String,
    val partnerName: String,
    val bookingCode: String?,
    val entryType: LedgerEntryType,
    val amountInr: Double,
    val balanceAfterInr: Double,
    val referenceNote: String,
    val timestampLabel: String
)

data class PlatformSettings(
    val bankUpiId: String,
    val bankAccountLabel: String,
    val bankUpiQrUri: String? = null,
    @DrawableRes val fallbackUpiQrResId: Int,
    val commissionPercent: Int = 10,
    val searchRadiusKm: Int = 10,
    val commissionBlockLimitInr: Double = COMMISSION_AUTO_BLOCK_LIMIT_INR
)

data class SupabaseConfig(
    val projectUrl: String = "",
    val anonKey: String = "",
    val connectionState: SupabaseConnectionState = SupabaseConnectionState.DEMO_FALLBACK,
    val statusMessage: String = "Demo & fallback data active until Supabase credentials are saved."
) {
    val isConfigured: Boolean
        get() = projectUrl.isNotBlank() && anonKey.isNotBlank()
}

const val COMMISSION_AUTO_BLOCK_LIMIT_INR = 300.0
const val URGENT_DISPATCH_FEE_INR = 50.0
const val MIN_SEARCH_RADIUS_KM = 5
const val MAX_SEARCH_RADIUS_KM = 15
