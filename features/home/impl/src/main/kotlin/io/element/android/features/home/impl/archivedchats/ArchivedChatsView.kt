/*
 * Copyright (c) 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.archivedchats

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.home.impl.R
import io.element.android.features.home.impl.components.RoomSummaryRow
import io.element.android.features.home.impl.roomlist.RoomListEvent
import io.element.android.libraries.designsystem.atomic.molecules.IconTitleSubtitleMolecule
import io.element.android.libraries.designsystem.components.BigIcon
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.designsystem.utils.lazyColumnContentPadding
import io.element.android.libraries.designsystem.utils.scaffoldScrollableContentInsets
import io.element.android.libraries.matrix.api.core.RoomId

/** The chats that were put away from the chat list. Tap one to open it; press and hold to bring it back to the list. */
@Composable
fun ArchivedChatsView(
    state: ArchivedChatsState,
    onBackClick: () -> Unit,
    onRoomClick: (RoomId) -> Unit,
    onUnarchiveRoom: (RoomId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                titleStr = stringResource(R.string.screen_archived_chats_title),
                navigationIcon = { BackButton(onClick = onBackClick) },
            )
        },
        content = { padding ->
            Box(
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .fillMaxSize(),
            ) {
                if (state.rooms.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 48.dp), contentAlignment = Alignment.Center) {
                        IconTitleSubtitleMolecule(
                            title = stringResource(R.string.screen_archived_chats_empty_title),
                            subTitle = stringResource(R.string.screen_archived_chats_empty_subtitle),
                            iconStyle = BigIcon.Style.Default(CompoundIcons.ExportArchive()),
                        )
                    }
                } else {
                    LazyColumn(contentPadding = lazyColumnContentPadding) {
                        item {
                            Text(
                                text = stringResource(R.string.screen_archived_chats_hint),
                                style = ElementTheme.typography.fontBodySmRegular,
                                color = ElementTheme.colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        items(
                            items = state.rooms,
                            key = { it.id },
                            contentType = { it.displayType },
                        ) { room ->
                            RoomSummaryRow(
                                room = room,
                                hideInviteAvatars = state.hideInvitesAvatars,
                                isInviteSeen = true,
                                onClick = { onRoomClick(it.roomId) },
                                eventSink = { event ->
                                    if (event is RoomListEvent.ShowContextMenu) {
                                        onUnarchiveRoom(event.roomSummary.roomId)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        contentWindowInsets = scaffoldScrollableContentInsets,
    )
}
