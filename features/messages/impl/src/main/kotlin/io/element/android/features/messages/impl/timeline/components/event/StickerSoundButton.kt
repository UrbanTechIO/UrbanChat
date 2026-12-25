/*
 * Copyright (c) 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components.event

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.timeline.media.LocalMediaDownloadContext
import io.element.android.features.messages.impl.timeline.model.event.StickerSound
import io.element.android.libraries.designsystem.theme.components.Icon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File

private const val PLAYS = 3

/**
 * Plays the sound of one sound sticker at a time, three times in a row, like WhatsApp. Sound stickers are silent until the
 * person taps the speaker.
 */
object StickerSoundPlayer {
    private var player: MediaPlayer? = null
    private val _playing = MutableStateFlow<String?>(null)

    /** The key of the sound that is playing now, or null. */
    val playing: StateFlow<String?> = _playing

    fun play(key: String, file: File) {
        stop()
        val mediaPlayer = MediaPlayer()
        var played = 0
        runCatching {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.setOnCompletionListener {
                played++
                if (played < PLAYS) it.start() else stop()
            }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            mediaPlayer.prepare()
            player = mediaPlayer
            _playing.value = key
            mediaPlayer.start()
        }.onFailure {
            Timber.w(it, "Could not play the sticker sound")
            runCatching { mediaPlayer.release() }
            player = null
            _playing.value = null
        }
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
        _playing.value = null
    }
}

/** The speaker on a sound sticker: tap to hear it (it is fetched the first time), tap again to stop. */
@Composable
internal fun StickerSoundButton(sound: StickerSound, modifier: Modifier = Modifier) {
    val key = sound.source.safeUrl
    val coordinator = LocalMediaDownloadContext.current.coordinator
    val scope = rememberCoroutineScope()
    val playing by StickerSoundPlayer.playing.collectAsState()
    val isPlaying = playing == key
    val loading = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // Leaving the screen with its sound playing stops it.
    DisposableEffect(key) { onDispose { if (StickerSoundPlayer.playing.value == key) StickerSoundPlayer.stop() } }
    Box(
        modifier = modifier
            .padding(4.dp)
            .size(32.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable {
                if (isPlaying) {
                    StickerSoundPlayer.stop()
                } else if (!loading.value) {
                    loading.value = true
                    scope.launch {
                        val file = coordinator.cachedSoundFile(sound.source, sound.mimeType)
                        loading.value = false
                        if (file != null) StickerSoundPlayer.play(key, file)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (loading.value) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
        } else {
            Icon(
                imageVector = if (isPlaying) CompoundIcons.VolumeOnSolid() else CompoundIcons.VolumeOffSolid(),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
