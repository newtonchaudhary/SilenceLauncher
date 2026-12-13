package dev.silence.launcher.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import dev.silence.launcher.notifications.PagerNotificationListener

data class MediaNowPlaying(
    val hasActiveSession: Boolean,
    val title: String? = null,
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val canPauseOrPlay: Boolean = false,
    val canSkipNext: Boolean = false,
    val canSkipPrevious: Boolean = false,
    val note: String? = null
)

class ActiveMediaController(private val context: Context) {

    fun readNowPlaying(): MediaNowPlaying {
        val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            ?: return MediaNowPlaying(hasActiveSession = false, note = "Media service unavailable")

        val listenerComponent = ComponentName(context, PagerNotificationListener::class.java)
        val controllers: List<MediaController> = runCatching {
            msm.getActiveSessions(listenerComponent)
        }.getOrElse { emptyList() }

        val controller = controllers.firstOrNull { ctrl ->
            val st = ctrl.playbackState?.state
            st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull()

        if (controller == null) {
            return MediaNowPlaying(
                hasActiveSession = false,
                note = "No active media session (grant Notification Access if needed)."
            )
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: controller.packageName
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)

        val state = controller.playbackState
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        val actions = state?.actions ?: 0L

        return MediaNowPlaying(
            hasActiveSession = true,
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            canPauseOrPlay = (actions and (PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE)) != 0L,
            canSkipNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L,
            canSkipPrevious = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L
        )
    }

    fun togglePlayPause(): Boolean {
        val controller = activeController() ?: return false
        val state = controller.playbackState?.state
        val controls = controller.transportControls
        return runCatching {
            if (state == PlaybackState.STATE_PLAYING) controls.pause() else controls.play()
            true
        }.getOrDefault(false)
    }

    fun skipNext(): Boolean {
        val controller = activeController() ?: return false
        return runCatching {
            controller.transportControls.skipToNext()
            true
        }.getOrDefault(false)
    }

    fun skipPrevious(): Boolean {
        val controller = activeController() ?: return false
        return runCatching {
            controller.transportControls.skipToPrevious()
            true
        }.getOrDefault(false)
    }

    private fun activeController(): MediaController? {
        val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return null
        val component = ComponentName(context, PagerNotificationListener::class.java)
        return runCatching { msm.getActiveSessions(component).firstOrNull() }.getOrNull()
    }
}
