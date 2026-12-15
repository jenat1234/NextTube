package com.nexttube.player.domain.model

import android.net.Uri

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val folderId: String,
    val folderName: String,
    val mimeType: String,
    val lastPositionMs: Long = 0L,
    val playCount: Int = 0,
    val lastPlayedAtMs: Long = 0L,
    val isFavorite: Boolean = false
) {
    val resolutionLabel: String
        get() = when {
            width <= 0 || height <= 0 -> "HD"
            maxOf(width, height) >= 3840 -> "4K"
            maxOf(width, height) >= 2560 -> "2K"
            minOf(width, height) >= 1080 -> "1080p"
            minOf(width, height) >= 720 -> "720p"
            minOf(width, height) >= 480 -> "480p"
            else -> "${width}x${height}"
        }

    val isVerticalOrShort: Boolean
        get() = (height > width && width > 0) || (durationMs in 1..180_000L)

    val progressFraction: Float
        get() = if (durationMs > 0 && lastPositionMs > 0) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

data class VideoFolder(
    val id: String,
    val name: String,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val thumbnailUri: Uri?
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val videoCount: Int,
    val thumbnailUri: Uri?
)

enum class SortOption(val label: String) {
    DATE_ADDED("Date Added"),
    NAME("Name"),
    SIZE("File Size"),
    DURATION("Duration")
}

enum class RepeatMode {
    OFF,
    ONE,
    ALL
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom / Crop"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    ORIGINAL("Original")
}

data class VideoQualityInfo(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class AudioTrackInfo(
    val id: String,
    val label: String,
    val language: String,
    val channelCount: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class SubtitleTrackInfo(
    val id: String,
    val label: String,
    val language: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
    val isExternal: Boolean = false
)
