package dz.batna.alzheimerreminder.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.data.AppPrefs
import dz.batna.alzheimerreminder.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: AppPrefs

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = AppPrefs(this)

        binding.etRepeatInterval.setText(prefs.repeatIntervalMin.toString())
        binding.etMaxRetries.setText(prefs.maxRepeats.toString())
        binding.etSnoozeMin.setText(prefs.snoozeMin.toString())
        binding.etCaregiverPhone.setText(prefs.caregiverPhone)
        binding.cbSmsAlerts.isChecked = prefs.smsAlertsEnabled

        binding.btnSaveSettings.setOnClickListener { saveSettings() }
        binding.btnPermissions.setOnClickListener { requestAllPermissions() }
    }

    private fun saveSettings() {
        val interval = binding.etRepeatInterval.text.toString().toIntOrNull() ?: 5
        val retries = binding.etMaxRetries.text.toString().toIntOrNull() ?: 3
        val snooze = binding.etSnoozeMin.text.toString().toIntOrNull() ?: 10

        prefs.repeatIntervalMin = interval.coerceIn(1, 60)
        prefs.maxRepeats = retries.coerceIn(1, 10)
        prefs.snoozeMin = snooze.coerceIn(1, 60)
        prefs.caregiverPhone = binding.etCaregiverPhone.text.toString().trim()
        prefs.smsAlertsEnabled = binding.cbSmsAlerts.isChecked

        val newPin = binding.etNewPin.text.toString().trim()
        if (newPin.length == 4) {
            prefs.setPin(newPin)
            binding.etNewPin.setText("")
        }

        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun requestAllPermissions() {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permLauncher.launch(perms.toTypedArray())

        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) { }
    }
}
