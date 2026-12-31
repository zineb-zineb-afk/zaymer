package dz.batna.alzheimerreminder.ui

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.alarm.AlarmScheduler
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.AppPrefs
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.data.LogItem
import dz.batna.alzheimerreminder.databinding.ActivityReminderBinding
import dz.batna.alzheimerreminder.util.AlertHelper
import java.io.File

class ReminderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReminderBinding
    private lateinit var db: DatabaseHelper
    private lateinit var prefs: AppPrefs
    private var item: ActivityItem? = null
    private var attempt = 1
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var toneGenerator: ToneGenerator? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private var userResponded = false
    private val shownAt = System.currentTimeMillis()

    private val beepRunnable = object : Runnable {
        override fun run() {
            if (!userResponded) {
                try {
                    toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
                } catch (_: Exception) { }
                handler.postDelayed(this, 1000L)
            }
        }
    }

    private val noResponseRunnable = Runnable {
        if (!userResponded) handleNoResponse()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wakeAndUnlockScreen()

        binding = ActivityReminderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper(this)
        prefs = AppPrefs(this)

        val activityId = intent.getLongExtra(AlarmScheduler.EXTRA_ACTIVITY_ID, -1L)
        attempt = intent.getIntExtra(AlarmScheduler.EXTRA_ATTEMPT, 1)
        item = db.getActivity(activityId)

        val current = item ?: run {
            finish()
            return
        }

        binding.tvReminderTitle.text = current.title
        binding.tvReminderTime.text = String.format("%02d:%02d", current.hour, current.minute)
        if (!current.photoPath.isNullOrEmpty() && File(current.photoPath).exists()) {
            binding.ivReminderPhoto.setImageBitmap(BitmapFactory.decodeFile(current.photoPath))
        } else {
            binding.ivReminderPhoto.setImageResource(R.drawable.ic_app_logo)
        }

        binding.btnDone.setOnClickListener { onDoneClicked() }
        binding.btnLater.setOnClickListener { onLaterClicked() }

        ensureAlarmVolumeAudible()
        startVibration()
        playVoiceOrAlarmRing(current)
        handler.postDelayed(noResponseRunnable, 60_000L)
    }

    private fun ensureAlarmVolumeAudible() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val currentVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (currentVol == 0 && maxVol > 0) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, (maxVol * 0.7).toInt().coerceAtLeast(1), 0)
            }
        } catch (_: Exception) { }
    }

    private fun startVibration() {
        try {
            @Suppress("DEPRECATION")
            vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            val pattern = longArrayOf(0, 600, 400)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        } catch (_: Exception) { }
    }

    private fun wakeAndUnlockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun playVoiceOrAlarmRing(current: ActivityItem) {
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        // Layer 1: Custom recorded voice clip
        if (!current.audioPath.isNullOrEmpty() && File(current.audioPath).exists()) {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(current.audioPath)
                    isLooping = true
                    prepare()
                    start()
                }
                return
            } catch (_: Exception) { }
        }

        // Layer 2: Phone's default Alarm / Ringtone via RingtoneManager
        val ringUri: Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        if (ringUri != null) {
            try {
                val r = RingtoneManager.getRingtone(applicationContext, ringUri)
                if (r != null) {
                    r.audioAttributes = alarmAttrs
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        r.isLooping = true
                    }
                    r.play()
                    if (r.isPlaying) {
                        ringtone = r
                        return
                    }
                }
            } catch (_: Exception) { }
        }

        // Layer 3 (guaranteed failsafe): Loud alarm beep loop via ToneGenerator
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            handler.post(beepRunnable)
        } catch (_: Exception) { }
    }

    private fun onDoneClicked() {
        userResponded = true
        val current = item ?: return
        db.insertLog(
            LogItem(
                activityId = current.id,
                activityTitle = current.title,
                scheduledAt = shownAt,
                respondedAt = System.currentTimeMillis(),
                outcome = "DONE",
                attempt = attempt
            )
        )
        clearAndClose(current.id)
    }

    private fun onLaterClicked() {
        userResponded = true
        val current = item ?: return
        db.insertLog(
            LogItem(
                activityId = current.id,
                activityTitle = current.title,
                scheduledAt = shownAt,
                respondedAt = System.currentTimeMillis(),
                outcome = "LATER",
                attempt = attempt
            )
        )
        // Uses caregiver-configured snooze minutes!
        AlarmScheduler.scheduleFollowUp(this, current.id, prefs.snoozeMin, attempt = 1)
        clearAndClose(current.id)
    }

    private fun handleNoResponse() {
        val current = item ?: return
        // Uses caregiver-configured repeat interval & retry count!
        if (attempt < prefs.maxRepeats) {
            AlarmScheduler.scheduleFollowUp(
                this,
                current.id,
                prefs.repeatIntervalMin,
                attempt + 1
            )
        } else {
            db.insertLog(
                LogItem(
                    activityId = current.id,
                    activityTitle = current.title,
                    scheduledAt = shownAt,
                    respondedAt = null,
                    outcome = "MISSED",
                    attempt = attempt
                )
            )
            sendMissedSmsWithGps(current)
        }
        clearAndClose(current.id)
    }

    private fun sendMissedSmsWithGps(current: ActivityItem) {
        val phone = prefs.caregiverPhone.trim()
        if (!prefs.smsAlertsEnabled || phone.isEmpty()) return
        val timeText = String.format("%02d:%02d", current.hour, current.minute)
        val gpsLink = AlertHelper.getMapsLocationSuffix(this)
        val msg = "${getString(R.string.sms_missed_prefix)} ${current.title} ${getString(R.string.sms_at_time)} $timeText$gpsLink"
        AlertHelper.sendSms(this, phone, msg)
    }

    private fun clearAndClose(activityId: Long) {
        stopAudio()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(activityId.toInt())
        finish()
    }

    private fun stopAudio() {
        handler.removeCallbacks(noResponseRunnable)
        handler.removeCallbacks(beepRunnable)
        try { mediaPlayer?.stop() } catch (_: Exception) { }
        mediaPlayer?.release()
        mediaPlayer = null
        try { ringtone?.stop() } catch (_: Exception) { }
        ringtone = null
        try { toneGenerator?.release() } catch (_: Exception) { }
        toneGenerator = null
        try { vibrator?.cancel() } catch (_: Exception) { }
        vibrator = null
    }

    override fun onDestroy() {
        stopAudio()
        super.onDestroy()
    }
}
