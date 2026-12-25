/*
 * Copyright (c) 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.media

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.di.CacheDirectory
import io.element.android.libraries.di.RoomScope
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.matrix.api.media.MatrixMediaLoader
import io.element.android.libraries.matrix.api.media.MediaDownloadProgress
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.api.media.toFile
import io.element.android.libraries.mediaupload.api.SentMediaStash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Automatic "download to Gallery" for images and videos, both sent and received — no manual
 * button, no tap required. Used by
 * [io.element.android.features.messages.impl.timeline.components.event.TimelineItemVideoView]
 * (which also shows a progress overlay while downloading, and plays back the saved local copy
 * once done) and [io.element.android.features.messages.impl.timeline.components.event.TimelineItemImageView]
 * (which saves silently in the background, with no visible change to how the image is shown).
 *
 * "Downloaded" status is derived from whether a matching file actually exists at its
 * deterministic Gallery destination (see [GalleryMediaLookup]), not from in-memory state alone —
 * so it survives leaving and re-entering the room (which recreates this [RoomScope]-scoped
 * coordinator). [ensureDownloaded] performs that check once per media item, and downloads+saves
 * it if it isn't there yet.
 *
 * The Gallery folder/filename scheme itself lives in [GalleryMediaLookup] rather than inline here,
 * so the media viewer (a lower-level module that can't depend on this RoomScope-scoped,
 * Compose-state-heavy class) can still look up an already-saved file — see
 * [io.element.android.libraries.mediaviewer.api.local.LocalGalleryMediaResolver], which is what
 * lets viewing a just-sent photo still work while offline.
 */
sealed interface MediaDownloadState {
    data object NotDownloaded : MediaDownloadState
    data class Downloading(val startTimeMs: Long) : MediaDownloadState
    data object Downloaded : MediaDownloadState
    data object Failed : MediaDownloadState
}

interface MediaDownloadCoordinator {
    /** Read inside a `@Composable`: backed by Compose snapshot state, so reads are observed. */
    fun stateFor(mediaSource: MediaSource): MediaDownloadState

    /**
     * Real bytes downloaded so far, polled directly off the SDK's own temp-download directory on
     * disk (there's no API for this — see this file's own top-level comment). Null when
     * [stateFor] isn't [MediaDownloadState.Downloading], or briefly at the very start of one
     * before the first poll finds a plausible file to track.
     */
    fun bytesDownloadedFor(mediaSource: MediaSource): Long?

    /**
     * Stops an in-flight download started by [ensureDownloaded]. The media is then left as [MediaDownloadState.Failed], which
     * the UI treats like "not downloaded": it can still be streamed from the server by tapping it.
     */
    fun cancelDownload(mediaSource: MediaSource)

    /** The local Gallery file's content URI, once [stateFor] reports [MediaDownloadState.Downloaded]. */
    fun localUriFor(mediaSource: MediaSource): Uri?

    /**
     * Confirms the file behind [localUriFor] is still actually there right before playing it back
     * — it may have been deleted from the Gallery after we last checked. Returns true if it's
     * still present. If it's gone, resets [stateFor] back to [MediaDownloadState.NotDownloaded]
     * (and re-arms [ensureDownloaded]) instead of the UI getting stuck pointing at a dead file.
     */
    fun verifyLocalFileStillExists(mediaSource: MediaSource): Boolean

    /**
     * Checks whether [mediaSource] was already saved to the Gallery (in a previous session or
     * earlier in this one) and, if so, moves [stateFor] straight to
     * [MediaDownloadState.Downloaded] with [localUriFor] populated. If it wasn't, downloads it and
     * saves it into the device's public Gallery — in an "UrbanChat" subfolder under the matching
     * category for [mimeType] (DCIM/UrbanImages, DCIM/UrbanVideos, or Download), split further
     * into a `Sent`/`Received` subfolder per [isSent]. No-ops on repeat calls for the same
     * [mediaSource]. Call once when an image or video attachment first appears.
     */
    fun ensureDownloaded(
        mediaSource: MediaSource,
        mimeType: String,
        filename: String,
        fileExtension: String,
        isSent: Boolean,
    )

    /**
     * For a media we sent ourselves: once the event has its server address, saves the copy kept at send time into the
     * Sent folder of the Gallery and moves [stateFor] to [MediaDownloadState.Downloaded], so it plays from the device
     * instead of being downloaded back. Does nothing when the item is not sent yet or no copy was kept (older items).
     */
    fun ensureSentSaved(
        mediaSource: MediaSource,
        mimeType: String,
        filename: String,
        fileExtension: String,
        fileSize: Long?,
    ) = Unit

    /**
     * A small playable copy of [mediaSource] kept in the app cache, for video notes that loop inside the chat. Null if it
     * cannot be fetched (yet), for instance while our own note is still uploading.
     */
    suspend fun cachedVideoFile(mediaSource: MediaSource, mimeType: String, filename: String): File? = null

    /** The audio of a sound sticker as a local file (downloaded and, in encrypted chats, decrypted once), or null if it cannot be fetched. */
    suspend fun cachedSoundFile(mediaSource: MediaSource, mimeType: String): File? = null
}

@ContributesBinding(RoomScope::class)
class DefaultMediaDownloadCoordinator(
    @ApplicationContext private val context: Context,
    @CacheDirectory private val cacheDirectory: File,
    private val mediaLoader: MatrixMediaLoader,
    private val galleryMediaLookup: GalleryMediaLookup,
    @SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
    private val sentMediaStash: SentMediaStash,
) : MediaDownloadCoordinator {
    // Compose SnapshotStateMap: reads inside a @Composable are automatically observed, same as
    // any other Compose state, without needing a wrapping Flow/StateFlow here.
    private val states = mutableStateMapOf<String, MediaDownloadState>()
    private val localUris = mutableStateMapOf<String, Uri>()

    // Plain (non-Compose) guard so [ensureDownloaded] only ever kicks off one existence
    // check/download per media item, regardless of how many times the composable recomposes.
    private val checkedKeys = ConcurrentHashMap.newKeySet<String>()

    // The running download job per media item, so it can be cancelled from the UI.
    private val downloadJobs = ConcurrentHashMap<String, Job>()

    override fun stateFor(mediaSource: MediaSource): MediaDownloadState {
        return states[mediaSource.safeUrl] ?: MediaDownloadState.NotDownloaded
    }

    override fun bytesDownloadedFor(mediaSource: MediaSource): Long? {
        return MediaDownloadProgress.get(mediaSource)?.downloadedBytes
    }

    override fun cancelDownload(mediaSource: MediaSource) {
        val key = mediaSource.safeUrl
        downloadJobs.remove(key)?.cancel()
        MediaDownloadProgress.clear(key)
        if (states[key] is MediaDownloadState.Downloading) {
            states[key] = MediaDownloadState.Failed
        }
    }

    override fun localUriFor(mediaSource: MediaSource): Uri? {
        return localUris[mediaSource.safeUrl]
    }

    override fun verifyLocalFileStillExists(mediaSource: MediaSource): Boolean {
        val key = mediaSource.safeUrl
        val uri = localUris[key] ?: return false
        val exists = runCatchingExceptions {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { true }
        }.getOrNull() ?: false
        if (!exists) {
            localUris.remove(key)
            states.remove(key)
            checkedKeys.remove(key)
        }
        return exists
    }

    override fun ensureDownloaded(
        mediaSource: MediaSource,
        mimeType: String,
        filename: String,
        fileExtension: String,
        isSent: Boolean,
    ) {
        val key = mediaSource.safeUrl
        if (!checkedKeys.add(key)) return
        sessionCoroutineScope.launch {
            val destination = with(galleryMediaLookup) { mimeType.mediaSaveDestination(isSent) }
            val galleryFilename = with(galleryMediaLookup) { key.deterministicGalleryFilename(fileExtension) }
            val existingUri = runCatchingExceptions {
                galleryMediaLookup.findExistingGalleryUri(destination, galleryFilename)
            }.getOrNull()
            if (existingUri != null && galleryMediaLookup.isIntact(existingUri, mimeType)) {
                localUris[key] = existingUri
                states[key] = MediaDownloadState.Downloaded
            } else {
                // Saved earlier but cut off in the middle: remove it and download it again.
                if (existingUri != null) galleryMediaLookup.deleteGalleryEntry(existingUri)
                startDownload(mediaSource, mimeType, filename, fileExtension, isSent)
            }
        }
    }

    override fun ensureSentSaved(
        mediaSource: MediaSource,
        mimeType: String,
        filename: String,
        fileExtension: String,
        fileSize: Long?,
    ) {
        val key = mediaSource.safeUrl
        // Still uploading: the event has no server address yet.
        if (!key.startsWith("mxc")) return
        if (!checkedKeys.add(key)) return
        sessionCoroutineScope.launch {
            val destination = with(galleryMediaLookup) { mimeType.mediaSaveDestination(isSent = true) }
            val sentKey = galleryMediaLookup.sentMediaKey(filename, fileSize)
            val galleryFilename = with(galleryMediaLookup) { sentKey.deterministicGalleryFilename(fileExtension) }
            val existingUri = runCatchingExceptions {
                galleryMediaLookup.findExistingGalleryUri(destination, galleryFilename)
            }.getOrNull()
            if (existingUri != null) {
                localUris[key] = existingUri
                states[key] = MediaDownloadState.Downloaded
                return@launch
            }
            val stashed = sentMediaStash.take(filename, fileSize)
            if (stashed == null) {
                Timber.d("No local copy kept for this sent media, it will be downloaded when opened")
                return@launch
            }
            val savedUri = runCatchingExceptions {
                galleryMediaLookup.saveToGallery(stashed, sentKey, fileExtension, mimeType, isSent = true)
            }.onFailure { Timber.e(it, "Failed to save sent media to gallery") }.getOrNull()
            if (savedUri != null) {
                localUris[key] = savedUri
                states[key] = MediaDownloadState.Downloaded
                stashed.delete()
            }
        }
    }

    override suspend fun cachedVideoFile(mediaSource: MediaSource, mimeType: String, filename: String): File? {
        val target = File(File(cacheDirectory, "videonotes").also { it.mkdirs() }, "${mediaSource.safeUrl.hashCode().toUInt()}.mp4")
        if (target.exists() && target.length() > 0) return target
        return runCatchingExceptions {
            mediaLoader.downloadMediaFile(source = mediaSource, mimeType = mimeType, filename = filename).getOrThrow().use { mediaFile ->
                mediaFile.toFile().copyTo(target, overwrite = true)
            }
        }.onFailure { Timber.d(it, "Video note not available yet") }.getOrNull()
    }

    override suspend fun cachedSoundFile(mediaSource: MediaSource, mimeType: String): File? {
        val extension = when {
            mimeType.contains("mpeg") -> "mp3"
            mimeType.contains("ogg") || mimeType.contains("opus") -> "ogg"
            mimeType.contains("wav") -> "wav"
            mimeType.contains("webm") -> "webm"
            else -> "m4a"
        }
        val target = File(File(cacheDirectory, "stickersounds").also { it.mkdirs() }, "${mediaSource.safeUrl.hashCode().toUInt()}.$extension")
        if (target.exists() && target.length() > 0) return target
        return runCatchingExceptions {
            mediaLoader.downloadMediaFile(source = mediaSource, mimeType = mimeType, filename = target.name).getOrThrow().use { mediaFile ->
                mediaFile.toFile().copyTo(target, overwrite = true)
            }
        }.onFailure { Timber.d(it, "Sticker sound not available") }.getOrNull()
    }

    private fun startDownload(
        mediaSource: MediaSource,
        mimeType: String,
        filename: String,
        fileExtension: String,
        isSent: Boolean,
    ) {
        val key = mediaSource.safeUrl
        val current = states[key]
        if (current is MediaDownloadState.Downloading || current is MediaDownloadState.Downloaded) return
        states[key] = MediaDownloadState.Downloading(startTimeMs = System.currentTimeMillis())
        val job = sessionCoroutineScope.launch {
            mediaLoader.downloadMediaFile(
                source = mediaSource,
                mimeType = mimeType,
                filename = filename,
                // The saved Gallery copy is the keeper, so don't also keep the downloaded file in the app cache.
                useCache = false,
                trackProgress = true,
            ).fold(
                onSuccess = { mediaFile ->
                    val savedUri = runCatchingExceptions {
                        mediaFile.use { galleryMediaLookup.saveToGallery(mediaFile.toFile(), key, fileExtension, mimeType, isSent) }
                    }.onFailure {
                        Timber.e(it, "Failed to save downloaded media to gallery")
                    }.getOrNull()
                    if (savedUri != null) {
                        localUris[key] = savedUri
                        states[key] = MediaDownloadState.Downloaded
                    } else {
                        states[key] = MediaDownloadState.Failed
                    }
                },
                onFailure = {
                    Timber.e(it, "Failed to download media")
                    states[key] = MediaDownloadState.Failed
                },
            )
        }
        downloadJobs[key] = job
        job.invokeOnCompletion { downloadJobs.remove(key, job) }
    }
}
