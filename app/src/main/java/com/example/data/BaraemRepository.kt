package com.example.data

import android.util.Log
import com.example.api.GeminiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext

class BaraemRepository(
    private val videoDao: VideoDao,
    private val parentConfigDao: ParentConfigDao,
    private val watchHistoryDao: WatchHistoryDao
) {
    private val TAG = "BaraemRepository"

    val allVideos: Flow<List<VideoEntity>> = videoDao.getAllVideos()
    val unblockedVideos: Flow<List<VideoEntity>> = videoDao.getUnblockedVideos()
    val parentConfig: Flow<ParentConfigEntity?> = parentConfigDao.getConfigFlow()
    val watchHistory: Flow<List<WatchHistoryEntity>> = watchHistoryDao.getHistory()

    // Parse YouTube Video ID from any standard link
    fun extractVideoId(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.length == 11) return trimmed // Already an ID
        val patterns = listOf(
            "v=([^&]+)",
            "youtu.be/([^?]+)",
            "embed/([^?]+)",
            "shorts/([^?]+)"
        )
        for (pattern in patterns) {
            val regex = Regex(pattern)
            val matchResult = regex.find(trimmed)
            val id = matchResult?.groupValues?.getOrNull(1)
            if (id != null && id.length == 11) {
                return id
            }
        }
        return null
    }

    suspend fun initializeDatabaseIfEmpty() = withContext(Dispatchers.IO) {
        // Initialize parental config if missing
        val config = parentConfigDao.getConfigDirect()
        if (config == null) {
            Log.d(TAG, "Initializing default parent config")
            parentConfigDao.insertConfig(ParentConfigEntity())
        }

        // Prepopulate safe curated videos if empty
        val videos = videoDao.getAllVideos().firstOrNull() ?: emptyList()
        if (videos.isEmpty()) {
            Log.d(TAG, "Pre-populating safe curated video library")
            val defaultVideos = listOf(
                VideoEntity(
                    id = "37pbeQclncs",
                    title = "أنشودة الأرقام للأطفال - أغنية الأرقام الجميلة",
                    channelTitle = "أناشيد الروضة",
                    thumbnailUrl = "https://img.youtube.com/vi/37pbeQclncs/0.jpg",
                    category = "Educational",
                    ageGroup = "TODDLER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "_Y8H8yYg5_8",
                    title = "أنشودة الحروف العربية للأطفال - بدون إعلانات",
                    channelTitle = "أناشيد الروضة",
                    thumbnailUrl = "https://img.youtube.com/vi/_Y8H8yYg5_8/0.jpg",
                    category = "Educational",
                    ageGroup = "TODDLER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "uVfF_9R_69E",
                    title = "تعلم الحروف العربية مع زكريا للأطفال",
                    channelTitle = "تعلم مع زكريا",
                    thumbnailUrl = "https://img.youtube.com/vi/uVfF_9R_69E/0.jpg",
                    category = "Educational",
                    ageGroup = "TODDLER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "WRVsOCh907o",
                    title = "Bath Song | CoComelon Nursery Rhymes",
                    channelTitle = "CoComelon",
                    thumbnailUrl = "https://img.youtube.com/vi/WRVsOCh907o/0.jpg",
                    category = "Music",
                    ageGroup = "TODDLER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "yW7S_Vn_hA0",
                    title = "The Wheels on the Bus | CoComelon Fun Songs",
                    channelTitle = "CoComelon",
                    thumbnailUrl = "https://img.youtube.com/vi/yW7S_Vn_hA0/0.jpg",
                    category = "Music",
                    ageGroup = "TODDLER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "XqZsoesa55w",
                    title = "Baby Shark Dance | Pinkfong Songs",
                    channelTitle = "Pinkfong",
                    thumbnailUrl = "https://img.youtube.com/vi/XqZsoesa55w/0.jpg",
                    category = "Music",
                    ageGroup = "TODDLER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "P_Z79bmsq1g",
                    title = "Blippi Learn Colors with Balloons",
                    channelTitle = "Blippi",
                    thumbnailUrl = "https://img.youtube.com/vi/P_Z79bmsq1g/0.jpg",
                    category = "Educational",
                    ageGroup = "KID",
                    isCustom = false
                ),
                VideoEntity(
                    id = "wz_0X_WlW9Y",
                    title = "Safari Animals Adventure for Kids",
                    channelTitle = "National Geographic Kids",
                    thumbnailUrl = "https://img.youtube.com/vi/wz_0X_WlW9Y/0.jpg",
                    category = "Educational",
                    ageGroup = "KID",
                    isCustom = false
                ),
                VideoEntity(
                    id = "7sEAsdOfX4g",
                    title = "Why is Ice So Slippery? | Science for Kids",
                    channelTitle = "SciShow Kids",
                    thumbnailUrl = "https://img.youtube.com/vi/7sEAsdOfX4g/0.jpg",
                    category = "Educational",
                    ageGroup = "OLDER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "mQrlgH97vjM",
                    title = "The Solar System Song | Outer Space Learning",
                    channelTitle = "Kids Learning Tube",
                    thumbnailUrl = "https://img.youtube.com/vi/mQrlgH97vjM/0.jpg",
                    category = "Educational",
                    ageGroup = "OLDER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "Pz579_C80L0",
                    title = "أنشودة بابا جاب لي بالون - أناشيد الروضة الجميلة",
                    channelTitle = "أناشيد الروضة",
                    thumbnailUrl = "https://img.youtube.com/vi/Pz579_C80L0/0.jpg",
                    category = "Music",
                    ageGroup = "TODDLER",
                    isCustom = false
                ),
                VideoEntity(
                    id = "9xT_fV8_k20",
                    title = "قصص اطفال قبل النوم - الأسد والفأر الذكي",
                    channelTitle = "قصص وحكايات للأطفال",
                    thumbnailUrl = "https://img.youtube.com/vi/9xT_fV8_k20/0.jpg",
                    category = "Entertainment",
                    ageGroup = "KID",
                    isCustom = false
                )
            )
            videoDao.insertVideos(defaultVideos)
        }
    }

    // Add custom video by Parent after validation via Gemini API
    suspend fun addCustomVideo(urlOrId: String, title: String, channelTitle: String): GeminiClient.ValidationResult = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(urlOrId)
            ?: return@withContext GeminiClient.ValidationResult(
                isSafe = false,
                category = "Educational",
                ageGroup = "KID",
                explanation = "رابط اليوتيوب غير صالح، يرجى التحقق من الرابط."
            )

        // Call Gemini Safety Check
        val result = GeminiClient.validateVideo(videoId, title, channelTitle)

        if (result.isSafe) {
            val video = VideoEntity(
                id = videoId,
                title = title,
                channelTitle = channelTitle,
                thumbnailUrl = "https://img.youtube.com/vi/$videoId/0.jpg",
                category = result.category,
                ageGroup = result.ageGroup,
                isCustom = true,
                isBlocked = false
            )
            videoDao.insertVideo(video)
        }

        return@withContext result
    }

    suspend fun updateParentConfig(config: ParentConfigEntity) = withContext(Dispatchers.IO) {
        parentConfigDao.updateConfig(config)
    }

    suspend fun setVideoBlocked(videoId: String, isBlocked: Boolean) = withContext(Dispatchers.IO) {
        videoDao.updateBlockedStatus(videoId, isBlocked)
    }

    suspend fun addWatchHistory(videoId: String, videoTitle: String) = withContext(Dispatchers.IO) {
        watchHistoryDao.insertHistory(
            WatchHistoryEntity(
                videoId = videoId,
                videoTitle = videoTitle
            )
        )
    }

    suspend fun clearWatchHistory() = withContext(Dispatchers.IO) {
        watchHistoryDao.clearHistory()
    }

    suspend fun deleteVideo(videoId: String) = withContext(Dispatchers.IO) {
        videoDao.deleteVideo(videoId)
    }
}
