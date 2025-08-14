package com.videol.app.player

import android.app.Dialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ImageButton
import androidx.annotation.MainThread
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.session.MediaSession
import androidx.media3.ui.PlayerView
import com.videol.app.R

data class QualityOption(
    val label: String,
    val override: TrackSelectionOverride?
)

/**
 * Central owner of a single [ExoPlayer] instance.
 *
 * Responsibilities:
 * - Build and hold the player and [MediaSession]
 * - Attach/detach the player to different [PlayerView]s in the feed
 * - Enter/exit fullscreen with a dedicated dialog and controller
 * - Provide quality selection helpers
 * - Synchronize PlayerView controller animations so the whole controller slides
 *   in/out in the same way as [androidx.media3.ui.DefaultTimeBar]
 */
@UnstableApi
class VideoPlayerManager(private val appContext: Context) {

    private val trackSelector = DefaultTrackSelector(appContext)
    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setTrackSelector(trackSelector)
        .build()

    private var mediaSession: MediaSession? = null

    private var attachedView: PlayerView? = null
    private var fullscreenDialog: Dialog? = null
    private var fullscreenView: PlayerView? = null
    private var btnMute: ImageButton? = null
    private var btnFullscreen: ImageButton? = null

    /**
     * Attach the held [player] to the given [PlayerView], switching from any
     * previously attached view. Also wires controller animations for consistency.
     */
    @MainThread
    fun attachTo(view: PlayerView) {
        if (attachedView === view) return
        PlayerView.switchTargetView(player, attachedView, view)
        attachedView = view
        // Ensure controller animations are consistent for this view
        wireControllerAnimation(view)
    }

    /**
     * Detach the [player] from the given [PlayerView] if it is currently attached.
     */
    @MainThread
    fun detachFrom(view: PlayerView?) {
        if (attachedView === view) {
            view?.player = null
            attachedView = null
        }
    }

    /**
     * Load and start playback for the given [MediaItem].
     */
    @MainThread
    fun play(mediaItem: MediaItem, startWhenReady: Boolean = true) {
        player.setMediaItem(mediaItem, /* resetPosition = */ true)
        player.prepare()
        player.playWhenReady = startWhenReady
    }

    /**
     * Mute or unmute the player by setting [ExoPlayer.volume].
     */
    @MainThread
    fun setMuted(muted: Boolean) {
        player.volume = if (muted) 0f else 1f
    }

    /** Register a [MediaSession] for system transport controls and audio focus. */
    fun ensureMediaSession() {
        if (mediaSession == null) {
            mediaSession = MediaSession.Builder(appContext, player).build()
        }
    }

    /** Release [MediaSession] when not needed to allow other apps to play. */
    fun releaseMediaSession() {
        mediaSession?.release()
        mediaSession = null
    }

    /**
     * Inspect current tracks and return a set of selectable video quality options
     * including an implicit "Auto" entry. Call after the player has prepared.
     */
    @MainThread
    fun getAvailableQualities(): List<QualityOption> {
        val tracks: Tracks = player.currentTracks
        val result = mutableListOf<QualityOption>()
        result.add(QualityOption("Auto", null))
        tracks.groups
            .filter { it.type == C.TRACK_TYPE_VIDEO && it.isSupported }
            .forEach { group ->
                for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val format = group.getTrackFormat(i)
                    val height = format.height.takeIf { it > 0 }
                    val bitrate = format.bitrate.takeIf { it > 0 }
                    val label = when {
                        height != null && bitrate != null -> "${height}p (${bitrate / 1000} kbps)"
                        height != null -> "${height}p"
                        bitrate != null -> "${bitrate / 1000} kbps"
                        else -> "Video ${i + 1}"
                    }
                    result.add(
                        QualityOption(
                            label = label,
                            override = TrackSelectionOverride(group.mediaTrackGroup, listOf(i))
                        )
                    )
                }
            }
        return result.distinctBy { it.label }
    }

    /** Apply the given quality override to the [DefaultTrackSelector]. */
    @MainThread
    fun selectQuality(option: QualityOption) {
        val builder = trackSelector.parameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        val params = if (option.override == null) {
            builder.build()
        } else {
            builder.addOverride(option.override).build()
        }
        player.trackSelectionParameters = params
    }

    /**
     * Switch playback into a fullscreen [Dialog] hosting its own [PlayerView].
     * The same player instance is moved to the fullscreen view and back on dismiss.
     */
    @MainThread
    fun enterFullscreen(
        hostContext: Context,
        isMuted: Boolean,
        onToggleMute: () -> Unit,
        onRequestQuality: () -> Unit,
        onRequestExitFullscreen: () -> Unit
    ) {
        if (fullscreenDialog?.isShowing == true) return
        val inflater = LayoutInflater.from(hostContext)
        val content = inflater.inflate(R.layout.dialog_fullscreen_player, null)
        fullscreenView = content.findViewById(R.id.fullscreenPlayerView)
        btnMute = fullscreenView?.findViewById<ImageButton>(R.id.btnMute)
        btnFullscreen = fullscreenView?.findViewById<ImageButton>(R.id.btnFullscreen)
        btnFullscreen?.setImageResource(R.drawable.icon_fullscreen_exit)

        fullscreenDialog =
            Dialog(hostContext, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply {
                setContentView(content)
                setOnDismissListener {
                    fullscreenView?.let { PlayerView.switchTargetView(player, it, attachedView) }
                    fullscreenView = null
                    btnMute = null
                    btnFullscreen = null
                }
                show()
            }

        PlayerView.switchTargetView(player, attachedView, fullscreenView)
        fullscreenView?.let { wireControllerAnimation(it) }
        updateFullscreenMuteUi(isMuted)

        // Wire up custom controller buttons inside fullscreen PlayerView
        fullscreenView?.findViewById<ImageButton>(R.id.btnQuality)
            ?.setOnClickListener { onRequestQuality() }
        fullscreenView?.findViewById<ImageButton>(R.id.btnMute)
            ?.setOnClickListener { onToggleMute() }
        fullscreenView?.findViewById<ImageButton>(R.id.btnFullscreen)?.setOnClickListener {
            onRequestExitFullscreen()
            exitFullscreen()
        }
    }

    /** Dismiss the fullscreen dialog if showing. */
    @MainThread
    fun exitFullscreen() {
        fullscreenDialog?.dismiss()
        fullscreenDialog = null
    }

    /** Update the mute button icon inside the fullscreen controller. */
    @MainThread
    fun updateFullscreenMuteUi(muted: Boolean) {
        val icon = if (muted) {
            R.drawable.icon_mute
        } else {
            R.drawable.icon_unmute
        }
        btnMute?.setImageResource(icon)
    }

    /** Fully release resources held by this manager and the player. */
    fun release() {
        detachFrom(attachedView)
        releaseMediaSession()
        player.release()
    }

    /**
     * Synchronize whole-controller slide animation with [DefaultTimeBar].
     *
     * Notes:
     * - Uses [PlayerView.setControllerVisibilityListener] to animate the root controller
     *   container (id: `exo_controller`) from bottom-to-top on show and top-to-bottom on hide.
     * - Avoids duplicate animations by tracking the last visibility state with a view tag
     *   (`tag_last_controller_visibility`).
     * - Enables [PlayerView.controllerHideOnTouch] so taps toggle visibility instead of
     *   forcing show.
     *
     * Applies to the provided [PlayerView] only and is idempotent per view, guarded by
     * the `tag_controller_animation_wired` tag.
     */
    @UnstableApi
    private fun wireControllerAnimation(playerView: PlayerView) {
        // Avoid re-wiring multiple times on the same view
        val alreadyWired = (playerView.getTag(R.id.tag_controller_animation_wired) as? Boolean) == true
        if (alreadyWired) return

        val controllerContainer: View? = playerView.findViewById(R.id.exo_controller)
        if (controllerContainer == null) {
            playerView.setTag(R.id.tag_controller_animation_wired, true)
            return
        }

        // Duration aligned with DefaultTimeBar typical animation (~200ms)
        val slideDurationMs = 200L
        val interpolator = AccelerateDecelerateInterpolator()

        // Ensure tap toggles visibility rather than forcing show-only
        playerView.controllerHideOnTouch = true

        playerView.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
            val lastVisibility = playerView.getTag(R.id.tag_last_controller_visibility) as? Int
            if (lastVisibility == visibility) return@ControllerVisibilityListener
            playerView.setTag(R.id.tag_last_controller_visibility, visibility)
            if (visibility == View.VISIBLE) {
                controllerContainer.animate().cancel()
                // Ensure measured height before animating from bottom
                val height = controllerContainer.height
                if (height == 0) {
                    controllerContainer.post {
                        val h = controllerContainer.height
                        controllerContainer.translationY = h.toFloat()
                        controllerContainer.visibility = View.VISIBLE
                        controllerContainer.animate()
                            .translationY(0f)
                            .setDuration(slideDurationMs)
                            .setInterpolator(interpolator)
                            .withEndAction(null)
                            .start()
                    }
                } else {
                    controllerContainer.translationY = height.toFloat()
                    controllerContainer.visibility = View.VISIBLE
                    controllerContainer.animate()
                        .translationY(0f)
                        .setDuration(slideDurationMs)
                        .setInterpolator(interpolator)
                        .withEndAction(null)
                        .start()
                }
            } else {
                controllerContainer.animate().cancel()
                // Make visible to allow slide-out animation, then set GONE at end
                val height = controllerContainer.height
                controllerContainer.visibility = View.VISIBLE
                controllerContainer.translationY = 0f
                val target = if (height == 0) controllerContainer.resources.displayMetrics.density * 48 else height.toFloat()
                controllerContainer.animate()
                    .translationY(target)
                    .setDuration(slideDurationMs)
                    .setInterpolator(interpolator)
                    .withEndAction {
                        controllerContainer.visibility = View.GONE
                        controllerContainer.translationY = 0f
                    }
                    .start()
            }
        })

        playerView.setTag(R.id.tag_controller_animation_wired, true)
    }
}


