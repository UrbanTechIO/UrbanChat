/*
 * Copyright (c) 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.archivedchats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import dev.zacsweers.metro.Inject
import io.element.android.features.home.impl.datasource.RoomListDataSource
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.ui.safety.rememberHideInvitesAvatar
import io.element.android.libraries.preferences.api.store.SessionPreferencesStore
import io.element.android.libraries.urbanextras.UrbanExtras
import io.element.android.libraries.urbanextras.archive.ArchivedChats
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Inject
class ArchivedChatsPresenter(
    private val client: MatrixClient,
    private val roomListDataSource: RoomListDataSource,
    private val sessionPreferencesStore: SessionPreferencesStore,
) : Presenter<ArchivedChatsState> {
    @Composable
    override fun present(): ArchivedChatsState {
        val hideInvitesAvatar by client.rememberHideInvitesAvatar()
        val archivedIds by remember { ArchivedChats.get(UrbanExtras.context).roomIds }.collectAsState()
        // A locked chat never shows here, so archiving does not reveal it.
        val lockedRoomIds by remember { sessionPreferencesStore.lockedRoomIds() }.collectAsState(emptySet())
        val allSummaries by remember { roomListDataSource.roomSummariesFlow }.collectAsState(persistentListOf())
        val rooms = remember(allSummaries, archivedIds, lockedRoomIds) {
            allSummaries.filter { archivedIds.contains(it.roomId.value) && !lockedRoomIds.contains(it.roomId) }.toImmutableList()
        }
        return ArchivedChatsState(rooms = rooms, hideInvitesAvatars = hideInvitesAvatar)
    }
}
