package com.example.api

import android.util.Log
import com.example.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GeminiClient {
    private const val TAG = "GeminiClient"
    private const val MODEL_NAME = "gemini-3.5-flash"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    data class ValidationResult(
        val isSafe: Boolean,
        val category: String, // "Educational", "Entertainment", "Music"
        val ageGroup: String, // "TODDLER", "KID", "OLDER"
        val explanation: String
    )

    suspend fun validateVideo(videoId: String, title: String, channelTitle: String): ValidationResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API key is not configured. Falling back to default safe validation.")
            return@withContext ValidationResult(
                isSafe = true,
                category = "Educational",
                ageGroup = "KID",
                explanation = "تم التفعيل التلقائي في وضع عدم الاتصال بالذكاء الاصطناعي."
            )
        }

        val prompt = """
            You are a strict parental control content filter for 'BaraemTube', an ad-free kids YouTube app.
            Analyze the following video details and determine if it is 100% safe for children, its category, and recommended age group.

            Rules for Safe Content:
            - Absolutely NO adult content, adult humor, mature references, violence, scary themes (like horror, creepy characters, Siren Head, Huggy Wuggy, or scary challenges), bad language, dangerous stunts, commercial advertisements, or aggressive marketing.
            - Content must be educational, positive, playful, or musical/nursery rhyme.
            - If safe, set SAFE to true. If unsafe, set SAFE to false.

            Video Title: $title
            Channel Name: $channelTitle
            Video URL/ID: $videoId

            Your response must strictly follow this format (do not add markdown, quotes, or any other conversational text):
            [SAFE] true OR false
            [CATEGORY] Educational OR Entertainment OR Music
            [AGE_GROUP] TODDLER OR KID OR OLDER
            [EXPLANATION] A brief 1-sentence description in Arabic of why it is safe or unsafe and what it is about.
        """.trimIndent()

        try {
            val jsonBody = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", prompt)
                            })
                        })
                    })
                }
                put("contents", contentsArray)
            }

            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent?key=$apiKey")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP error: ${response.code}")
                }
                val responseBody = response.body?.string() ?: ""
                val jsonResponse = JSONObject(responseBody)
                val textResponse = jsonResponse
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                Log.d(TAG, "Gemini safety response: $textResponse")
                parseResponse(textResponse)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error calling Gemini API", e)
            // Fallback default: If title has clear bad words, block, otherwise let it pass as safe for now
            val isLikelySafe = !title.lowercase().contains("horror") && 
                               !title.lowercase().contains("creepy") && 
                               !title.lowercase().contains("scary") && 
                               !title.lowercase().contains("huggy wuggy")
            ValidationResult(
                isSafe = isLikelySafe,
                category = "Educational",
                ageGroup = "KID",
                explanation = "تم فحص الأمان محلياً لعدم توفر اتصال بالخادم."
            )
        }
    }

    private fun parseResponse(text: String): ValidationResult {
        var isSafe = true
        var category = "Educational"
        var ageGroup = "KID"
        var explanation = "محتوى آمن وملائم للطفل."

        val lines = text.split("\n")
        for (line in lines) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("[SAFE]") -> {
                    val value = trimmed.replace("[SAFE]", "").trim().lowercase()
                    isSafe = value.contains("true")
                }
                trimmed.startsWith("[CATEGORY]") -> {
                    val value = trimmed.replace("[CATEGORY]", "").trim().uppercase()
                    category = when {
                        value.contains("MUSIC") -> "Music"
                        value.contains("ENTERTAINMENT") -> "Entertainment"
                        else -> "Educational"
                    }
                }
                trimmed.startsWith("[AGE_GROUP]") -> {
                    val value = trimmed.replace("[AGE_GROUP]", "").trim().uppercase()
                    ageGroup = when {
                        value.contains("TODDLER") -> "TODDLER"
                        value.contains("OLDER") -> "OLDER"
                        else -> "KID"
                    }
                }
                trimmed.startsWith("[EXPLANATION]") -> {
                    explanation = trimmed.replace("[EXPLANATION]", "").trim()
                }
            }
        }

        return ValidationResult(isSafe, category, ageGroup, explanation)
    }
}
