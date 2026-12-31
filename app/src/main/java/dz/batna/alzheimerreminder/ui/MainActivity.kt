package dz.batna.alzheimerreminder.ui

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.AppPrefs
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.databinding.ActivityMainBinding
import dz.batna.alzheimerreminder.util.AlertHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var db: DatabaseHelper
    private lateinit var prefs: AppPrefs
    private val handler = Handler(Looper.getMainLooper())
    private var askedThisSession = false

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        askBatteryExemptionIfNeeded()
    }

    private val ticker = object : Runnable {
        override fun run() {
            refreshHeaderAndNext()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper(this)
        prefs = AppPrefs(this)

        binding.btnCaregiver.setOnClickListener { promptCaregiverPin() }
        binding.btnHelp.setOnClickListener { triggerSosHelp() }
    }

    override fun onResume() {
        super.onResume()
        refreshHeaderAndNext()
        handler.post(ticker)

        if (!askedThisSession) {
            askedThisSession = true
            requestMissingPermissionsNow()
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun requestMissingPermissionsNow() {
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
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permLauncher.launch(missing.toTypedArray())
        } else {
            askBatteryExemptionIfNeeded()
        }
    }

    private fun askBatteryExemptionIfNeeded() {
        try {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        } catch (_: Exception) { }
    }

    private fun refreshHeaderAndNext() {
        val now = Calendar.getInstance()
        val locale = Locale.getDefault()
        binding.tvDay.text = SimpleDateFormat("EEEE", locale).format(now.time)
        binding.tvDate.text = SimpleDateFormat("d MMMM yyyy", locale).format(now.time)

        val hour = now.get(Calendar.HOUR_OF_DAY)
        binding.tvPeriod.text = when (hour) {
            in 5..11 -> getString(R.string.period_morning)
            in 12..13 -> getString(R.string.period_noon)
            in 14..17 -> getString(R.string.period_afternoon)
            in 18..21 -> getString(R.string.period_evening)
            else -> getString(R.string.period_night)
        }

        // Only show upcoming tasks remaining TODAY
        val nowMin = hour * 60 + now.get(Calendar.MINUTE)
        val enabled = db.getAllActivities().filter { it.enabled }
        val next: ActivityItem? = enabled
            .filter { (it.hour * 60 + it.minute) >= nowMin }
            .minByOrNull { it.hour * 60 + it.minute }

        if (next != null) {
            binding.ivNextPhoto.visibility = View.VISIBLE
            binding.tvNextTime.visibility = View.VISIBLE
            binding.tvNextTime.text = String.format("%02d:%02d", next.hour, next.minute)
            binding.tvNextTitle.text = next.title
            if (!next.photoPath.isNullOrEmpty() && File(next.photoPath).exists()) {
                binding.ivNextPhoto.setImageBitmap(BitmapFactory.decodeFile(next.photoPath))
            } else {
                binding.ivNextPhoto.setImageResource(R.drawable.ic_launcher_foreground)
            }
        } else {
            binding.ivNextPhoto.visibility = View.GONE
            binding.tvNextTime.visibility = View.GONE
            binding.tvNextTitle.text = getString(R.string.no_next_activity)
        }
    }

    private fun promptCaregiverPin() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.caregiver_mode)
            .setMessage(R.string.enter_pin)
            .setView(input)
            .setPositiveButton(R.string.ok) { _, _ ->
                if (prefs.verifyPin(input.text.toString())) {
                    startActivity(Intent(this, CaregiverActivity::class.java))
                } else {
                    Toast.makeText(this, R.string.wrong_pin, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun triggerSosHelp() {
        val phone = prefs.caregiverPhone.trim()
        if (phone.isEmpty()) return

        val gpsLink = AlertHelper.getMapsLocationSuffix(this)
        AlertHelper.sendSms(this, phone, getString(R.string.sos_message) + gpsLink)
        Toast.makeText(this, R.string.help_sent, Toast.LENGTH_LONG).show()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$phone")))
        } else {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        }
    }
}
