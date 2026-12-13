package dev.silence.launcher.notifications

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NotificationBucket(val label: String) {
    MESSAGES("MSG"),
    CALLS("CALL"),
    MISSED_CALLS("MISS"),
    EMAIL("MAIL"),
    SOCIAL("SOC"),
    PROMOTIONS("PROMO"),
    OTHER("OTHER")
}

data class NotificationStatsSnapshot(
    val isDndActive: Boolean = false,
    val totalCounted: Int = 0,
    val countsByBucket: Map<NotificationBucket, Int> = NotificationBucket.entries.associateWith { 0 }
)

class PagerNotificationListener : NotificationListenerService() {

    private val trackedByKey = mutableMapOf<String, NotificationBucket>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        recomputeFromActiveNotifications()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val bucket = classifyOrNull(sbn)
        if (bucket == null) {
            trackedByKey.remove(sbn.key)
        } else {
            trackedByKey[sbn.key] = bucket
        }
        publishSnapshot()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        trackedByKey.remove(sbn.key)
        publishSnapshot()
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        super.onInterruptionFilterChanged(interruptionFilter)
        publishSnapshot()
    }

    private fun recomputeFromActiveNotifications() {
        trackedByKey.clear()
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        for (sbn in active) {
            val bucket = classifyOrNull(sbn)
            if (bucket != null) {
                trackedByKey[sbn.key] = bucket
            }
        }
        publishSnapshot()
    }

    private fun classifyOrNull(sbn: StatusBarNotification): NotificationBucket? {
        val n = sbn.notification ?: return null
        if (sbn.isOngoing || (n.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) {
            return null
        }
        val extras = n.extras
        val hasProgress = (extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0) > 0 &&
            !(extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ?: false)
        if (hasProgress) return null

        val cat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) n.category else null
        val pkg = sbn.packageName.orEmpty().lowercase()

        return when {
            cat == Notification.CATEGORY_MISSED_CALL -> NotificationBucket.MISSED_CALLS
            cat == Notification.CATEGORY_CALL -> NotificationBucket.CALLS
            cat == Notification.CATEGORY_MESSAGE -> NotificationBucket.MESSAGES
            cat == Notification.CATEGORY_EMAIL -> NotificationBucket.EMAIL
            cat == Notification.CATEGORY_SOCIAL -> NotificationBucket.SOCIAL
            cat == Notification.CATEGORY_PROMO -> NotificationBucket.PROMOTIONS
            pkg.contains("mail") || pkg.contains("gmail") -> NotificationBucket.EMAIL
            pkg.contains("mms") || pkg.contains("sms") || pkg.contains("message") -> NotificationBucket.MESSAGES
            else -> NotificationBucket.OTHER
        }
    }

    private fun publishSnapshot() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dnd = nm?.currentInterruptionFilter?.let {
            it != NotificationManager.INTERRUPTION_FILTER_ALL
        } ?: false

        val grouped = NotificationBucket.entries.associateWith { bucket ->
            trackedByKey.values.count { it == bucket }
        }
        NotificationStore.update(
            NotificationStatsSnapshot(
                isDndActive = dnd,
                totalCounted = grouped.values.sum(),
                countsByBucket = grouped
            )
        )
    }

    companion object {
        fun requestRebindIfPossible(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val component = ComponentName(context, PagerNotificationListener::class.java)
                runCatching { requestRebind(component) }
            }
        }
    }
}

object NotificationStore {
    private val _stats = MutableStateFlow(NotificationStatsSnapshot())
    val stats: StateFlow<NotificationStatsSnapshot> = _stats.asStateFlow()

    fun update(snapshot: NotificationStatsSnapshot) {
        _stats.value = snapshot
    }
}
