package com.videol.app.data

import android.net.Uri
import com.videol.app.model.VideoItem

interface VideoRepository {
    fun getStaticVideos(): List<VideoItem>
}

class VideoRepositoryImpl : VideoRepository {
    override fun getStaticVideos(): List<VideoItem> = listOf(
        // HLS with variants (works for quality selection)
        VideoItem(
            id = "1",
            title = "HLS - Mux Test",
            uri = Uri.parse("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"),
            thumbnail = Uri.parse("https://image.mux.com/vJ4Hh3kY1i9v02Yv01U9wKJjY/thumbnail.png?width=640")
        ),
        // Reliable progressive MP4 samples
        VideoItem(
            id = "2",
            title = "Big Buck Bunny (MP4)",
            uri = Uri.parse("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"),
            thumbnail = Uri.parse("https://peach.blender.org/wp-content/uploads/title_anouncement.jpg?x11217")
        ),
        VideoItem(
            id = "3",
            title = "Sintel (MP4)",
            uri = Uri.parse("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"),
            thumbnail = Uri.parse("https://durian.blender.org/wp-content/uploads/2010/05/sintel_poster.jpg")
        ),
        VideoItem(
            id = "4",
            title = "Elephants Dream (MP4)",
            uri = Uri.parse("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"),
            thumbnail = Uri.parse("https://orange.blender.org/wp-content/themes/orange/images/common/ed_head.jpg")
        ),
        VideoItem(
            id = "5",
            title = "Tears of steel",
            uri = Uri.parse("https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8"),
            thumbnail = Uri.parse("https://orange.blender.org/wp-content/themes/orange/images/common/ed_head.jpg")
        ),
        VideoItem(
            id = "6",
            title = "Elephants Dream (MP4)",
            uri = Uri.parse("http://commondatastorage.googleapis.com/gtv-videos-bucket/sample/VolkswagenGTIReview.mp4"),
            thumbnail = Uri.parse("https://orange.blender.org/wp-content/themes/orange/images/common/ed_head.jpg")
        ),
        VideoItem(
            id = "7",
            title = "Dolby",
            uri = Uri.parse("http://d3rlna7iyyu8wu.cloudfront.net/skip_armstrong/skip_armstrong_stereo_subs.m3u8"),
            thumbnail = Uri.parse("https://orange.blender.org/wp-content/themes/orange/images/common/ed_head.jpg")
        )
    )
}


