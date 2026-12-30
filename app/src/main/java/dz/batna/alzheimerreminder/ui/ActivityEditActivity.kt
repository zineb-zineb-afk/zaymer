package dz.batna.alzheimerreminder.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.alarm.AlarmScheduler
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.databinding.ActivityEditBinding
import java.io.File
import java.io.FileOutputStream

class ActivityEditActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditBinding
    private lateinit var db: DatabaseHelper
    private var editingId: Long = -1L
    private var photoPath: String? = null
    private var audioPath: String? = null
    private var recorder: MediaRecorder? = null
    private var isRecording = false

    private val pickPhotoLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val dest = File(filesDir, "photo_${System.currentTimeMillis()}.jpg")
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            photoPath = dest.absolutePath
            binding.ivPreview.setImageBitmap(BitmapFactory.decodeFile(photoPath))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper(this)
        binding.timePicker.setIs24HourView(true)

        val categories = listOf(
            getString(R.string.cat_med),
            getString(R.string.cat_meal),
            getString(R.string.cat_water),
            getString(R.string.cat_hygiene),
            getString(R.string.cat_outing),
            getString(R.string.cat_rest),
            getString(R.string.cat_other)
        )
        binding.spCategory.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)

        editingId = intent.getLongExtra("activity_id", -1L)
        if (editingId != -1L) {
            val existing = db.getActivity(editingId)
            if (existing != null) {
                binding.tvEditHeader.text = getString(R.string.edit_activity)
                binding.etTitle.setText(existing.title)
                binding.spCategory.setSelection(existing.category)
                binding.timePicker.hour = existing.hour
                binding.timePicker.minute = existing.minute
                photoPath = existing.photoPath
                audioPath = existing.audioPath
                if (!photoPath.isNullOrEmpty() && File(photoPath!!).exists()) {
                    binding.ivPreview.setImageBitmap(BitmapFactory.decodeFile(photoPath))
                }
                if (!audioPath.isNullOrEmpty()) {
                    binding.tvAudioStatus.text = getString(R.string.audio_saved)
                }
                binding.btnDeleteActivity.visibility = View.VISIBLE
            }
        }

        binding.btnPickPhoto.setOnClickListener { pickPhotoLauncher.launch("image/*") }
        binding.btnRecordAudio.setOnClickListener { toggleRecording() }
        binding.btnSaveActivity.setOnClickListener { saveActivity() }
        binding.btnDeleteActivity.setOnClickListener {
            if (editingId != -1L) {
                AlarmScheduler.cancel(this, editingId)
                db.deleteActivity(editingId)
                finish()
            }
        }
    }

    private fun toggleRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, R.string.permissions_btn, Toast.LENGTH_SHORT).show()
            return
        }
        if (!isRecording) {
            val dest = File(filesDir, "audio_${System.currentTimeMillis()}.m4a")
            audioPath = dest.absolutePath
            recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(dest.absolutePath)
                prepare()
                start()
            }
            isRecording = true
            binding.btnRecordAudio.text = getString(R.string.stop_recording)
        } else {
            try {
                recorder?.stop()
                recorder?.release()
            } catch (_: Exception) { }
            recorder = null
            isRecording = false
            binding.btnRecordAudio.text = getString(R.string.record_audio)
            binding.tvAudioStatus.text = getString(R.string.audio_saved)
        }
    }

    private fun saveActivity() {
        val title = binding.etTitle.text.toString().trim()
        if (title.isEmpty()) return

        val item = ActivityItem(
            id = if (editingId == -1L) 0 else editingId,
            title = title,
            photoPath = photoPath,
            audioPath = audioPath,
            hour = binding.timePicker.hour,
            minute = binding.timePicker.minute,
            category = binding.spCategory.selectedItemPosition,
            enabled = true
        )

        val savedId = if (editingId == -1L) {
            db.insertActivity(item)
        } else {
            db.updateActivity(item)
            editingId
        }
        AlarmScheduler.scheduleNext(this, item.copy(id = savedId))
        finish()
    }

    override fun onDestroy() {
        recorder?.release()
        super.onDestroy()
    }
}
