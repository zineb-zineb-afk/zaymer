package dz.batna.alzheimerreminder.data

data class ActivityItem(
    val id: Long = 0,
    val title: String,
    val photoPath: String?,
    val audioPath: String?,
    val hour: Int,
    val minute: Int,
    val daysMask: Int = 0b1111111,
    val category: Int = 0,
    val repeatIntervalMin: Int = 5,
    val maxRepeats: Int = 3,
    val snoozeMin: Int = 10,
    val enabled: Boolean = true
)

data class LogItem(
    val id: Long = 0,
    val activityId: Long,
    val activityTitle: String,
    val scheduledAt: Long,
    val respondedAt: Long?,
    val outcome: String,
    val attempt: Int
)
