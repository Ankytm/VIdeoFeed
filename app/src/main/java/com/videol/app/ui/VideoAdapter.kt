package com.videol.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.videol.app.R
import com.videol.app.model.VideoItem
import com.videol.app.player.VideoPlayerManager
import coil.load

/**
 * RecyclerView adapter rendering a video feed of [PlayerView]-backed items.
 *
 * Integrates with [VideoPlayerManager] which owns a single shared [ExoPlayer] instance.
 * The manager is attached to the currently visible item. Each item hosts a custom controller
 * layout (see `view_player_controls.xml`) whose animations and interactions are handled by the manager.
 */
class VideoAdapter(
    private val playerManager: VideoPlayerManager,
    private val onPlayRequested: (position: Int) -> Unit,
    private val onQualityRequested: () -> Unit,
    private val onFullscreenRequested: () -> Unit,
    private val onToggleMute: () -> Unit
) : ListAdapter<VideoItem, VideoAdapter.VideoViewHolder>(DIFF) {

    private var isMuted: Boolean = true
    private var currentPlayingIndex: Int = -1
    private var videoViewHolder: VideoViewHolder? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_video, parent, false)
        return VideoViewHolder(view)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(getItem(position))
        // Controller buttons are inside PlayerView (custom layout)
        holder.playerView.findViewById<ImageButton>(R.id.btnQuality)
            ?.setOnClickListener { onQualityRequested() }
        holder.playerView.findViewById<ImageButton>(R.id.btnFullscreen)?.setOnClickListener {
            onFullscreenRequested()
            videoViewHolder = holder
        }
        holder.playerView.findViewById<ImageButton>(R.id.btnMute)?.setOnClickListener {
            videoViewHolder = holder
            onToggleMute()
        }

        // Sync mute icon on controller
        holder.updateMuteIcon(isMuted)
        // Let PlayerView handle toggling via controllerHideOnTouch; clear any custom click
        holder.playerView.setOnClickListener(null)

        // Hook custom controller buttons inside PlayerView controller layout

        // Center play overlay
        holder.btnPlay.setOnClickListener {
            onPlayRequested(holder.bindingAdapterPosition)
        }

        // Reflect playing state for this position
        if (position == currentPlayingIndex) {
            holder.hideOverlay()
            holder.hideThumbnail()
        } else {
            holder.showOverlay()
            holder.showThumbnail(getItem(position))
        }
    }

    override fun onViewDetachedFromWindow(holder: VideoViewHolder) {
        super.onViewDetachedFromWindow(holder)
        if (holder.playerView.player === playerManager.player) {
            playerManager.detachFrom(holder.playerView)
        }
    }

    /** Holds the views for each video item row. */
    class VideoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val playerView: PlayerView = itemView.findViewById(R.id.playerView)
        // Buttons are resolved from PlayerView with custom controller
        private val imgThumbnail: ImageView = itemView.findViewById(R.id.imgThumbnail)
        val btnPlay: ImageView = itemView.findViewById(R.id.btnPlay)
        private val overlay: View = itemView.findViewById(R.id.overlayControls)
        fun bind(item: VideoItem) {
            // Show thumbnail before playback starts
            showThumbnail(item)
            showOverlay()
        }

        fun showOverlay() { overlay.visibility = View.VISIBLE }
        fun hideOverlay() { overlay.visibility = View.GONE }
        fun updateMuteIcon(muted: Boolean) {
            val icon = if (muted) R.drawable.icon_mute else R.drawable.icon_unmute
            playerView.findViewById<ImageButton>(R.id.btnMute)?.setImageResource(icon)
        }
        fun showThumbnail(item: VideoItem) {
            imgThumbnail.visibility = View.VISIBLE
            imgThumbnail.load(item.thumbnail)
            playerView.hideController()
        }
        fun hideThumbnail() { imgThumbnail.visibility = View.GONE }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<VideoItem>() {
            override fun areItemsTheSame(oldItem: VideoItem, newItem: VideoItem) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: VideoItem, newItem: VideoItem) = oldItem == newItem
        }
    }

    fun setMutedState(muted: Boolean) {
        isMuted = muted
        // Update visible holders
        videoViewHolder?.updateMuteIcon(isMuted)
    }

    fun setCurrentPlayingIndex(index: Int) {
        val previous = currentPlayingIndex
        currentPlayingIndex = index
        if (previous != -1) notifyItemChanged(previous)
        if (index != -1) notifyItemChanged(index)
    }
}


