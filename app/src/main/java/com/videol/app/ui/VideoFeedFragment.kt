package com.videol.app.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.videol.app.R
import com.videol.app.player.VideoPlayerManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@UnstableApi
class VideoFeedFragment : Fragment(R.layout.fragment_video_feed) {

    private val viewModel: VideoListViewModel by viewModels()
    private lateinit var recyclerView: RecyclerView
    private lateinit var layoutManager: LinearLayoutManager
    private lateinit var adapter: VideoAdapter
    private lateinit var playerManager: VideoPlayerManager

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        playerManager = VideoPlayerManager(requireContext().applicationContext)
        playerManager.ensureMediaSession()

        recyclerView = view.findViewById(R.id.recyclerView)
        layoutManager = LinearLayoutManager(requireContext())
        recyclerView.layoutManager = layoutManager

        adapter = VideoAdapter(
            playerManager = playerManager,
            onPlayRequested = { position -> playAt(position) },
            onQualityRequested = { showQualityDialog() },
            onFullscreenRequested = {
                playerManager.enterFullscreen(
                    requireContext(),
                    isMuted = viewModel.muted.value,
                    onToggleMute = { viewModel.setMuted(!viewModel.muted.value) },
                    onRequestQuality = { showQualityDialog() },
                    onRequestExitFullscreen = { /* handled by manager */ }
                )
            },
            onToggleMute = { viewModel.setMuted(!viewModel.muted.value) }
        )
        recyclerView.adapter = adapter

        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    val target = topmostVisiblePosition()
                    if (target != RecyclerView.NO_POSITION) playAt(target)
                }
            }
        })

        recyclerView.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(view: View) {
                val position = recyclerView.getChildAdapterPosition(view)
                if (position == viewModel.currentIndex.value) {
                    val holder = recyclerView.findViewHolderForAdapterPosition(position) as? VideoAdapter.VideoViewHolder
                    holder?.let { playerManager.attachTo(it.playerView) }
                }
            }
            override fun onChildViewDetachedFromWindow(view: View) {
                val holder = recyclerView.getChildViewHolder(view) as? VideoAdapter.VideoViewHolder
                if (holder?.playerView?.player === playerManager.player) {
                    playerManager.detachFrom(holder.playerView)
                }
            }
        })

        lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
					viewModel.videos.collectLatest {
						adapter.submitList(it) {
							// Auto-start playback for the topmost visible item after the list is laid out
							recyclerView.post {
								if (viewModel.currentIndex.value == -1) {
									val pos = topmostVisiblePosition()
									if (pos != RecyclerView.NO_POSITION) playAt(pos)
								}
							}
						}
					}
                }
                launch {
                    viewModel.muted.collectLatest {
                        playerManager.setMuted(it)
                        playerManager.updateFullscreenMuteUi(it)
                        adapter.setMutedState(it)
                    }
                }
            }
        }

        viewModel.load()
    }

    override fun onStart() {
        super.onStart()
        // Resume playback if we have a current item
        val idx = viewModel.currentIndex.value
        if (idx != -1) playerManager.player.playWhenReady = true
    }

    override fun onStop() {
        super.onStop()
        // Pause to respect lifecycle and allow other apps to take audio focus
        playerManager.player.playWhenReady = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        playerManager.release()
    }

    private fun playAt(position: Int) {
        if (position == RecyclerView.NO_POSITION) return
        // Pause if another item is currently playing
        val current = viewModel.currentIndex.value
        if (current != -1 && current != position) {
            playerManager.player.pause()
        }
        viewModel.setCurrentIndex(position)
        adapter.setCurrentPlayingIndex(position)
        val item = adapter.currentList.getOrNull(position) ?: return
        val holder = recyclerView.findViewHolderForAdapterPosition(position) as? VideoAdapter.VideoViewHolder
        if (holder != null) {
            playerManager.attachTo(holder.playerView)
            // Hide overlays and thumbnail when playback starts for this item
            holder.hideOverlay()
            holder.hideThumbnail()
        }
        playerManager.play(item.toMediaItem(), startWhenReady = true)
    }

    private fun topmostVisiblePosition(): Int {
        val first = layoutManager.findFirstCompletelyVisibleItemPosition()
        if (first != RecyclerView.NO_POSITION) return first
        return layoutManager.findFirstVisibleItemPosition()
    }

    private fun showQualityDialog() {
        val options = playerManager.getAvailableQualities()
        if (options.isEmpty()) return
        val labels = options.map { it.label }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle("Quality")
            .setItems(labels) { _, which ->
                playerManager.selectQuality(options[which])
            }
            .show()
    }
}


