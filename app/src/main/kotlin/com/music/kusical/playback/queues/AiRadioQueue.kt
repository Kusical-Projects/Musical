package iad1tya.kusical.music.playback.queues

import android.content.Context
import androidx.media3.common.MediaItem
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import iad1tya.kusical.music.constants.AiProviderKey
import iad1tya.kusical.music.constants.OpenRouterApiKey
import iad1tya.kusical.music.constants.OpenRouterBaseUrlKey
import iad1tya.kusical.music.constants.OpenRouterModelKey
import iad1tya.kusical.music.db.InternalDatabase
import iad1tya.kusical.music.extensions.toMediaItem
import iad1tya.kusical.music.models.MediaMetadata
import iad1tya.kusical.music.utils.dataStore
import iad1tya.kusical.music.utils.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

class AiRadioQueue(
    private val context: Context,
    private val seedSong: MediaMetadata,
    private val seedTitle: String,
    private val seedArtist: String,
) : Queue {
    private val client = OkHttpClient.Builder().build()
    private val database = InternalDatabase.newInstance(context)
    private var queuedItems = mutableListOf<MediaItem>()
    private var exhausted = false

    override val preloadItem: MediaMetadata = seedSong

    override suspend fun getInitialStatus(): Queue.Status = withContext(Dispatchers.IO) {
        val aiItems = tryAiGeneration(
            seedTitle = seedTitle,
            seedArtist = seedArtist,
            recentSongs = getRecentHistory(),
            count = 15
        )

        if (aiItems.isNotEmpty()) {
            queuedItems.addAll(aiItems)
            Queue.Status(
                title = "AI Radio",
                items = aiItems,
                mediaItemIndex = 0,
            )
        } else {
            Timber.tag(TAG).w("AI generation failed, falling back to YouTube queue")
            val fallback = YouTubeQueue.radio(seedSong)
            val fallbackStatus = fallback.getInitialStatus()
            queuedItems.addAll(fallbackStatus.items)
            fallbackStatus
        }
    }

    override fun hasNextPage(): Boolean = !exhausted

    override suspend fun nextPage(): List<MediaItem> = withContext(Dispatchers.IO) {
        if (exhausted) return@withContext emptyList()

        val existingTitles = queuedItems.mapNotNull { it.mediaMetadata?.title?.toString() }.take(20)
        val aiItems = tryAiGeneration(
            seedTitle = seedTitle,
            seedArtist = seedArtist,
            recentSongs = getRecentHistory() + existingTitles,
            count = 10
        )

        if (aiItems.isEmpty()) {
            exhausted = true
            return@withContext emptyList()
        }

        queuedItems.addAll(aiItems)
        aiItems
    }

    private suspend fun tryAiGeneration(
        seedTitle: String,
        seedArtist: String,
        recentSongs: List<String>,
        count: Int
    ): List<MediaItem> {
        val apiKey = context.dataStore.get(OpenRouterApiKey, "")
        if (apiKey.isEmpty()) return emptyList()

        val baseUrl = context.dataStore.get(OpenRouterBaseUrlKey, "https://openrouter.ai/api/v1/chat/completions")
        val model = context.dataStore.get(OpenRouterModelKey, "google/gemini-2.5-flash-lite")

        val prompt = buildPrompt(seedTitle, seedArtist, recentSongs, count)

        return try {
            val responseText = callLlm(apiKey, baseUrl, model, prompt)
            parseAndResolve(responseText, count)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "AI queue generation failed")
            emptyList()
        }
    }

    private fun buildPrompt(seedTitle: String, seedArtist: String, recentSongs: List<String>, count: Int): String {
        return buildString {
            appendLine("You are a DJ building a radio queue. The user just played a song and you need to suggest songs that flow well next.")
            appendLine()
            appendLine("NOW PLAYING: \"$seedTitle\" by $seedArtist")
            appendLine()
            if (recentSongs.isNotEmpty()) {
                appendLine("RECENTLY PLAYED (avoid repeating these):")
                recentSongs.take(15).forEach { appendLine("  - $it") }
                appendLine()
            }
            appendLine("Suggest exactly $count songs that would flow well after \"$seedTitle\". Consider:")
            appendLine("- Similar energy and mood")
            appendLine("- Same genre or complementary genres")
            appendLine("- Artists the listener might also enjoy")
            appendLine("- A natural progression (don't just suggest the same artist)")
            appendLine()
            appendLine("IMPORTANT: Output ONLY a valid JSON array. No markdown, no explanations.")
            appendLine("""Example: [{"title": "Song Name", "artist": "Artist Name"}]""")
        }
    }

    private suspend fun callLlm(apiKey: String, baseUrl: String, model: String, prompt: String): String {
        val requestBody = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url(baseUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(requestBody)
            .build()

        return withContext(Dispatchers.IO) {
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) throw Exception("LLM request failed: ${response.code}")
            val body = response.body?.string() ?: throw Exception("Empty response")
            val json = JSONObject(body)
            json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }

    private suspend fun parseAndResolve(responseText: String, count: Int): List<MediaItem> {
        val cleanJson = responseText.replace("```json", "").replace("```", "").trim()
        val jsonArray = try {
            JSONArray(cleanJson)
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Failed to parse AI response")
            return emptyList()
        }

        val resolved = mutableListOf<MediaItem>()
        for (i in 0 until minOf(jsonArray.length(), count)) {
            val obj = jsonArray.optJSONObject(i) ?: continue
            val title = obj.optString("title")
            val artist = obj.optString("artist")
            if (title.isBlank()) continue

            val result = searchSong(title, artist)
            if (result != null) {
                resolved.add(result.toMediaItem())
            }
        }
        return resolved
    }

    private suspend fun searchSong(title: String, artist: String): SongItem? {
        val queries = listOf("$title $artist", title, "$artist $title")
        for (query in queries) {
            val result = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val topResult = result?.items?.firstOrNull() as? SongItem
            if (topResult != null) return topResult
        }
        return null
    }

    private suspend fun getRecentHistory(): List<String> {
        val events = database.events().firstOrNull()?.take(10) ?: return emptyList()
        return events.mapNotNull { event ->
            val song = event.song ?: return@mapNotNull null
            "${song.song.title} by ${song.artists.joinToString { it.name }}"
        }.distinct()
    }

    companion object {
        private const val TAG = "AiRadioQueue"
    }
}
