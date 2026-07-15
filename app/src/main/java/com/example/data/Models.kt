package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: String, // YouTube Video ID
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val category: String, // "Educational" (تعليمي), "Entertainment" (ترفيهي), "Music" (أناشيد وموسيقى)
    val ageGroup: String, // "TODDLER" (0-4), "KID" (5-8), "OLDER" (9-12)
    val isCustom: Boolean = false,
    val isBlocked: Boolean = false
)

@Entity(tableName = "parent_config")
data class ParentConfigEntity(
    @PrimaryKey val id: Int = 1, // Single row configuration
    val parentPin: String = "1234", // Default PIN
    val screenTimeLimitMinutes: Int = 60, // 0 means unlimited
    val allowedAgeGroup: String = "ALL", // "ALL", "TODDLER", "KID", "OLDER"
    val filterEducationalOnly: Boolean = false,
    val isSearchEnabled: Boolean = true,
    val lastResetDate: String = "" // For daily screen time resetting, e.g. "2026-07-15"
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val videoId: String,
    val videoTitle: String,
    val watchedAt: Long = System.currentTimeMillis()
)
