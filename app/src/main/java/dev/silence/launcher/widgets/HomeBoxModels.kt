package dev.silence.launcher.widgets

enum class HomeBoxModule(val label: String) {
    CALENDAR("CALENDAR"),
    HABITS("HABITS"),
    CHECKLIST("CHECKLIST"),
    NOTES("NOTES")
}

data class HabitItem(
    val id: String,
    val title: String,
    val completedDayKey: String? = null
)

data class ChecklistItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

data class CalendarEventSummary(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val allDay: Boolean
)
