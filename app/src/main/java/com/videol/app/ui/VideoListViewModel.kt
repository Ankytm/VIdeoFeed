package com.videol.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.videol.app.data.VideoRepository
import com.videol.app.data.VideoRepositoryImpl
import com.videol.app.model.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VideoListViewModel(
    private val repository: VideoRepository = VideoRepositoryImpl()
) : ViewModel() {

    private val _videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val videos: StateFlow<List<VideoItem>> = _videos.asStateFlow()

    private val _muted = MutableStateFlow(true)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _videos.value = repository.getStaticVideos()
        }
    }

    fun setMuted(mute: Boolean) {
        _muted.value = mute
    }

    fun setCurrentIndex(index: Int) {
        _currentIndex.value = index
    }
}


