package dz.batna.alzheimerreminder.ui

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.AppPrefs
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.databinding.ActivityMainBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var db: DatabaseHelper
    private lateinit var prefs: AppPrefs
    private val handler = Handler(Looper.getMainLooper())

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
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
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

        val nowMin = hour * 60 + now.get(Calendar.MINUTE)
        val enabled = db.getAllActivities().filter { it.enabled }
        val next: ActivityItem? = enabled
            .firstOrNull { (it.hour * 60 + it.minute) >= nowMin }
            ?: enabled.firstOrNull()

        if (next != null) {
            binding.tvNextTime.text = String.format("%02d:%02d", next.hour, next.minute)
            binding.tvNextTitle.text = next.title
            if (!next.photoPath.isNullOrEmpty() && File(next.photoPath).exists()) {
                binding.ivNextPhoto.setImageBitmap(BitmapFactory.decodeFile(next.photoPath))
            } else {
                binding.ivNextPhoto.setImageResource(android.R.drawable.ic_menu_gallery)
            }
        } else {
            binding.tvNextTime.text = "--:--"
            binding.tvNextTitle.text = getString(R.string.no_next_activity)
            binding.ivNextPhoto.setImageResource(android.R.drawable.ic_menu_gallery)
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

        var gpsLink = ""
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (loc != null) {
                gpsLink = " https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val sms = getString(R.string.sos_message) + gpsLink
            SmsManager.getDefault().sendTextMessage(phone, null, sms, null, null)
        }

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
