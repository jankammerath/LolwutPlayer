package com.kammerath.LolwutPlayer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import com.kammerath.LolwutPlayer.databinding.ActivityPlayerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private var player: ExoPlayer? = null
    private var loadJob: Job? = null
    private var resumeIndex = 0
    private var resumePositionMs = C.TIME_UNSET
    private val prefs by lazy { getSharedPreferences("player", MODE_PRIVATE) }
    private var subtitlesEnabled: Boolean
        get() = prefs.getBoolean(PREF_SUBTITLES, true)
        set(value) = prefs.edit().putBoolean(PREF_SUBTITLES, value).apply()

    private val hideControls = Runnable { binding.controls.isVisible = false }

    private val url: String by lazy { requireNotNull(intent.getStringExtra(EXTRA_URL)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enterImmersiveMode()

        savedInstanceState?.let {
            resumeIndex = it.getInt(STATE_INDEX)
            resumePositionMs = it.getLong(STATE_POSITION, C.TIME_UNSET)
        }

        binding.root.setOnClickListener { showControls() }
        binding.exitButton.setOnClickListener { finish() }
        binding.subtitlesButton.setOnClickListener {
            subtitlesEnabled = !subtitlesEnabled
            player?.let(::applySubtitleSetting)
            updateSubtitlesButton()
            showControls()
        }
        updateSubtitlesButton()
    }

    override fun onStart() {
        super.onStart()
        initializePlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_INDEX, resumeIndex)
        outState.putLong(STATE_POSITION, resumePositionMs)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    private fun initializePlayer() {
        val exoPlayer = ExoPlayer.Builder(this).build().also {
            it.addListener(playerListener)
            it.playWhenReady = true
            applySubtitleSetting(it)
        }
        player = exoPlayer
        binding.playerView.player = exoPlayer

        loadJob = lifecycleScope.launch {
            val items = try {
                buildMediaItems(url)
            } catch (e: Exception) {
                showError(getString(R.string.playlist_error, e.message ?: e.javaClass.simpleName))
                return@launch
            }
            if (items.isEmpty()) {
                showError(getString(R.string.playlist_empty))
                return@launch
            }
            val startIndex = resumeIndex.coerceIn(0, items.lastIndex)
            exoPlayer.setMediaItems(items, startIndex, resumePositionMs)
            exoPlayer.prepare()
        }
    }

    private fun releasePlayer() {
        loadJob?.cancel()
        player?.let {
            if (it.mediaItemCount > 0) {
                resumeIndex = it.currentMediaItemIndex
                // Live streams should rejoin at the live edge rather than a stale position.
                resumePositionMs = if (it.isCurrentMediaItemLive) C.TIME_UNSET else it.currentPosition.coerceAtLeast(0)
            }
            it.removeListener(playerListener)
            it.release()
        }
        player = null
        binding.playerView.player = null
    }

    private suspend fun buildMediaItems(url: String): List<MediaItem> {
        if (!StreamUrl.isM3uPlaylist(url)) return listOf(mediaItem(url))
        val content = withContext(Dispatchers.IO) { download(url) }
        return when (val playlist = M3uPlaylist.parse(content, url)) {
            M3uPlaylist.Hls -> listOf(mediaItem(url, MimeTypes.APPLICATION_M3U8))
            is M3uPlaylist.Entries -> playlist.urls.map { mediaItem(it) }
        }
    }

    private fun mediaItem(url: String, mimeType: String? = null): MediaItem =
        MediaItem.Builder()
            .setUri(url)
            .setMimeType(
                mimeType ?: when {
                    StreamUrl.isHls(url) -> MimeTypes.APPLICATION_M3U8
                    StreamUrl.isTransportStream(url) -> MimeTypes.VIDEO_MP2T
                    else -> null
                }
            )
            .build()

    private fun download(url: String): String {
        if (url.startsWith("content:") || url.startsWith("file:")) {
            return contentResolver.openInputStream(android.net.Uri.parse(url))
                ?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot open $url")
        }
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            showError(getString(R.string.playback_error, error.errorCodeName))
        }

        override fun onTracksChanged(tracks: Tracks) {
            player?.let { selectSubtitleTrackIfNeeded(it, tracks) }
            updateSubtitlesButton()
        }
    }

    private fun applySubtitleSetting(player: Player) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .build()
        if (subtitlesEnabled) selectSubtitleTrackIfNeeded(player, player.currentTracks)
    }

    // By default ExoPlayer only shows subtitles flagged as default/forced, so pick one explicitly.
    private fun selectSubtitleTrackIfNeeded(player: Player, tracks: Tracks) {
        if (!subtitlesEnabled) return
        val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT && it.isSupported }
        if (textGroups.isEmpty() || textGroups.any { it.isSelected }) return
        val group = textGroups.firstOrNull { it.getTrackFormat(0).language?.startsWith("de") == true }
            ?: textGroups.first()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
    }

    private fun updateSubtitlesButton() {
        val available = player?.currentTracks?.isTypeSupported(C.TRACK_TYPE_TEXT) == true
        binding.subtitlesButton.isEnabled = available
        binding.subtitlesButton.alpha = if (available) 1f else 0.5f
        binding.subtitlesButton.setText(if (subtitlesEnabled) R.string.subtitles_on else R.string.subtitles_off)
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        binding.root.removeCallbacks(hideControls)
        binding.controls.isVisible = true
    }

    private fun showControls() {
        binding.controls.isVisible = true
        binding.root.removeCallbacks(hideControls)
        binding.root.postDelayed(hideControls, CONTROLS_TIMEOUT_MS)
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, binding.root).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val STATE_INDEX = "index"
        private const val STATE_POSITION = "position"
        private const val PREF_SUBTITLES = "subtitles_enabled"
        private const val CONTROLS_TIMEOUT_MS = 4_000L
        private const val TIMEOUT_MS = 15_000

        fun intent(context: Context, url: String): Intent =
            Intent(context, PlayerActivity::class.java).putExtra(EXTRA_URL, url)
    }
}
