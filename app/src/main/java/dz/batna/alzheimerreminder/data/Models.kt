package dz.batna.alzheimerreminder.data

data class ActivityItem(
    val id: Long = 0,
    val title: String,
    val photoPath: String?,
    val audioPath: String?,
    val hour: Int,
    val minute: Int,
    val daysMask: Int = 0b1111111, // All days default
    val category: Int = 0,         // 0=med,1=meal,2=water,3=hygiene,4=outing,5=rest,6=other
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
    val outcome: String,           // DONE, LATER, MISSED
    val attempt: Int
)
