package dz.batna.alzheimerreminder.data

import android.content.Context
import java.security.MessageDigest

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("caregiver_prefs", Context.MODE_PRIVATE)

    var pinHash: String
        get() = prefs.getString("pin_hash", sha256("1234")) ?: sha256("1234")
        set(value) = prefs.edit().putString("pin_hash", value).apply()

    fun verifyPin(input: String): Boolean = sha256(input) == pinHash

    fun setPin(newPin: String) {
        pinHash = sha256(newPin)
    }

    var caregiverPhone: String
        get() = prefs.getString("caregiver_phone", "") ?: ""
        set(value) = prefs.edit().putString("caregiver_phone", value).apply()

    var smsAlertsEnabled: Boolean
        get() = prefs.getBoolean("sms_alerts", false)
        set(value) = prefs.edit().putBoolean("sms_alerts", value).apply()

    companion object {
        fun sha256(text: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }
}
