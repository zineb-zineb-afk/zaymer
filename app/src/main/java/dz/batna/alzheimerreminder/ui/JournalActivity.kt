package dz.batna.alzheimerreminder.ui

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.data.LogItem
import dz.batna.alzheimerreminder.databinding.ActivityJournalBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class JournalActivity : AppCompatActivity() {

    private lateinit var binding: ActivityJournalBinding
    private lateinit var db: DatabaseHelper
    private var logs: List<LogItem> = emptyList()

    private val exportCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val sb = StringBuilder("activity,scheduled_at,responded_at,outcome,attempt\n")
            logs.forEach { log ->
                val sched = fmt.format(Date(log.scheduledAt))
                val resp = log.respondedAt?.let { fmt.format(Date(it)) } ?: ""
                val safeTitle = log.activityTitle.replace(",", " ")
                sb.append("$safeTitle,$sched,$resp,${log.outcome},${log.attempt}\n")
            }
            contentResolver.openOutputStream(uri)?.use { it.write(sb.toString().toByteArray()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityJournalBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper(this)
        logs = db.getAllLogs()
        binding.rvLogs.layoutManager = LinearLayoutManager(this)
        binding.rvLogs.adapter = LogAdapter(logs)

        binding.btnExportCsv.setOnClickListener {
            exportCsvLauncher.launch("alzheimer_reminder_journal.csv")
        }
    }

    private class LogAdapter(private val items: List<LogItem>) : RecyclerView.Adapter<LogAdapter.VH>() {
        private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val title: TextView = v.findViewById(R.id.tvLogTitle)
            val meta: TextView = v.findViewById(R.id.tvLogMeta)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_log, parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val log = items[position]
            val outcomeLabel = when (log.outcome) {
                "DONE" -> holder.itemView.context.getString(R.string.outcome_done)
                "LATER" -> holder.itemView.context.getString(R.string.outcome_later)
                else -> holder.itemView.context.getString(R.string.outcome_missed)
            }
            holder.title.text = "${log.activityTitle} — $outcomeLabel"
            val sched = fmt.format(Date(log.scheduledAt))
            val resp = log.respondedAt?.let { fmt.format(Date(it)) } ?: "-"
            holder.meta.text = "$sched | $resp (#${log.attempt})"
        }
    }
}
