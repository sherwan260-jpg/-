package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.api.GeminiClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class BaraemViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "BaraemViewModel"

    private val db = AppDatabase.getDatabase(application)
    private val repository = BaraemRepository(
        videoDao = db.videoDao(),
        parentConfigDao = db.parentConfigDao(),
        watchHistoryDao = db.watchHistoryDao()
    )

    // UI States
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All") // "All", "Educational", "Entertainment", "Music"
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _selectedAgeGroup = MutableStateFlow("ALL") // "ALL", "TODDLER", "KID", "OLDER"
    val selectedAgeGroup = _selectedAgeGroup.asStateFlow()

    // Config and Video Flows
    val parentConfig: StateFlow<ParentConfigEntity?> = repository.parentConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = repository.watchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVideos: StateFlow<List<VideoEntity>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered Video List for Kids View
    val filteredVideos: StateFlow<List<VideoEntity>> = combine(
        repository.unblockedVideos,
        _searchQuery,
        _selectedCategory,
        _selectedAgeGroup,
        parentConfig
    ) { unblockedList, query, category, ageGroup, config ->
        if (config == null) return@combine emptyList<VideoEntity>()

        unblockedList.filter { video ->
            // Parent general content filtering
            val matchesParentAge = when (config.allowedAgeGroup) {
                "ALL" -> true
                else -> video.ageGroup == config.allowedAgeGroup
            }
            val matchesParentEdu = !config.filterEducationalOnly || video.category == "Educational"

            // Local user interactive filtering
            val matchesCategory = category == "All" || video.category == category
            val matchesAgeGroup = ageGroup == "ALL" || video.ageGroup == ageGroup

            // Search query filter (if enabled by parent)
            val matchesSearch = !config.isSearchEnabled || query.isBlank() || 
                    video.title.contains(query, ignoreCase = true) || 
                    video.channelTitle.contains(query, ignoreCase = true)

            matchesParentAge && matchesParentEdu && matchesCategory && matchesAgeGroup && matchesSearch
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active screen state variables
    private val _currentPlayingVideo = MutableStateFlow<VideoEntity?>(null)
    val currentPlayingVideo = _currentPlayingVideo.asStateFlow()

    // Screen Time tracking
    private val _screenTimeMinutesUsedToday = MutableStateFlow(0)
    val screenTimeMinutesUsedToday = _screenTimeMinutesUsedToday.asStateFlow()

    private val _isScreenTimeExceeded = MutableStateFlow(false)
    val isScreenTimeExceeded = _isScreenTimeExceeded.asStateFlow()

    // Active Timer Job for tracking active watching duration
    private var screenTimeJob: Job? = null

    // Parent PIN Unlocked state
    private val _isParentUnlocked = MutableStateFlow(false)
    val isParentUnlocked = _isParentUnlocked.asStateFlow()

    // AI validation states
    private val _validationResult = MutableStateFlow<GeminiClient.ValidationResult?>(null)
    val validationResult = _validationResult.asStateFlow()

    private val _isValidating = MutableStateFlow(false)
    val isValidating = _isValidating.asStateFlow()

    init {
        viewModelScope.launch {
            repository.initializeDatabaseIfEmpty()
            resetScreenTimeIfNewDay()
        }
    }

    private suspend fun resetScreenTimeIfNewDay() {
        val currentDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val config = repository.parentConfig.firstOrNull() ?: return
        if (config.lastResetDate != currentDate) {
            _screenTimeMinutesUsedToday.value = 0
            _isScreenTimeExceeded.value = false
            repository.updateParentConfig(config.copy(lastResetDate = currentDate))
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: String) {
        _selectedCategory.value = category
    }

    fun onAgeGroupSelected(ageGroup: String) {
        _selectedAgeGroup.value = ageGroup
    }

    // Playback logic
    fun startPlaying(video: VideoEntity) {
        _currentPlayingVideo.value = video
        viewModelScope.launch {
            repository.addWatchHistory(video.id, video.title)
        }
        startScreenTimeTracker()
    }

    fun stopPlaying() {
        _currentPlayingVideo.value = null
        stopScreenTimeTracker()
    }

    // Screen Time tracker: Increments minutes used while actively playing video
    private fun startScreenTimeTracker() {
        screenTimeJob?.cancel()
        screenTimeJob = viewModelScope.launch {
            while (_currentPlayingVideo.value != null) {
                // In a production app, this would be 60000ms (1 minute).
                // For demonstrating screen limits and responsive UI safely in preview,
                // let's simulate a tick every 15 seconds representing 1 minute of screen time!
                delay(15000)
                val config = parentConfig.value ?: continue
                if (config.screenTimeLimitMinutes > 0) {
                    _screenTimeMinutesUsedToday.value += 1
                    if (_screenTimeMinutesUsedToday.value >= config.screenTimeLimitMinutes) {
                        _isScreenTimeExceeded.value = true
                        stopPlaying()
                        break
                    }
                }
            }
        }
    }

    private fun stopScreenTimeTracker() {
        screenTimeJob?.cancel()
        screenTimeJob = null
    }

    // Parent Dashboard Authentication
    fun checkParentPin(pin: String): Boolean {
        val correctPin = parentConfig.value?.parentPin ?: "1234"
        val success = pin == correctPin
        _isParentUnlocked.value = success
        return success
    }

    fun lockParentDashboard() {
        _isParentUnlocked.value = false
    }

    // Parent configuration updates
    fun updateSettings(
        pin: String,
        screenTimeLimit: Int,
        ageGroup: String,
        eduOnly: Boolean,
        searchEnabled: Boolean
    ) {
        viewModelScope.launch {
            val config = parentConfig.value ?: ParentConfigEntity()
            val updated = config.copy(
                parentPin = pin,
                screenTimeLimitMinutes = screenTimeLimit,
                allowedAgeGroup = ageGroup,
                filterEducationalOnly = eduOnly,
                isSearchEnabled = searchEnabled
            )
            repository.updateParentConfig(updated)
            // Also update local exceeded condition immediately if the parent increased screen time!
            if (screenTimeLimit == 0 || _screenTimeMinutesUsedToday.value < screenTimeLimit) {
                _isScreenTimeExceeded.value = false
            }
        }
    }

    // AI powered content validator
    fun validateAndAddVideo(urlOrId: String, title: String, channelTitle: String) {
        viewModelScope.launch {
            _isValidating.value = true
            _validationResult.value = null
            try {
                val result = repository.addCustomVideo(urlOrId, title, channelTitle)
                _validationResult.value = result
            } catch (e: Exception) {
                Log.e(TAG, "Error in validateAndAddVideo", e)
                _validationResult.value = GeminiClient.ValidationResult(
                    isSafe = false,
                    category = "Educational",
                    ageGroup = "KID",
                    explanation = "فشل فحص الأمان بالذكاء الاصطناعي بسبب خطأ في الشبكة."
                )
            } finally {
                _isValidating.value = false
            }
        }
    }

    fun clearValidationState() {
        _validationResult.value = null
    }

    fun toggleVideoBlocked(videoId: String, isBlocked: Boolean) {
        viewModelScope.launch {
            repository.setVideoBlocked(videoId, isBlocked)
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            repository.deleteVideo(videoId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
        }
    }

    fun overrideScreenTimeOverride() {
        // Allows parents to temporarily bypass or extend the time from lock screen
        _screenTimeMinutesUsedToday.value = 0
        _isScreenTimeExceeded.value = false
    }
}
