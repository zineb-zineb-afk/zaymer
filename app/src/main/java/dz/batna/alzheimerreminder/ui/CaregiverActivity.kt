package dz.batna.alzheimerreminder.ui

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.alarm.AlarmScheduler
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.AppPrefs
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.databinding.ActivityCaregiverBinding

class CaregiverActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCaregiverBinding
    private lateinit var db: DatabaseHelper
    private lateinit var prefs: AppPrefs
    private var kioskActive = false

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCaregiverBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper(this)
        prefs = AppPrefs(this)

        binding.rvActivities.layoutManager = LinearLayoutManager(this)
        binding.etCaregiverPhone.setText(prefs.caregiverPhone)
        binding.cbSmsAlerts.isChecked = prefs.smsAlertsEnabled

        binding.btnAddActivity.setOnClickListener {
            startActivity(Intent(this, ActivityEditActivity::class.java))
        }
        binding.btnJournal.setOnClickListener {
            startActivity(Intent(this, JournalActivity::class.java))
        }
        binding.btnPermissions.setOnClickListener { requestAllPermissions() }
        binding.btnSaveSettings.setOnClickListener { saveSettings() }
        binding.btnKiosk.setOnClickListener { toggleKiosk() }
    }

    override fun onResume() {
        super.onResume()
        loadList()
    }

    private fun loadList() {
        val items = db.getAllActivities()
        binding.tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        binding.rvActivities.adapter = ActivityAdapter(
            items,
            onClick = { item ->
                val i = Intent(this, ActivityEditActivity::class.java)
                i.putExtra("activity_id", item.id)
                startActivity(i)
            },
            onToggle = { item, enabled ->
                val updated = item.copy(enabled = enabled)
                db.updateActivity(updated)
                AlarmScheduler.scheduleNext(this, updated)
            }
        )
    }

    private fun saveSettings() {
        prefs.caregiverPhone = binding.etCaregiverPhone.text.toString().trim()
        prefs.smsAlertsEnabled = binding.cbSmsAlerts.isChecked
        val newPin = binding.etNewPin.text.toString().trim()
        if (newPin.length == 4) {
            prefs.setPin(newPin)
            binding.etNewPin.setText("")
        }
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
    }

    private fun requestAllPermissions() {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permLauncher.launch(perms.toTypedArray())

        // Open battery optimization settings so OEM killers don't block alarms
        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) { }
    }

    private fun toggleKiosk() {
        kioskActive = !kioskActive
        if (kioskActive) {
            try { startLockTask() } catch (_: Exception) { }
            binding.btnKiosk.text = getString(R.string.kiosk_off)
        } else {
            try { stopLockTask() } catch (_: Exception) { }
            binding.btnKiosk.text = getString(R.string.kiosk_on)
        }
    }

    private class ActivityAdapter(
        private val items: List<ActivityItem>,
        private val onClick: (ActivityItem) -> Unit,
        private val onToggle: (ActivityItem, Boolean) -> Unit
    ) : RecyclerView.Adapter<ActivityAdapter.VH>() {

        private val colors = arrayOf(
            "#DC2626", "#D97706", "#0284C7", "#0891B2", "#16A34A", "#7C3AED", "#64748B"
        )

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val bar: View = v.findViewById(R.id.viewCatColor)
            val time: TextView = v.findViewById(R.id.tvItemTime)
            val title: TextView = v.findViewById(R.id.tvItemTitle)
            val sw: Switch = v.findViewById(R.id.swEnabled)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_activity, parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.time.text = String.format("%02d:%02d", item.hour, item.minute)
            holder.title.text = item.title
            holder.bar.setBackgroundColor(Color.parseColor(colors.getOrElse(item.category) { "#64748B" }))
            holder.sw.setOnCheckedChangeListener(null)
            holder.sw.isChecked = item.enabled
            holder.sw.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }
            holder.itemView.setOnClickListener { onClick(item) }
        }
    }
}
