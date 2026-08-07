package iad1tya.kusical.music.ai

import android.content.Context
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import iad1tya.kusical.music.constants.AiProviderKey
import iad1tya.kusical.music.constants.OpenRouterApiKey
import iad1tya.kusical.music.constants.OpenRouterBaseUrlKey
import iad1tya.kusical.music.constants.OpenRouterModelKey
import iad1tya.kusical.music.constants.DeeplApiKey
import iad1tya.kusical.music.db.InternalDatabase
import iad1tya.kusical.music.db.entities.PlaylistEntity
import iad1tya.kusical.music.db.entities.PlaylistSongMap
import iad1tya.kusical.music.db.entities.Song
import iad1tya.kusical.music.db.entities.SongEntity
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
import java.time.LocalDateTime

object AiRecommendationHelper {
    private val client = OkHttpClient()

    private const val PLAYLIST_NAME = "Recommended by AI"

    suspend fun generateRecommendations(
        context: Context,
        onLog: (suspend (String) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val database = InternalDatabase.newInstance(context)

        onLog?.invoke("Analyzing your listening history...")

        // 1. Gather diverse user taste profile
        val topSongs: List<Song> = database.topSongs(15).firstOrNull() ?: emptyList()
        val likedSongs: List<Song> = database.likedSongsByPlayTimeAsc().firstOrNull()?.take(10) ?: emptyList()
        val topArtists = database.allArtistsByPlayTime().firstOrNull()?.take(10) ?: emptyList()
        val recentEvents = database.events().firstOrNull()?.take(10) ?: emptyList()
        val forgotten = database.forgottenFavorites().firstOrNull()?.take(5) ?: emptyList()

        if (topSongs.isEmpty() && likedSongs.isEmpty()) {
            onLog?.invoke("Not enough listening history found.")
            return@withContext
        }

        // Build diverse seed list: top songs + liked + forgotten favorites, deduped
        val seedSongs = (topSongs + likedSongs + forgotten)
            .distinctBy { it.song.id }
            .take(25)

        val tasteList = seedSongs.map { songObj ->
            "${songObj.song.title} by ${songObj.artists.joinToString { artist -> artist.name }}"
        }

        // Build artist profile
        val artistList = topArtists.map { it.artist.name }

        // Build recent context
        val recentList = recentEvents.mapNotNull { event ->
            val song = event.song ?: return@mapNotNull null
            "${song.song.title} by ${song.artists.joinToString { a -> a.name }}"
        }.distinct().take(5)

        val prompt = buildString {
            appendLine("You are a music recommendation expert. Analyze this user's listening profile and suggest songs they would enjoy.")
            appendLine()
            appendLine("LISTENING PROFILE:")
            appendLine()
            append("Top Artists: ")
            appendLine(artistList.joinToString(", "))
            appendLine()
            appendLine("Most Played Songs:")
            tasteList.take(15).forEach { appendLine("  - $it") }
            if (recentList.isNotEmpty()) {
                appendLine()
                appendLine("Recently Played:")
                recentList.forEach { appendLine("  - $it") }
            }
            appendLine()
            appendLine("Based on this profile, recommend 20 songs the user would enjoy.")
            appendLine("IMPORTANT GUIDELINES:")
            appendLine("1. Recommend songs the user has NOT already listened to — check their top songs above and avoid duplicates.")
            appendLine("2. Include variety: suggest songs across different genres, eras, and moods that match their taste.")
            appendLine("3. Mix of well-known hits and lesser-known gems for discovery.")
            appendLine("4. Prioritize songs that are likely available on YouTube Music.")
            appendLine()
            appendLine("You MUST output ONLY a valid JSON array of objects. Do NOT include markdown, explanations, or any text outside the JSON.")
            appendLine()
            appendLine("Example format:")
            appendLine("""[{"title": "Song Name", "artist": "Artist Name"}]""")
        }

        // 2. Query AI Provider
        onLog?.invoke("Connecting to AI Provider...")
        val aiProvider = context.dataStore.get(AiProviderKey, "OpenRouter")
        val jsonOutput = if (aiProvider == "Puter") {
            "[]"
        } else {
            val apiKey = context.dataStore.get(OpenRouterApiKey, "")
            val baseUrl = context.dataStore.get(OpenRouterBaseUrlKey, "https://openrouter.ai/api/v1/chat/completions")
            val model = context.dataStore.get(OpenRouterModelKey, "google/gemini-2.5-flash-lite")

            if (apiKey.isEmpty()) {
                onLog?.invoke("API Key is missing.")
                return@withContext
            }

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

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                onLog?.invoke("AI Request failed: ${response.code}")
                return@withContext
            }

            val responseString = response.body?.string() ?: return@withContext
            val responseJson = JSONObject(responseString)
            val choices = responseJson.optJSONArray("choices") ?: return@withContext
            choices.optJSONObject(0)?.optJSONObject("message")?.optString("content") ?: "[]"
        }

        // Clean output just in case of markdown formatting
        val cleanJsonStr = jsonOutput.replace("```json", "").replace("```", "").trim()

        val jsonArray = try {
            onLog?.invoke("Parsing AI response...")
            JSONArray(cleanJsonStr)
        } catch (e: Exception) {
            e.printStackTrace()
            onLog?.invoke("Failed to parse AI output.")
            return@withContext
        }

        // 3. Resolve with InnerTube and Save
        val resolvedSongs = mutableListOf<SongItem>()
        val totalSongs = jsonArray.length()
        onLog?.invoke("Found $totalSongs songs. Searching InnerTube...")

        for (i in 0 until totalSongs) {
            val item = jsonArray.optJSONObject(i) ?: continue
            val title = item.optString("title")
            val artist = item.optString("artist")
            if (title.isNotEmpty()) {
                onLog?.invoke("Searching [${i + 1}/$totalSongs]: $title - $artist")
                val result = searchSong(title, artist)
                if (result != null) {
                    resolvedSongs.add(result)
                } else {
                    onLog?.invoke("  Could not find: $title - $artist")
                }
            }
        }

        if (resolvedSongs.isEmpty()) {
            onLog?.invoke("Failed to find any of the suggested songs.")
            return@withContext
        }

        // 4. Update Playlist
        onLog?.invoke("Updating playlist...")
        var playlist = database.searchPlaylists(PLAYLIST_NAME).firstOrNull()?.find { it.playlist.name == PLAYLIST_NAME }?.playlist
        if (playlist == null) {
            playlist = PlaylistEntity(
                name = PLAYLIST_NAME,
                bookmarkedAt = java.time.LocalDateTime.now(),
                isLocal = true,
                isEditable = true
            )
            database.insert(playlist)
        } else {
            database.clearPlaylist(playlist.id)
        }

        resolvedSongs.forEachIndexed { index, songItem ->
            val songEntity = SongEntity(
                id = songItem.id,
                title = songItem.title,
                duration = songItem.duration ?: 0,
                thumbnailUrl = songItem.thumbnail
            )
            database.insert(songEntity)
            database.insert(PlaylistSongMap(playlistId = playlist.id, songId = songItem.id, position = index))
        }

        onLog?.invoke("Done! Added ${resolvedSongs.size} songs.")
    }

    private suspend fun searchSong(title: String, artist: String): SongItem? {
        // Try exact match with artist
        val queries = listOf(
            "$title $artist",
            title,
            "$artist $title"
        )

        for (query in queries) {
            val result = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val topResult = result?.items?.firstOrNull() as? SongItem
            if (topResult != null) return topResult
        }

        return null
    }
}
