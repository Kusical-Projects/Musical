

package iad1tya.kusical.music.playback

import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest

import android.content.Context
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import com.music.innertube.YouTube
import iad1tya.kusical.music.constants.AudioQuality
import iad1tya.kusical.music.constants.AudioQualityKey
import iad1tya.kusical.music.constants.IpVersionKey
import com.music.innertube.models.IpVersion
import okhttp3.Dns
import java.net.InetAddress
import java.net.Inet4Address
import java.net.Inet6Address
import iad1tya.kusical.music.db.MusicDatabase
import iad1tya.kusical.music.db.entities.FormatEntity
import iad1tya.kusical.music.db.entities.LyricsEntity
import iad1tya.kusical.music.db.entities.SongEntity
import iad1tya.kusical.music.di.DownloadCache
import iad1tya.kusical.music.di.PlayerCache
import iad1tya.kusical.music.lyrics.LyricsHelper
import iad1tya.kusical.music.models.MediaMetadata
import iad1tya.kusical.music.ui.utils.resize
import iad1tya.kusical.music.utils.YTPlayerUtils
import iad1tya.kusical.music.utils.enumPreference
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import timber.log.Timber
import java.time.LocalDateTime
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadUtil
@Inject
constructor(
    @ApplicationContext context: Context,
    val database: MusicDatabase,
    val databaseProvider: DatabaseProvider,
    @DownloadCache val downloadCache: SimpleCache,
    @PlayerCache val playerCache: SimpleCache,
    private val lyricsHelper: LyricsHelper,
) {
    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!
    private val downloadQuality by enumPreference(context, iad1tya.kusical.music.constants.DownloadQualityKey, iad1tya.kusical.music.constants.DownloadQuality.YOUTUBE)
    private val ipVersion by enumPreference(context, IpVersionKey, IpVersion.IPV4)
    private val songUrlCache = HashMap<String, Pair<String, Long>>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val downloads = MutableStateFlow<Map<String, Download>>(emptyMap())

    private val dataSourceFactory =
        ResolvingDataSource.Factory(
            ChunkingDataSourceFactory(
                OkHttpDataSource.Factory(
                    OkHttpClient.Builder()
                        .dns(object : Dns {
                            override fun lookup(hostname: String): List<InetAddress> {
                                val addresses = Dns.SYSTEM.lookup(hostname)
                                return when (this@DownloadUtil.ipVersion) {
                                    IpVersion.IPV4 -> addresses.filter { it is Inet4Address }.ifEmpty { addresses }
                                    IpVersion.IPV6 -> addresses.filter { it is Inet6Address }.ifEmpty { addresses }
                                    IpVersion.AUTO -> addresses
                                }
                            }
                        })
                        .proxy(YouTube.proxy)
                        .proxyAuthenticator { _, response ->
                            YouTube.proxyAuth?.let { auth ->
                                response.request.newBuilder()
                                    .header("Proxy-Authorization", auth)
                                    .build()
                            } ?: response.request
                        }
                        .build(),
                )
            )
        ) { dataSpec ->
            val mediaId = dataSpec.key ?: error("No media id")

            songUrlCache["${mediaId}_${downloadQuality.name}"]?.takeIf { it.second > System.currentTimeMillis() }?.let {
                return@Factory dataSpec.withUri(it.first.toUri())
            }

            val playbackData = runBlocking(Dispatchers.IO) {
                YTPlayerUtils.playerResponseForPlayback(
                    mediaId,
                    audioQuality = when (downloadQuality) {
                        iad1tya.kusical.music.constants.DownloadQuality.LOSSLESS -> AudioQuality.LOSSLESS
                        else -> AudioQuality.OPUS
                    },
                    connectivityManager = connectivityManager,
                    context = context,
                    isDownload = true
                )
            }.getOrThrow()
            val format = playbackData.format

            val existingFormat = runBlocking(Dispatchers.IO) { database.format(mediaId).firstOrNull() }

            database.query {
                upsert(
                    FormatEntity(
                        id = mediaId,
                        itag = format.itag,
                        mimeType = format.mimeType.split(";")[0],
                        codecs = format.mimeType.split("codecs=").getOrNull(1)?.removeSurrounding("\"") ?: "opus",
                        bitrate = format.bitrate,
                        sampleRate = format.audioSampleRate,
                        contentLength = format.contentLength ?: 0L,
                        loudnessDb = existingFormat?.loudnessDb ?: playbackData.audioConfig?.loudnessDb,
                        perceptualLoudnessDb = existingFormat?.perceptualLoudnessDb ?: playbackData.audioConfig?.perceptualLoudnessDb,
                        streamUrl = playbackData.streamUrl,
                        playbackUrl = playbackData.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                    ),
                )

                val now = LocalDateTime.now()
                val existing = getSongByIdBlocking(mediaId)?.song

                val updatedSong = if (existing != null) {
                    existing.copy(
                        dateDownload = existing.dateDownload ?: now,
                        thumbnailUrl = existing.thumbnailUrl ?: playbackData.videoDetails?.thumbnail?.thumbnails?.lastOrNull()?.url?.resize(1200, 1200)
                    )
                } else {
                    SongEntity(
                        id = mediaId,
                        title = playbackData.videoDetails?.title ?: "Unknown",
                        duration = playbackData.videoDetails?.lengthSeconds?.toIntOrNull() ?: 0,
                        thumbnailUrl = playbackData.videoDetails?.thumbnail?.thumbnails?.lastOrNull()?.url?.resize(1200, 1200),
                        dateDownload = now,
                        isDownloaded = false
                    )
                }

                upsert(updatedSong)

                
                updatedSong.thumbnailUrl?.let { url ->
                    val request = ImageRequest.Builder(context)
                        .data(url)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                    SingletonImageLoader.get(context).enqueue(request)
                }
            }

            val streamUrl = playbackData.streamUrl

            songUrlCache["${mediaId}_${downloadQuality.name}"] = streamUrl to playbackData.streamExpiresInSeconds * 1000L
            dataSpec.withUri(streamUrl.toUri())
        }

    val downloadNotificationHelper =
        DownloadNotificationHelper(context, ExoDownloadService.CHANNEL_ID)

    @OptIn(DelicateCoroutinesApi::class)
    val downloadManager: DownloadManager =
        DownloadManager(
            context,
            databaseProvider,
            downloadCache,
            dataSourceFactory,
            Executors.newFixedThreadPool(3)
        ).apply {
            maxParallelDownloads = 3
            addListener(
                object : DownloadManager.Listener {
                    override fun onDownloadChanged(
                        downloadManager: DownloadManager,
                        download: Download,
                        finalException: Exception?,
                    ) {
                        downloads.update { map ->
                            map.toMutableMap().apply {
                                set(download.request.id, download)
                            }
                        }

                        scope.launch {
                            when (download.state) {
                                Download.STATE_COMPLETED -> {
                                    database.updateDownloadedInfo(download.request.id, true, LocalDateTime.now())
                                    prefetchLyrics(download.request.id)
                                }
                                Download.STATE_FAILED,
                                Download.STATE_STOPPED,
                                Download.STATE_REMOVING -> {
                                    database.updateDownloadedInfo(download.request.id, false, null)
                                }
                                else -> {
                                }
                            }
                        }
                    }
                }
            )
        }

    init {
        val result = mutableMapOf<String, Download>()
        downloadManager.downloadIndex.getDownloads().use { cursor ->
            while (cursor.moveToNext()) {
                result[cursor.download.request.id] = cursor.download
            }
        }
        downloads.value = result
        backfillDownloadedLyrics()
    }

    fun getDownload(songId: String): Flow<Download?> = downloads.map { it[songId] }

    private suspend fun prefetchLyrics(mediaId: String) {
        try {
            val existing = database.lyrics(mediaId).first()
            if (existing != null && existing.lyrics != LyricsEntity.LYRICS_NOT_FOUND) return
            val dbSong = database.song(mediaId).first() ?: return
            val metadata = MediaMetadata(
                id = dbSong.song.id,
                title = dbSong.song.title,
                artists = dbSong.artists.map { artist -> MediaMetadata.Artist(artist.id, artist.name) },
                duration = dbSong.song.duration,
                thumbnailUrl = dbSong.thumbnailUrl,
            )
            val lyricsResult = lyricsHelper.getLyrics(metadata)
            if (lyricsResult.lyrics != LyricsEntity.LYRICS_NOT_FOUND) {
                database.query {
                    upsert(LyricsEntity(id = mediaId, lyrics = lyricsResult.lyrics, provider = lyricsResult.provider))
                }
            }
        } catch (e: Exception) {
            // lyrics prefetch is best-effort
        }
    }

    /**
     * Fetch lyrics for every already-downloaded song that has none (or only the
     * LYRICS_NOT_FOUND sentinel). Covers downloads that predate the
     * download-complete prefetch so they work offline too.
     */
    private fun backfillDownloadedLyrics() {
        scope.launch {
            try {
                val downloaded = database.downloadedSongsByCreateDateAsc().first()
                for (dbSong in downloaded) {
                    prefetchLyrics(dbSong.song.id)
                }
            } catch (e: Exception) {
                Timber.tag("DownloadUtil").w(e, "Lyrics backfill failed")
            }
        }
    }

    fun release() {
        scope.cancel()
    }
}
