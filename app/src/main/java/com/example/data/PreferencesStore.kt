package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.helpRideDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "helpride_prefs"
)

data class PersistedSettings(
    val supabaseUrl: String,
    val supabaseAnonKey: String,
    val adminPinHash: String?,
    val adminPinSalt: String?,
    val bankUpiId: String?,
    val bankAccountLabel: String?,
    val bankUpiQrUri: String?,
    val commissionPercent: Int?,
    val searchRadiusKm: Int?
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val SUPABASE_URL = stringPreferencesKey("supabase_url")
        val SUPABASE_ANON_KEY = stringPreferencesKey("supabase_anon_key")
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val ADMIN_PIN_SALT = stringPreferencesKey("admin_pin_salt")
        val BANK_UPI_ID = stringPreferencesKey("bank_upi_id")
        val BANK_ACCOUNT_LABEL = stringPreferencesKey("bank_account_label")
        val BANK_UPI_QR_URI = stringPreferencesKey("bank_upi_qr_uri")
        val COMMISSION_PERCENT = intPreferencesKey("commission_percent")
        val SEARCH_RADIUS_KM = intPreferencesKey("search_radius_km")
    }

    val persistedFlow: Flow<PersistedSettings> = context.helpRideDataStore.data.map { prefs ->
        PersistedSettings(
            supabaseUrl = prefs[Keys.SUPABASE_URL].orEmpty(),
            supabaseAnonKey = prefs[Keys.SUPABASE_ANON_KEY].orEmpty(),
            adminPinHash = prefs[Keys.ADMIN_PIN_HASH],
            adminPinSalt = prefs[Keys.ADMIN_PIN_SALT],
            bankUpiId = prefs[Keys.BANK_UPI_ID],
            bankAccountLabel = prefs[Keys.BANK_ACCOUNT_LABEL],
            bankUpiQrUri = prefs[Keys.BANK_UPI_QR_URI],
            commissionPercent = prefs[Keys.COMMISSION_PERCENT],
            searchRadiusKm = prefs[Keys.SEARCH_RADIUS_KM]
        )
    }

    suspend fun ensureDefaultAdminPinIfUnset() {
        val prefs = context.helpRideDataStore.data.first()
        if (prefs[Keys.ADMIN_PIN_HASH].isNullOrBlank()) {
            // Initialize default 4-digit PIN (1234) as a salted SHA-256 hash; editable anytime in Admin Settings
            saveAdminPin("1234")
        }
    }

    suspend fun saveSupabaseCredentials(url: String, anonKey: String) {
        context.helpRideDataStore.edit { prefs ->
            prefs[Keys.SUPABASE_URL] = url.trim().trimEnd('/')
            prefs[Keys.SUPABASE_ANON_KEY] = anonKey.trim()
        }
    }

    suspend fun clearSupabaseCredentials() {
        context.helpRideDataStore.edit { prefs ->
            prefs.remove(Keys.SUPABASE_URL)
            prefs.remove(Keys.SUPABASE_ANON_KEY)
        }
    }

    suspend fun saveAdminPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be exactly 4 digits" }
        val salt = generateSaltHex()
        val hash = sha256Hex(salt, pin)
        context.helpRideDataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN_SALT] = salt
            prefs[Keys.ADMIN_PIN_HASH] = hash
        }
    }

    suspend fun verifyAdminPin(pin: String): Boolean {
        ensureDefaultAdminPinIfUnset()
        val prefs = context.helpRideDataStore.data.first()
        val storedHash = prefs[Keys.ADMIN_PIN_HASH] ?: return false
        val storedSalt = prefs[Keys.ADMIN_PIN_SALT] ?: return false
        val computed = sha256Hex(storedSalt, pin)
        return constantTimeEquals(storedHash, computed)
    }

    suspend fun savePlatformOverrides(
        bankUpiId: String,
        bankAccountLabel: String,
        bankUpiQrUri: String?,
        commissionPercent: Int,
        searchRadiusKm: Int
    ) {
        context.helpRideDataStore.edit { prefs ->
            prefs[Keys.BANK_UPI_ID] = bankUpiId
            prefs[Keys.BANK_ACCOUNT_LABEL] = bankAccountLabel
            if (bankUpiQrUri != null) {
                prefs[Keys.BANK_UPI_QR_URI] = bankUpiQrUri
            }
            prefs[Keys.COMMISSION_PERCENT] = commissionPercent
            prefs[Keys.SEARCH_RADIUS_KM] = searchRadiusKm
        }
    }

    companion object {
        fun generateSaltHex(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun sha256Hex(salt: String, value: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest("$salt:$value".toByteArray(Charsets.UTF_8))
            return hashBytes.joinToString("") { "%02x".format(it) }
        }

        fun constantTimeEquals(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            var diff = 0
            for (i in a.indices) {
                diff = diff or (a[i].code xor b[i].code)
            }
            return diff == 0
        }
    }
}
