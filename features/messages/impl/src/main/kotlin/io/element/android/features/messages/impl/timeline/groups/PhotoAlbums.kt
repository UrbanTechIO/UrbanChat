/*
 * Copyright (c) 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.groups

import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.TimelineItemGroupPosition
import io.element.android.features.messages.impl.timeline.model.TimelineItemReadReceipts
import io.element.android.features.messages.impl.timeline.model.event.GalleryItem
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemGalleryContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemImageContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemVideoContent
import io.element.android.libraries.core.mimetype.MimeTypes.isMimeTypeAnimatedImage
import io.element.android.libraries.matrix.api.timeline.item.event.LocalEventSendState
import kotlinx.collections.immutable.toImmutableList
import kotlin.time.Duration.Companion.minutes

/** Fewer photos than this stay as separate messages. */
internal const val MIN_ALBUM_SIZE = 3

/** The longest pause between two photos of the same album. */
private val MAX_ALBUM_GAP = 2.minutes

/**
 * UrbanChat photo albums, for display only: runs of separate photo and video messages from the same person are shown as one grid.
 * The list is newest-first. The album row takes the identity of its newest message, and keeps every message in
 * [TimelineItemGalleryContent.albumEvents], oldest-first, so that each one can still be opened, replied to and deleted.
 */
internal fun List<TimelineItem>.mergePhotoAlbums(): List<TimelineItem> {
    val result = mutableListOf<TimelineItem>()
    val run = mutableListOf<TimelineItem.Event>()

    fun flushRun() {
        if (run.size < MIN_ALBUM_SIZE) result.addAll(run) else result.add(albumOf(run.asReversed()))
        run.clear()
    }

    for (item in this) {
        if (item is TimelineItem.Event && item.canJoinAlbum()) {
            val newer = run.lastOrNull()
            if (newer != null && !item.isSameAlbumAs(newer)) flushRun()
            run.add(item)
        } else {
            flushRun()
            result.add(item)
        }
    }
    flushRun()
    return result
}

/** The list with every album replaced by the messages it is made of. */
internal fun List<TimelineItem>.splitPhotoAlbums(): List<TimelineItem> = flatMap { item ->
    val albumEvents = (item as? TimelineItem.Event)?.albumEvents.orEmpty()
    if (albumEvents.isEmpty()) listOf(item) else albumEvents.asReversed()
}

/** The messages behind an album row, oldest-first. Empty for any other row. */
internal val TimelineItem.Event.albumEvents: List<TimelineItem.Event>
    get() = (content as? TimelineItemGalleryContent)?.albumEvents.orEmpty()

/** The message that actions on the whole row apply to: the newest one of an album, else the event itself. */
internal val TimelineItem.Event.actionTarget: TimelineItem.Event
    get() = albumEvents.lastOrNull() ?: this

/** A photo with anything of its own to show (caption, reaction, reply, warning, send state) stays a separate message. */
private fun TimelineItem.Event.canJoinAlbum(): Boolean {
    val hasPlainMedia = when (content) {
        is TimelineItemImageContent -> content.caption == null && content.formattedCaption == null && !content.mimeType.isMimeTypeAnimatedImage()
        is TimelineItemVideoContent -> content.caption == null && content.formattedCaption == null
        else -> false
    }
    return hasPlainMedia &&
        eventId != null &&
        (localSendState == null || localSendState is LocalEventSendState.Sent) &&
        reactionsState.reactions.isEmpty() &&
        inReplyTo == null &&
        threadInfo == null &&
        messageShield == null
}

private fun TimelineItem.Event.isSameAlbumAs(newer: TimelineItem.Event): Boolean {
    return senderId == newer.senderId && newer.sentTimeMillis - sentTimeMillis <= MAX_ALBUM_GAP.inWholeMilliseconds
}

private fun albumOf(oldestFirst: List<TimelineItem.Event>): TimelineItem.Event {
    val events = oldestFirst.toImmutableList()
    val newest = events.last()
    val startsBlock = events.first().groupPosition.isNew()
    val endsBlock = newest.groupPosition == TimelineItemGroupPosition.Last || newest.groupPosition == TimelineItemGroupPosition.None
    return newest.copy(
        content = TimelineItemGalleryContent(
            body = "",
            caption = null,
            formattedCaption = null,
            isEdited = false,
            items = events.map { it.toGalleryItem() }.toImmutableList(),
            albumEvents = events,
        ),
        groupPosition = when {
            startsBlock && endsBlock -> TimelineItemGroupPosition.None
            startsBlock -> TimelineItemGroupPosition.First
            else -> newest.groupPosition
        },
        readReceiptState = TimelineItemReadReceipts(events.flatMap { it.readReceiptState.receipts }.toImmutableList()),
    )
}

private fun TimelineItem.Event.toGalleryItem(): GalleryItem = when (content) {
    is TimelineItemImageContent -> GalleryItem(
        filename = content.filename,
        mimeType = content.mimeType,
        mediaSource = content.mediaSource,
        type = GalleryItem.Type.Image,
        thumbnailSource = content.thumbnailSource,
        width = content.width,
        height = content.height,
        thumbnailWidth = content.thumbnailWidth,
        thumbnailHeight = content.thumbnailHeight,
        blurhash = content.blurhash,
        eventId = eventId,
    )
    is TimelineItemVideoContent -> GalleryItem(
        filename = content.filename,
        mimeType = content.mimeType,
        mediaSource = content.mediaSource,
        type = GalleryItem.Type.Video,
        thumbnailSource = content.thumbnailSource,
        width = content.width,
        height = content.height,
        thumbnailWidth = content.thumbnailWidth,
        thumbnailHeight = content.thumbnailHeight,
        blurhash = content.blurHash,
        duration = content.duration,
        eventId = eventId,
    )
    else -> error("Only photos and videos can be part of an album")
}
