/*
 * Copyright (c) 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.groups

import com.google.common.truth.Truth.assertThat
import io.element.android.features.messages.impl.timeline.aTimelineItemEvent
import io.element.android.features.messages.impl.timeline.aTimelineItemReactions
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemImageContent
import org.junit.Test

class PhotoAlbumsTest {
    private fun aPhoto(reactions: Int = 0) = aTimelineItemEvent(
        content = aTimelineItemImageContent(),
        timelineItemReactions = aTimelineItemReactions(count = reactions),
    )

    @Test
    fun `three photos become one album and can be split again`() {
        val photos = listOf(aPhoto(), aPhoto(), aPhoto())

        val merged = photos.mergePhotoAlbums()

        assertThat(merged).hasSize(1)
        val album = merged.first() as TimelineItem.Event
        assertThat(album.albumEvents).containsExactlyElementsIn(photos.reversed()).inOrder()
        assertThat(album.actionTarget).isEqualTo(photos.first())
        assertThat(album.isEvent(photos.last().eventId)).isTrue()
        assertThat(merged.splitPhotoAlbums()).containsExactlyElementsIn(photos).inOrder()
    }

    @Test
    fun `two photos stay separate`() {
        val photos = listOf(aPhoto(), aPhoto())

        assertThat(photos.mergePhotoAlbums()).isEqualTo(photos)
    }

    @Test
    fun `a photo with a reaction stays on its own`() {
        val photos = listOf(aPhoto(), aPhoto(reactions = 1), aPhoto())

        assertThat(photos.mergePhotoAlbums()).isEqualTo(photos)
    }
}
