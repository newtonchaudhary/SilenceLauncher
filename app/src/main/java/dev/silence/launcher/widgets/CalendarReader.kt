package dev.silence.launcher.widgets

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CalendarReader(private val context: Context) {

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadUpcomingEvents(limit: Int = 3): Result<List<CalendarEventSummary>> =
        withContext(Dispatchers.IO) {
            if (!hasCalendarPermission()) {
                return@withContext Result.failure(SecurityException("READ_CALENDAR not granted"))
            }
            runCatching {
                val now = System.currentTimeMillis()
                val horizon = now + 7L * 24L * 3600_000L
                val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
                ContentUris.appendId(uriBuilder, now)
                ContentUris.appendId(uriBuilder, horizon)

                val projection = arrayOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.ALL_DAY
                )

                val items = mutableListOf<CalendarEventSummary>()
                context.contentResolver.query(
                    uriBuilder.build(),
                    projection,
                    null,
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { cursor ->
                    val idxId = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                    val idxTitle = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                    val idxBegin = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                    val idxAllDay = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)

                    while (cursor.moveToNext() && items.size < limit) {
                        val title = cursor.getString(idxTitle)?.trim().orEmpty().ifEmpty { "(Untitled)" }
                        items.add(
                            CalendarEventSummary(
                                id = cursor.getLong(idxId),
                                title = title,
                                startMillis = cursor.getLong(idxBegin),
                                allDay = cursor.getInt(idxAllDay) == 1
                            )
                        )
                    }
                }
                items
            }
        }
}
