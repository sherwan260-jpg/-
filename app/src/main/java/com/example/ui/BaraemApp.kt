package com.example.ui

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ParentConfigEntity
import com.example.data.VideoEntity
import com.example.data.WatchHistoryEntity
import com.example.ui.theme.PlayfulCoral
import com.example.ui.theme.LeafGreen
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import kotlin.random.Random

// Sealed class for App Navigation
sealed class Screen {
    object Onboarding : Screen()
    object KidsHome : Screen()
    object Player : Screen()
    object ParentDashboard : Screen()
}

// Avatar options for children
data class KidAvatar(val id: Int, val emoji: String, val name: String, val color: Color)

val AVATARS = listOf(
    KidAvatar(1, "🦁", "سَبع البطل", Color(0xFFFFB74D)),
    KidAvatar(2, "🐰", "أرنوب السريع", Color(0xFFF06292)),
    KidAvatar(3, "🐼", "بندة الهادئ", Color(0xFF90A4AE)),
    KidAvatar(4, "🦊", "ثعلوب الذكي", Color(0xFFFF8A65)),
    KidAvatar(5, "🐨", "كوالا اللطيف", Color(0xFF81C784))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BaraemApp(viewModel: BaraemViewModel) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Onboarding) }
    var selectedKidAvatar by remember { mutableStateOf(AVATARS[0]) }

    val configState by viewModel.parentConfig.collectAsStateWithLifecycle()
    val isTimeExceeded by viewModel.isScreenTimeExceeded.collectAsStateWithLifecycle()
    val currentPlayingVideo by viewModel.currentPlayingVideo.collectAsStateWithLifecycle()

    // Handle back button presses in compose
    BackHandler {
        when (currentScreen) {
            Screen.ParentDashboard -> {
                viewModel.lockParentDashboard()
                currentScreen = Screen.Onboarding
            }
            Screen.Player -> {
                viewModel.stopPlaying()
                currentScreen = Screen.KidsHome
            }
            Screen.KidsHome -> {
                currentScreen = Screen.Onboarding
            }
            Screen.Onboarding -> {
                // Exit app or do nothing
            }
        }
    }

    // Direct redirection to exceed screen if screen limit is reached
    LaunchedEffect(isTimeExceeded) {
        if (isTimeExceeded && currentScreen != Screen.ParentDashboard) {
            currentScreen = Screen.KidsHome // Shows the overlay
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.95f)
                        )
                    )
                )
        ) {
            // Main Content Area
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                },
                label = "ScreenTransition"
            ) { targetScreen ->
                when (targetScreen) {
                    Screen.Onboarding -> {
                        OnboardingView(
                            onAvatarSelected = { avatar ->
                                selectedKidAvatar = avatar
                                currentScreen = Screen.KidsHome
                            },
                            onOpenParentDashboard = {
                                currentScreen = Screen.ParentDashboard
                            },
                            config = configState
                        )
                    }
                    Screen.KidsHome -> {
                        KidsHomeView(
                            viewModel = viewModel,
                            selectedAvatar = selectedKidAvatar,
                            onPlayVideo = { video ->
                                viewModel.startPlaying(video)
                                currentScreen = Screen.Player
                            },
                            onBackToWelcome = {
                                currentScreen = Screen.Onboarding
                            }
                        )
                    }
                    Screen.Player -> {
                        currentPlayingVideo?.let { video ->
                            VideoPlayerView(
                                video = video,
                                viewModel = viewModel,
                                onBack = {
                                    viewModel.stopPlaying()
                                    currentScreen = Screen.KidsHome
                                }
                            )
                        } ?: run {
                            currentScreen = Screen.KidsHome
                        }
                    }
                    Screen.ParentDashboard -> {
                        ParentDashboardView(
                            viewModel = viewModel,
                            onClose = {
                                viewModel.lockParentDashboard()
                                currentScreen = Screen.Onboarding
                            }
                        )
                    }
                }
            }

            // Global Screen-Time Block Overlay (Only active in children's section)
            if (isTimeExceeded && currentScreen != Screen.ParentDashboard) {
                ScreenTimeExceededOverlay(
                    onUnlock = { pin ->
                        if (viewModel.checkParentPin(pin)) {
                            viewModel.overrideScreenTimeOverride()
                            currentScreen = Screen.KidsHome
                            true
                        } else {
                            false
                        }
                    }
                )
            }
        }
    }
}

// ------------------------------------
// 1. WELCOME/ONBOARDING VIEW
// ------------------------------------
@Composable
fun OnboardingView(
    onAvatarSelected: (KidAvatar) -> Unit,
    onOpenParentDashboard: () -> Unit,
    config: ParentConfigEntity?
) {
    var showMathChallenge by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        // Parent Gate Button (Top End)
        Button(
            onClick = { showMathChallenge = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFEADDFF),
                contentColor = Color(0xFF21005D)
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .testTag("parent_gate_button")
        ) {
            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("بوابة الآباء 🛡️", fontWeight = FontWeight.Black, fontSize = 14.sp)
        }

        // Center Welcome Layout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Pulsing Logo
            val infiniteTransition = rememberInfiniteTransition(label = "LogoPulse")
            val scale by infiniteTransition.animateFloat(
                initialValue = 0.95f,
                targetValue = 1.05f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1500, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "Scale"
            )

            Box(
                modifier = Modifier
                    .size(140.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .shadow(12.dp, CircleShape, clip = false)
                    .background(Color.White, CircleShape)
                    .border(4.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.kids_tube_logo),
                    contentDescription = "BaraemTube Logo",
                    modifier = Modifier.size(140.dp),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "براعم تيوب",
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "عالم آمن، تعليمي ومسلي بدون إعلانات ✨",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
            )

            Text(
                text = "اختر صديقك المفضل وابدأ اللعب والتعلم:",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Kids Avatar Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.Center
            ) {
                AVATARS.forEach { avatar ->
                    Column(
                        modifier = Modifier
                            .padding(8.dp)
                            .clickable { onAvatarSelected(avatar) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .shadow(4.dp, CircleShape)
                                .background(avatar.color.copy(alpha = 0.2f), CircleShape)
                                .border(3.dp, avatar.color, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(avatar.emoji, fontSize = 38.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = avatar.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Footer info
        Text(
            text = "تطبيق حماية وبث آمن وخالٍ من الإعلانات تماماً للأطفال",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        )
    }

    // Adult Math Challenge Dialog
    if (showMathChallenge) {
        var num1 by remember { mutableStateOf(Random.nextInt(5, 15)) }
        var num2 by remember { mutableStateOf(Random.nextInt(5, 15)) }
        var userAnswer by remember { mutableStateOf("") }
        var isAnswerError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showMathChallenge = false },
            title = {
                Text(
                    "بوابة أولياء الأمور 🛡️",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Right
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        "للدخول، يرجى إثبات أنك شخص بالغ بحل هذه المسألة الحسابية البسيطة:",
                        fontSize = 14.sp,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("= ؟", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("$num2 + $num1", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    OutlinedTextField(
                        value = userAnswer,
                        onValueChange = {
                            userAnswer = it
                            isAnswerError = false
                        },
                        label = { Text("أدخل الناتج هنا") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = isAnswerError
                    )
                    if (isAnswerError) {
                        Text(
                            "إجابة خاطئة! حاول مجدداً.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = userAnswer.toIntOrNull()
                        if (parsed == (num1 + num2)) {
                            showMathChallenge = false
                            showPinDialog = true
                        } else {
                            isAnswerError = true
                        }
                    }
                ) {
                    Text("تأكيد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMathChallenge = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Parent PIN Verification Dialog
    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var isPinError by remember { mutableStateOf(false) }
        val correctPin = config?.parentPin ?: "1234"

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = {
                Text(
                    "أدخل رمز المرور الأبوي 🔑",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Right
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        "أدخل الرمز السري المخصص للتحكم الأبوي (الرمز الافتراضي هو 1234):",
                        fontSize = 14.sp,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it
                            isPinError = false
                        },
                        label = { Text("رمز المرور السري (PIN)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = isPinError
                    )
                    if (isPinError) {
                        Text(
                            "الرمز السري غير صحيح!",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput == correctPin) {
                            showPinDialog = false
                            onOpenParentDashboard()
                        } else {
                            isPinError = true
                        }
                    }
                ) {
                    Text("دخول")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

// ------------------------------------
// 2. KIDS HOME VIEW (THE SAFEST VIDEO LIST)
// ------------------------------------
@Composable
fun KidsHomeView(
    viewModel: BaraemViewModel,
    selectedAvatar: KidAvatar,
    onPlayVideo: (VideoEntity) -> Unit,
    onBackToWelcome: () -> Unit
) {
    val videos by viewModel.filteredVideos.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedAgeGroup by viewModel.selectedAgeGroup.collectAsStateWithLifecycle()
    val config by viewModel.parentConfig.collectAsStateWithLifecycle()
    val minutesUsed by viewModel.screenTimeMinutesUsedToday.collectAsStateWithLifecycle()

    val maxTime = config?.screenTimeLimitMinutes ?: 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Playful Kids Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Home / Exit icon
            IconButton(
                onClick = onBackToWelcome,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), CircleShape)
            ) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "الرجوع للرئيسية",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // Screen Time Bubble
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .border(
                        2.dp,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(
                    Icons.Filled.AccessTime,
                    contentDescription = "وقت الشاشة",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                val timeText = if (maxTime == 0) "مفتوح ♾️" else "${maxTime - minutesUsed} د متبقية"
                Text(
                    text = timeText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Hello Bubble
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(selectedAvatar.color.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                    .border(2.dp, selectedAvatar.color, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "مرحباً ${selectedAvatar.name}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(selectedAvatar.emoji, fontSize = 20.sp)
            }
        }

        // Parent Filter Constraints Banner (e.g. "فقط محتوى تعليمي مفعل")
        if (config?.filterEducationalOnly == true || config?.allowedAgeGroup != "ALL") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                val text = buildString {
                    append("حماية أبوية صارمة نشطة:")
                    if (config?.filterEducationalOnly == true) append(" فقط المحتوى التعليمي")
                    if (config?.allowedAgeGroup != "ALL") {
                        val ageArabic = when (config?.allowedAgeGroup) {
                            "TODDLER" -> " (عمر 0-4)"
                            "KID" -> " (عمر 5-8)"
                            "OLDER" -> " (عمر 9-12)"
                            else -> ""
                        }
                        append(ageArabic)
                    }
                }
                Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Kids Search Bar (Only visible if enabled in Parent Settings)
        if (config?.isSearchEnabled == true) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChanged(it) },
                placeholder = { Text("ابحث عن الفيديوهات الآمنة هنا...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("kids_search_bar"),
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    disabledContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Visual Category Filters Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val categories = mapOf(
                "All" to "🌟 الكل",
                "Educational" to "🎓 تعليمي",
                "Entertainment" to "🎡 ترفيهي",
                "Music" to "🎵 أناشيد"
            )

            categories.forEach { (key, arabicLabel) ->
                val isSelected = selectedCategory == key
                Box(
                    modifier = Modifier
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFD1E4FF),
                            RoundedCornerShape(24.dp)
                        )
                        .clickable { viewModel.onCategorySelected(key) }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = arabicLabel,
                        color = if (isSelected) Color.White else Color(0xFF001D36),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Kid Video Library Grid
        if (videos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("😴", fontSize = 64.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "لا توجد فيديوهات مطابقة للفلتر الآن!",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                    )
                    Text(
                        "اطلب من والديك إضافة بعض الفيديوهات من الإعدادات.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(videos, key = { it.id }) { video ->
                    VideoGridCard(video = video, onPlay = { onPlayVideo(video) })
                }
            }
        }
    }
}

@Composable
fun VideoGridCard(video: VideoEntity, onPlay: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPlay() }
            .shadow(6.dp, RoundedCornerShape(24.dp))
            .testTag("video_card_${video.id}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            // Image with play icon overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // Friendly Floating Play button overlay (Artistic Red)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.Center)
                        .background(Color(0xFFFF5A5A), CircleShape)
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "تشغيل",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Small Tag label (Category)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .background(Color(0xFFD1E4FF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val catArabic = when (video.category) {
                        "Educational" -> "تعليمي"
                        "Entertainment" -> "ترفيهي"
                        "Music" -> "أناشيد"
                        else -> video.category
                    }
                    Text(catArabic, fontSize = 10.sp, color = Color(0xFF001D36), fontWeight = FontWeight.Bold)
                }

                // Small Age label
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color(0xFFEADDFF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val ageArabic = when (video.ageGroup) {
                        "TODDLER" -> "0-4 سنوات"
                        "KID" -> "5-8 سنوات"
                        "OLDER" -> "9-12 سنة"
                        else -> "الكل"
                    }
                    Text(ageArabic, fontSize = 10.sp, color = Color(0xFF21005D), fontWeight = FontWeight.Bold)
                }
            }

            // Title and Channel Details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Text(
                    text = video.title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp,
                    textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Small user custom tag
                    if (video.isCustom) {
                        Text(
                            "مضاف من الأب",
                            fontSize = 8.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Text(
                        text = video.channelTitle,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ------------------------------------
// 3. AD-FREE IMMERSIVE VIDEO PLAYER VIEW
// ------------------------------------
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideoPlayerView(
    video: VideoEntity,
    viewModel: BaraemViewModel,
    onBack: () -> Unit
) {
    val config by viewModel.parentConfig.collectAsStateWithLifecycle()
    val minutesUsed by viewModel.screenTimeMinutesUsedToday.collectAsStateWithLifecycle()
    val maxTime = config?.screenTimeLimitMinutes ?: 60

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // WebView Player
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        domStorageEnabled = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                    }
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    
                    // ad-free simple embedded youtube url
                    val embedUrl = "https://www.youtube.com/embed/${video.id}?autoplay=1&fs=1&rel=0&modestbranding=1&iv_load_policy=3&controls=1"
                    loadUrl(embedUrl)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Overlay Title and Screen Time Countdown (Top Row)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Immersive Exit Play Button
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.9f),
                    contentColor = Color.Black
                ),
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("exit_player_button"),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "الخروج من الفيديو",
                    modifier = Modifier.size(24.dp)
                )
            }

            // Screen time warning bubble
            if (maxTime > 0) {
                val remTime = maxTime - minutesUsed
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null, tint = Color.Yellow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "$remTime د متبقية",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Video Title
            Text(
                text = video.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Right,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            )
        }
    }
}

// ------------------------------------
// 4. SCREEN-TIME EXCEEDED DIALOG/OVERLAY
// ------------------------------------
@Composable
fun ScreenTimeExceededOverlay(
    onUnlock: (String) -> Boolean
) {
    var pinValue by remember { mutableStateOf("") }
    var isPinError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.95f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Animated Sleeping Clock
            val infiniteTransition = rememberInfiniteTransition(label = "SleepingLogo")
            val translationY by infiniteTransition.animateFloat(
                initialValue = -10f,
                targetValue = 10f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "Float"
            )

            Text(
                "😴⏰💤",
                fontSize = 64.sp,
                modifier = Modifier.graphicsLayer(translationY = translationY)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "حان وقت الراحة واللعب! 🧸🚴",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = PlayfulCoral,
                textAlign = TextAlign.Center
            )

            Text(
                "لقد انتهى وقت الشاشة المحدد لك اليوم.\nحان الوقت لإراحة عينيك الجميلتين واللعب في الخارج مع عائلتك!",
                fontSize = 16.sp,
                lineHeight = 24.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Unlock Form for Parents
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.1f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .padding(4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "قسم خاص بالآباء: إضافة المزيد من الوقت",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = pinValue,
                        onValueChange = {
                            pinValue = it
                            isPinError = false
                        },
                        label = { Text("رمز المرور الأبوي (PIN)", color = Color.White) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = PlayfulCoral,
                            unfocusedIndicatorColor = Color.White.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = isPinError
                    )

                    if (isPinError) {
                        Text(
                            "رمز المرور السري غير صحيح!",
                            color = Color.Red,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val success = onUnlock(pinValue)
                            if (!success) {
                                isPinError = true
                            } else {
                                pinValue = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PlayfulCoral, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("إعادة تفعيل / زيادة الوقت", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ------------------------------------
// 5. SECURE PARENT DASHBOARD VIEW (MULTI-TAB)
// ------------------------------------
@Composable
fun ParentDashboardView(
    viewModel: BaraemViewModel,
    onClose: () -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0: Settings, 1: Videos, 2: History, 3: Add with AI
    val tabs = listOf("⚙️ الإعدادات", "📹 إدارة المحتوى", "📊 سجل المشاهدة", "🛡️ فحص الذكاء الاصطناعي")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        // Parent Dashboard Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Filled.Done, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("خروج وحفظ")
            }

            Text(
                "بوابة تحكم أولياء الأمور 🛡️",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Parent tabs selection
        TabRow(
            selectedTabIndex = activeTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = activeTab == index,
                    onClick = { activeTab = index },
                    text = {
                        Text(
                            title,
                            fontSize = 11.sp,
                            fontWeight = if (activeTab == index) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tab Content Router
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (activeTab) {
                0 -> ParentSettingsTab(viewModel)
                1 -> ParentVideosTab(viewModel)
                2 -> ParentHistoryTab(viewModel)
                3 -> ParentAiGuardTab(viewModel)
            }
        }
    }
}

// --- TAB 1: PARENT SETTINGS ---
@Composable
fun ParentSettingsTab(viewModel: BaraemViewModel) {
    val config by viewModel.parentConfig.collectAsStateWithLifecycle()

    config?.let { currentConfig ->
        var pinInput by remember { mutableStateOf(currentConfig.parentPin) }
        var timeLimitInput by remember { mutableStateOf(currentConfig.screenTimeLimitMinutes.toString()) }
        var allowedAgeGroup by remember { mutableStateOf(currentConfig.allowedAgeGroup) }
        var filterEducationalOnly by remember { mutableStateOf(currentConfig.filterEducationalOnly) }
        var isSearchEnabled by remember { mutableStateOf(currentConfig.isSearchEnabled) }

        var isSavedNotice by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            // General Settings Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.End) {
                    Text("الإعدادات العامة والأمان", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))

                    // PIN
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it },
                        label = { Text("رمز المرور السري (PIN)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Screen limit
                    OutlinedTextField(
                        value = timeLimitInput,
                        onValueChange = { timeLimitInput = it },
                        label = { Text("الحد اليومي لوقت الشاشة (بالدقائق) [ضع 0 لمفتوح]") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Content safety configuration card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.End) {
                    Text("إعدادات تصفية المحتوى", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Educational Only Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Switch(
                            checked = filterEducationalOnly,
                            onCheckedChange = { filterEducationalOnly = it }
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text("محتوى تعليمي فقط 🎓", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("تصفية كافة قنوات وأناشيد الترفيه وعرض التعليمي فقط", fontSize = 11.sp, color = Color.Gray)
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 8.dp))

                    // Search Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Switch(
                            checked = isSearchEnabled,
                            onCheckedChange = { isSearchEnabled = it }
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text("السماح للأطفال بالبحث 🔍", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("تمكين صندوق البحث في الصفحة الرئيسية للطفل ليرى النتائج الآمنة فقط", fontSize = 11.sp, color = Color.Gray)
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 8.dp))

                    // Content Age limits
                    Text("تقييد المحتوى لفئات عمرية محددة:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    val ageGroupOptions = mapOf(
                        "ALL" to "عرض جميع الفئات العمرية",
                        "TODDLER" to "البراعم الصغار فقط (0-4 سنوات)",
                        "KID" to "الأطفال الصغار (5-8 سنوات)",
                        "OLDER" to "الأطفال الأكبر سناً (9-12 سنة)"
                    )

                    ageGroupOptions.forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { allowedAgeGroup = key }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
                            RadioButton(
                                selected = allowedAgeGroup == key,
                                onClick = { allowedAgeGroup = key }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Save Settings
            Button(
                onClick = {
                    val limit = timeLimitInput.toIntOrNull() ?: 60
                    viewModel.updateSettings(
                        pin = pinInput,
                        screenTimeLimit = limit,
                        ageGroup = allowedAgeGroup,
                        eduOnly = filterEducationalOnly,
                        searchEnabled = isSearchEnabled
                    )
                    isSavedNotice = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("حفظ التعديلات 💾", fontWeight = FontWeight.Bold)
            }

            if (isSavedNotice) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LeafGreen.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = LeafGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تم حفظ كافة إعدادات الأمان والتحكم بنجاح!", color = LeafGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- TAB 2: VIDEO MANAGEMENT (BLOCKING/UNBLOCKING/DELETION) ---
@Composable
fun ParentVideosTab(viewModel: BaraemViewModel) {
    val videos by viewModel.allVideos.collectAsStateWithLifecycle()

    if (videos.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("لا توجد قنوات أو فيديوهات في المكتبة حالياً.", color = Color.Gray)
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(videos, key = { it.id }) { video ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Action buttons: Delete / Block
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Delete button (Only for custom user added videos)
                            if (video.isCustom) {
                                IconButton(
                                    onClick = { viewModel.deleteVideo(video.id) }
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف فيديو", tint = MaterialTheme.colorScheme.error)
                                }
                            }

                            // Block switch
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (video.isBlocked) "محظور 🚫" else "نشط ✅",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (video.isBlocked) MaterialTheme.colorScheme.error else LeafGreen,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                Switch(
                                    checked = !video.isBlocked,
                                    onCheckedChange = { isActive ->
                                        viewModel.toggleVideoBlocked(video.id, !isActive)
                                    }
                                )
                            }
                        }

                        // Video information details
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .weight(1f)
                            ) {
                                Text(
                                    text = video.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Right,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "${video.channelTitle} • ${video.ageGroup} • ${video.category}",
                                    fontSize = 10.sp,
                                    color = Color.Gray,
                                    textAlign = TextAlign.Right,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // Thumbnail
                            AsyncImage(
                                model = video.thumbnailUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- TAB 3: WATCH HISTORY ---
@Composable
fun ParentHistoryTab(viewModel: BaraemViewModel) {
    val history by viewModel.watchHistory.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { viewModel.clearHistory() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("مسح السجل")
            }

            Text("سجل مشاهدات الأطفال الأخير 📊", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        if (history.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("سجل المشاهدة فارغ حالياً.", color = Color.Gray)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(history) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(log.watchedAt))
                            Text(timeStr, fontSize = 11.sp, color = Color.Gray)

                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(
                                    log.videoTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Right,
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("رمز الفيديو: ${log.videoId}", fontSize = 10.sp, color = Color.Gray)
                            }

                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PlayfulCoral)
                        }
                    }
                }
            }
        }
    }
}

// --- TAB 4: GEMINI POWERED AI CONTENT GUARD & ADD VIDEO ---
@Composable
fun ParentAiGuardTab(viewModel: BaraemViewModel) {
    var videoUrl by remember { mutableStateOf("") }
    var videoTitle by remember { mutableStateOf("") }
    var channelName by remember { mutableStateOf("") }

    val isValidating by viewModel.isValidating.collectAsStateWithLifecycle()
    val validationResult by viewModel.validationResult.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            "فحص الفيديوهات الجديدة بالذكاء الاصطناعي 🛡️🤖",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 15.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Text(
            "أدخل تفاصيل أي فيديو من يوتيوب، وسيقوم نموذج الذكاء الاصطناعي Gemini بفحص سلامة المحتوى تلقائياً للتأكد من خلوه تماماً من لقطات العنف، الإعلانات المزعجة، التلميحات غير اللائقة، أو الرعب قبل السماح بعرضه للطفل.",
            fontSize = 12.sp,
            color = Color.Gray,
            textAlign = TextAlign.Right,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.End
            ) {
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("رابط الفيديو أو رمز الـ ID من يوتيوب") },
                    placeholder = { Text("https://www.youtube.com/watch?v=...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = videoTitle,
                    onValueChange = { videoTitle = it },
                    label = { Text("عنوان الفيديو (يمكن أن يكون باللغة العربية)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = channelName,
                    onValueChange = { channelName = it },
                    label = { Text("اسم القناة الناشرة") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (videoUrl.isNotBlank() && videoTitle.isNotBlank()) {
                            viewModel.validateAndAddVideo(
                                urlOrId = videoUrl,
                                title = videoTitle,
                                channelTitle = channelName.ifBlank { "قناة مخصصة" }
                            )
                        }
                    },
                    enabled = !isValidating && videoUrl.isNotBlank() && videoTitle.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isValidating) {
                        CircularProgressIndicator(size = 20.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("يجري فحص سلامة الفيديو...")
                    } else {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("فحص وإضافة بالذكاء الاصطناعي", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Validation result animations/display
        validationResult?.let { result ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (result.isSafe) LeafGreen.copy(alpha = 0.12f) else MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Small clean dismiss button
                        IconButton(onClick = { viewModel.clearValidationState() }) {
                            Icon(Icons.Filled.Cancel, contentDescription = "مسح النتائج")
                        }

                        // Success / Unsafe badge
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (result.isSafe) "تم الفحص: آمن للطفل 🛡️✅" else "تنبيه: محتوى غير ملائم للأطفال 🚫⚠️",
                                fontWeight = FontWeight.Bold,
                                color = if (result.isSafe) LeafGreen else MaterialTheme.colorScheme.error,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "تحليل الذكاء الاصطناعي Gemini:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Text(
                        text = result.explanation,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Right,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )

                    if (result.isSafe) {
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "الفئة العمرية: ${when(result.ageGroup) {
                                    "TODDLER" -> "البراعم (0-4)"
                                    "KID" -> "الأطفال (5-8)"
                                    "OLDER" -> "اليافعين (9-12)"
                                    else -> "الجميع"
                                }}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "التصنيف التلقائي: ${when(result.category) {
                                    "Educational" -> "تعليمي"
                                    "Entertainment" -> "ترفيهي"
                                    "Music" -> "أناشيد وموسيقى"
                                    else -> result.category
                                }}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "تم إضافته بنجاح إلى مكتبة الطفل كفيديو موثوق وآمن 🎉",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = LeafGreen,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    } else {
                        Text(
                            "لم يتم إضافة هذا الفيديو للمكتبة حفاظاً على سلامة طفلك من الإعلانات والمقاطع غير الملائمة.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

// Custom simple CircularProgressIndicator since standard requires different experimental setups occasionally
@Composable
fun CircularProgressIndicator(size: androidx.compose.ui.unit.Dp, color: Color) {
    Box(
        modifier = Modifier
            .size(size)
            .border(2.dp, color.copy(alpha = 0.2f), CircleShape)
            .border(2.dp, color, CircleShape) // Standard representation for mock progress
    )
}
