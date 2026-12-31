package dz.batna.alzheimerreminder.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.alarm.AlarmScheduler
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.databinding.ActivityCaregiverBinding

class CaregiverActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCaregiverBinding
    private lateinit var db: DatabaseHelper
    private var kioskActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCaregiverBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper(this)
        binding.rvActivities.layoutManager = LinearLayoutManager(this)

        binding.btnAddActivity.setOnClickListener {
            startActivity(Intent(this, ActivityEditActivity::class.java))
        }
        binding.btnJournal.setOnClickListener {
            startActivity(Intent(this, JournalActivity::class.java))
        }
        binding.btnOpenSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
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
