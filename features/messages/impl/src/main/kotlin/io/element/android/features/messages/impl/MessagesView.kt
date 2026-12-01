/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.location.api.LiveLocationSharingBanner
import io.element.android.features.messages.api.timeline.voicemessages.composer.VoiceMessageComposerEvent
import io.element.android.features.messages.impl.actionlist.ActionListEvent
import io.element.android.features.messages.impl.actionlist.ActionListView
import io.element.android.features.messages.impl.actionlist.model.TimelineItemAction
import io.element.android.features.messages.impl.crypto.identity.IdentityChangeStateView
import io.element.android.features.messages.impl.link.LinkEvent
import io.element.android.features.messages.impl.link.LinkView
import io.element.android.features.messages.impl.messagecomposer.AttachmentsBottomSheet
import io.element.android.features.messages.impl.messagecomposer.DisabledComposerView
import io.element.android.features.messages.impl.messagecomposer.MessageComposerEvent
import io.element.android.features.messages.impl.messagecomposer.MessageComposerView
import io.element.android.features.messages.impl.messagecomposer.suggestions.SuggestionsPickerView
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerState
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerView
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerViewDefaults
import io.element.android.features.messages.impl.stickers.StickerController
import io.element.android.features.messages.impl.stickers.StickerSendingIndicator
import io.element.android.features.messages.impl.stickers.StickerTray
import io.element.android.features.messages.impl.timeline.FOCUS_ON_PINNED_EVENT_DEBOUNCE_DURATION_IN_MILLIS
import io.element.android.features.messages.impl.timeline.TimelineEvent
import io.element.android.features.messages.impl.timeline.TimelineView
import io.element.android.features.messages.impl.timeline.aGroupedEvents
import io.element.android.features.messages.impl.timeline.aTimelineItemDaySeparator
import io.element.android.features.messages.impl.timeline.aTimelineItemEvent
import io.element.android.features.messages.impl.timeline.aTimelineState
import io.element.android.features.messages.impl.timeline.components.CallMenuItem
import io.element.android.features.messages.impl.timeline.components.customreaction.CustomReactionEvent
import io.element.android.features.messages.impl.timeline.components.reactionsummary.ReactionSummaryEvent
import io.element.android.features.messages.impl.timeline.components.reactionsummary.ReactionSummaryView
import io.element.android.features.messages.impl.timeline.components.receipt.bottomsheet.ReadReceiptBottomSheet
import io.element.android.features.messages.impl.timeline.components.receipt.bottomsheet.ReadReceiptBottomSheetEvent
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.TimelineItemGroupPosition
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemStateEventContent
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemTextContent
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.res.pluralStringResource
import io.element.android.features.forward.api.PendingForwards
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextBasedContent
import io.element.android.features.messages.impl.extras.ContactPickerSheet
import io.element.android.features.messages.impl.timeline.selection.MessageSelection
import io.element.android.features.messages.impl.topbars.MessagesViewTopBar
import io.element.android.features.messages.impl.topbars.liquidGlassCapsule
import io.element.android.features.messages.impl.topbars.SelectionTopBar
import io.element.android.libraries.ui.strings.CommonPlurals
import io.element.android.features.messages.impl.topbars.ThreadTopBar
import io.element.android.features.messages.impl.voicemessages.composer.VoiceMessagePermissionRationaleDialog
import io.element.android.features.messages.impl.voicemessages.composer.VoiceMessageSendingFailedDialog
import io.element.android.features.roomcall.api.RoomCallState
import io.element.android.libraries.androidutils.ui.hideKeyboard
import io.element.android.libraries.designsystem.atomic.molecules.ComposerAlertMolecule
import io.element.android.libraries.designsystem.components.ExpandableBottomSheetLayout
import io.element.android.libraries.designsystem.components.ExpandableBottomSheetLayoutState
import io.element.android.libraries.designsystem.components.dialogs.ConfirmationDialog
import io.element.android.libraries.designsystem.components.rememberExpandableBottomSheetLayoutState
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.urbanextras.UrbanExtras
import io.element.android.libraries.urbanextras.scheduled.ScheduledMessages
import io.element.android.features.messages.impl.timeline.components.ScheduledMessageBubbles
import io.element.android.libraries.urbanextras.disappearing.DisappearingMessages
import io.element.android.libraries.urbanextras.look.ChatLooks
import io.element.android.libraries.urbanextras.ui.MessageEffectsOverlay
import io.element.android.libraries.urbanextras.ui.TranscribeSetupHost
import io.element.android.libraries.urbanextras.ui.UrbanRequestHost
import io.element.android.libraries.urbanextras.ui.presetBackgroundBrush
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.text.toAnnotatedString
import io.element.android.libraries.designsystem.text.toDp
import io.element.android.libraries.designsystem.theme.components.BottomSheetDragHandle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import io.element.android.features.messages.impl.timeline.components.LiquidGlassState
import io.element.android.features.messages.impl.timeline.components.LocalLiquidGlassState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import io.element.android.libraries.designsystem.theme.BubbleColors
import io.element.android.features.messages.impl.timeline.components.FrostedGlassBubbleState
import io.element.android.features.messages.impl.timeline.components.LocalFrostedGlassBubbleState
import io.element.android.features.messages.impl.timeline.media.MediaDownloadContext
import io.element.android.features.messages.impl.timeline.media.LocalMediaDownloadContext
import io.element.android.features.messages.impl.timeline.media.FloatingVideoData
import io.element.android.features.messages.impl.timeline.media.FloatingVideoPlayerController
import io.element.android.features.messages.impl.timeline.media.FloatingVideoPlayerOverlay
import io.element.android.libraries.urbanextras.camera.VideoNoteOverlay
import io.element.android.features.messages.impl.timeline.media.LocalFloatingVideoPlayerController
import io.element.android.features.messages.impl.timeline.urlpreview.UrlPreviewContext
import io.element.android.features.messages.impl.timeline.urlpreview.LocalUrlPreviewContext
import io.element.android.libraries.designsystem.theme.LocalBubbleColors
import io.element.android.libraries.designsystem.theme.messageFromMeBackground
import io.element.android.libraries.designsystem.theme.LocalIsFrostedGlassEnabled
import io.element.android.libraries.designsystem.theme.hexToColorOrNull
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.utils.HideKeyboardWhenDisposed
import io.element.android.libraries.designsystem.utils.KeepScreenOn
import io.element.android.libraries.designsystem.utils.OnLifecycleEvent
import io.element.android.libraries.designsystem.utils.scaffoldScrollableContentInsets
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarHost
import io.element.android.libraries.designsystem.utils.snackbar.rememberSnackbarHostState
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.api.room.tombstone.SuccessorRoom
import io.element.android.libraries.matrix.api.timeline.Timeline
import io.element.android.libraries.matrix.api.timeline.item.event.LocalEventSendState
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.media.contentvalidation.ContentValidationValue
import io.element.android.libraries.matrix.ui.media.contentvalidation.LocalEventContentValidationState
import io.element.android.libraries.textcomposer.model.TextEditorState
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.wysiwyg.link.Link
import kotlinx.collections.immutable.persistentListOf
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MessagesView(
    state: MessagesState,
    onBackClick: () -> Unit,
    onRoomDetailsClick: () -> Unit,
    onEventContentClick: (isLive: Boolean, event: TimelineItem.Event) -> Boolean,
    onGalleryEventItemClick: (isLive: Boolean, event: TimelineItem.Event, index: Int) -> Boolean,
    onUserDataClick: (UserId) -> Unit,
    onLinkClick: (String, Boolean) -> Unit,
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    onJoinCallClick: (isAudioCall: Boolean) -> Unit,
    onViewAllPinnedMessagesClick: () -> Unit,
    onThreadsListClick: () -> Unit,
    onSearchClick: () -> Unit,
    knockRequestsBannerView: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    forceJumpToBottomVisibility: Boolean = false,
    stickerController: StickerController? = null,
    customReactionBottomSheet: @Composable () -> Unit,
) {
    val eventContentValidationState = LocalEventContentValidationState.current

    OnLifecycleEvent { _, event ->
        state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.LifecycleEvent(event))
    }

    KeepScreenOn(state.voiceMessageComposerState.keepScreenOn)

    HideKeyboardWhenDisposed()

    val snackbarHostState = rememberSnackbarHostState(snackbarMessage = state.snackbarMessage)

    var maxComposerHeightPx by remember { mutableIntStateOf(120) }

    // This is needed because the composer is inside an AndroidView that can't be affected by the FocusManager in Compose
    val localView = LocalView.current

    fun hidingKeyboard(block: () -> Unit) {
        localView.hideKeyboard()
        block()
    }

    fun onContentClick(event: TimelineItem.Event) {
        Timber.v("onMessageClick= ${event.id}")
        val eventId = event.eventId ?: return
        if (eventContentValidationState[eventId].getCurrentOverallState() != ContentValidationValue.Valid) return

        val hideKeyboard = onEventContentClick(state.timelineState.isLive, event)
        if (hideKeyboard) {
            localView.hideKeyboard()
        }
    }

    fun onMessageLongClick(event: TimelineItem.Event) {
        Timber.v("OnMessageLongClicked= ${event.id}")
        hidingKeyboard {
            state.actionListState.eventSink(
                ActionListEvent.ComputeForMessage(
                    event = event,
                    userEventPermissions = state.userEventPermissions,
                )
            )
        }
    }

    fun onActionSelected(action: TimelineItemAction, event: TimelineItem.Event) {
        state.eventSink(MessagesEvent.HandleAction(action, event))
    }

    fun onEmojiReactionClick(emoji: String, event: TimelineItem.Event) {
        state.eventSink(MessagesEvent.ToggleReaction(emoji, event.eventOrTransactionId))
    }

    fun onEmojiReactionLongClick(emoji: String, event: TimelineItem.Event) {
        if (event.eventId == null) return
        state.reactionSummaryState.eventSink(ReactionSummaryEvent.ShowReactionSummary(event.eventId, event.reactionsState.reactions, emoji))
    }

    fun onMoreReactionsClick(event: TimelineItem.Event) {
        state.customReactionState.eventSink(CustomReactionEvent.ShowCustomReactionSheet(event))
    }

    val expandableState = rememberExpandableBottomSheetLayoutState()
    val hazeState = rememberHazeState()
    // Separate from the above: bubbles blur the chat background specifically, not the message list
    // they're themselves a part of (a hazeEffect nested inside its own hazeSource renders nothing,
    // so bubbles need a source layer that doesn't include the list of bubbles itself).
    val chatBackgroundHazeState = rememberHazeState()
    // Liquid Glass: the same two layers as above, for bending light instead of only blurring it.
    val liquidBackgroundBackdrop = rememberLayerBackdrop()
    val liquidTimelineBackdrop = rememberLayerBackdrop()
    // UrbanChat per-chat look: tint, background and bubble see-through chosen for this chat only.
    val urbanLooks by remember { ChatLooks.get(UrbanExtras.context).looks }.collectAsState()
    val urbanLook = ChatLooks.effective(urbanLooks, state.roomId.value)
    val disappearingRules by remember { DisappearingMessages.get(UrbanExtras.context).rules }.collectAsState()
    val hasDisappearing = (disappearingRules[state.roomId.value]?.seconds ?: 0L) > 0L
    // Several messages ticked for deletion (swipe a message to the left to start).
    val selectedMessages by MessageSelection.selected.collectAsState()
    var showDeleteSelected by remember { mutableStateOf(false) }
    SideEffect { MessageSelection.canRedactOther = state.userEventPermissions.canRedactOther }
    DisposableEffect(Unit) { onDispose { MessageSelection.clear() } }
    BackHandler(enabled = selectedMessages.isNotEmpty()) { MessageSelection.clear() }
    if (showDeleteSelected && selectedMessages.isNotEmpty()) {
        ConfirmationDialog(
            title = pluralStringResource(CommonPlurals.urban_delete_selected_title, selectedMessages.size, selectedMessages.size),
            content = stringResource(CommonStrings.urban_delete_selected_content),
            submitText = stringResource(CommonStrings.action_delete),
            destructiveSubmit = true,
            onSubmitClick = {
                showDeleteSelected = false
                selectedMessages.values.forEach { event ->
                    state.eventSink(MessagesEvent.HandleAction(TimelineItemAction.Redact, event))
                }
                MessageSelection.clear()
            },
            onDismiss = { showDeleteSelected = false },
        )
    }
    val extraBottomContentPadding = if (state.liquidGlassEnabled) {
        with(LocalDensity.current) { expandableState.sheetHeightPx.toDp() }
    } else {
        0.dp
    }
    ExpandableBottomSheetLayout(
        overlaySheet = state.liquidGlassEnabled,
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .systemBarsPadding()
            .onSizeChanged { size ->
                // Let the composer takes at max half of the available height.
                // The value will be different if the soft keyboard is displayed
                // or not.
                maxComposerHeightPx = (size.height * 0.5f).toInt()
            },
        content = {
            Scaffold(
                contentWindowInsets = scaffoldScrollableContentInsets,
                topBar = {
                    val topBarModifier = if (state.liquidGlassEnabled) {
                        // Liquid Glass: no full-width bar; the buttons float as separate glass capsules.
                        Modifier
                    } else if (state.frostedGlassEnabled) {
                        Modifier.hazeEffect(state = hazeState, style = rememberFrostedHazeStyle(state.headerBarOpacity))
                    } else {
                        Modifier
                    }
                    if (selectedMessages.isNotEmpty()) {
                        SelectionTopBar(
                            selectedCount = selectedMessages.size,
                            onCloseClick = { MessageSelection.clear() },
                            onDeleteClick = { showDeleteSelected = true },
                            onShareClick = {
                                val ordered = selectedMessages.values.sortedBy { it.sentTimeMillis }
                                stickerController?.extras?.shareToApps(ordered.map { it.content })
                                MessageSelection.clear()
                            },
                            onForwardClick = {
                                val ordered = selectedMessages.values.sortedBy { it.sentTimeMillis }
                                val first = ordered.firstOrNull()
                                if (first != null) {
                                    PendingForwards.set(ordered.drop(1).mapNotNull { it.eventId })
                                    state.eventSink(MessagesEvent.HandleAction(TimelineItemAction.Forward, first))
                                }
                                MessageSelection.clear()
                            },
                            onCopyClick = {
                                val text = selectedMessages.values.sortedBy { it.sentTimeMillis }
                                    .mapNotNull { (it.content as? TimelineItemTextBasedContent)?.body }
                                    .joinToString("\n")
                                if (text.isNotEmpty()) {
                                    val clipboard = localView.context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("messages", text))
                                    android.widget.Toast.makeText(localView.context, localView.context.getString(CommonStrings.common_copied_to_clipboard), android.widget.Toast.LENGTH_SHORT).show()
                                }
                                MessageSelection.clear()
                            },
                            modifier = topBarModifier,
                        )
                    } else if (state.timelineState.timelineMode is Timeline.Mode.Thread) {
                        ThreadTopBar(
                            roomName = state.roomName,
                            roomAvatarData = state.roomAvatar,
                            heroes = state.heroes,
                            isTombstoned = state.isTombstoned,
                            onBackClick = onBackClick,
                            modifier = topBarModifier,
                            isFrostedGlass = state.frostedGlassEnabled,
                        )
                    } else {
                        MessagesViewTopBar(
                            roomName = state.roomName,
                            roomAvatar = state.roomAvatar,
                            isTombstoned = state.isTombstoned,
                            heroes = state.heroes,
                            dmUserIdentityState = state.dmUserVerificationState,
                            sharedHistoryIcon = state.topBarSharedHistoryIcon,
                            dmUserStatus = state.dmUserStatus,
                            dmUserPresence = state.dmUserPresence,
                            onBackClick = { hidingKeyboard { onBackClick() } },
                            onRoomDetailsClick = { hidingKeyboard { onRoomDetailsClick() } },
                            modifier = topBarModifier,
                            isFrostedGlass = state.frostedGlassEnabled,
                            liquidBackdrop = if (state.liquidGlassEnabled) liquidTimelineBackdrop else null,
                            hasDisappearingMessages = hasDisappearing,
                            menuActions = {
                                MessagesMenuActions(
                                    displayThreads = state.timelineState.timelineMode !is Timeline.Mode.Thread && state.threads.hasThreads,
                                    roomCallState = state.roomCallState,
                                    onJoinCallClick = onJoinCallClick,
                                    onThreadsListClick = onThreadsListClick,
                                    onSearchClick = onSearchClick,
                                )
                            }
                        )
                    }
                },
                content = { padding ->
                    val urbanPreset = urbanLook?.background?.takeIf { it != "photo" }
                    val chatBackgroundImagePath = when {
                        urbanLook?.background == "photo" -> urbanLook.photoPath
                        urbanLook?.background != null -> null
                        else -> state.chatBackgroundImagePath
                    }
                    val chatBackgroundColor = if (urbanLook?.background != null) null else state.chatBackgroundColorHex?.hexToColorOrNull()
                    // When frosted glass is on, the list must actually scroll behind the (now
                    // translucent) top bar for Haze to have real content to blur, so only the
                    // bottom inset is applied here; the top bar's height is instead passed to the
                    // timeline as extra list content padding, below.
                    val contentPadding = if (state.frostedGlassEnabled) {
                        PaddingValues(
                            start = padding.calculateStartPadding(LocalLayoutDirection.current),
                            end = padding.calculateEndPadding(LocalLayoutDirection.current),
                            bottom = padding.calculateBottomPadding(),
                        )
                    } else {
                        padding
                    }
                    val urbanTint = urbanLook?.tintArgb?.let { androidx.compose.ui.graphics.Color(it) }
                    val bubbleColors = BubbleColors(
                        outgoing = urbanTint ?: state.outgoingBubbleColorHex?.hexToColorOrNull(),
                        incoming = urbanTint?.let { tint ->
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(tint.toArgb(), hsv)
                            androidx.compose.ui.graphics.Color.hsv(hsv[0], (hsv[1] * 0.55f).coerceIn(0f, 1f), (hsv[2] * 0.42f).coerceIn(0f, 1f))
                        } ?: state.incomingBubbleColorHex?.hexToColorOrNull(),
                    )
                    Box(
                        modifier = Modifier
                            .padding(contentPadding)
                            .consumeWindowInsets(contentPadding)
                            // Combined background+list source, unchanged from before: what the header
                            // and composer bars blur.
                            .let { if (state.frostedGlassEnabled) it.hazeSource(state = hazeState) else it }
                            .let { if (state.liquidGlassEnabled) it.layerBackdrop(liquidTimelineBackdrop) else it }
                    ) {
                        Box(
                            // matchParentSize: with a plain colour there is no child to give this box a size,
                            // so without it the colour is drawn into a 0x0 area and never shows.
                            modifier = Modifier
                                .matchParentSize()
                                .let {
                                    if (urbanPreset != null) {
                                        it.background(presetBackgroundBrush(urbanPreset))
                                    } else if (chatBackgroundImagePath == null && chatBackgroundColor != null) {
                                        it.background(chatBackgroundColor)
                                    } else {
                                        it
                                    }
                                }
                                // A second, narrower source containing only the background, not the
                                // message list: see chatBackgroundHazeState's own comment above for why.
                                .let { if (state.frostedGlassEnabled) it.hazeSource(state = chatBackgroundHazeState) else it }
                                .let { if (state.liquidGlassEnabled) it.layerBackdrop(liquidBackgroundBackdrop) else it }
                        ) {
                            if (chatBackgroundImagePath != null) {
                                AsyncImage(
                                    model = chatBackgroundImagePath,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds(),
                                )
                            }
                        }
                        val frostedGlassBubbleState = FrostedGlassBubbleState(
                            hazeState = if (state.frostedGlassEnabled) chatBackgroundHazeState else null,
                            enabled = state.frostedGlassEnabled,
                            opacity = urbanLook?.bubbleOpacity ?: state.bubbleBarOpacity,
                        )
                        val mediaDownloadContext = MediaDownloadContext(
                            coordinator = state.mediaDownloadCoordinator,
                            downloadToGalleryEnabled = state.downloadToGalleryEnabled,
                        )
                        val urlPreviewContext = UrlPreviewContext(
                            coordinator = state.urlPreviewCoordinator,
                            enabled = state.urlPreviewEnabled,
                        )
                        var floatingVideo by remember { mutableStateOf<FloatingVideoData?>(null) }
                        val floatingVideoPlayerController = remember {
                            FloatingVideoPlayerController { uri, mimeType ->
                                floatingVideo = FloatingVideoData(uri, mimeType)
                            }
                        }
                        CompositionLocalProvider(
                            LocalBubbleColors provides bubbleColors,
                            LocalIsFrostedGlassEnabled provides state.frostedGlassEnabled,
                            LocalFrostedGlassBubbleState provides frostedGlassBubbleState,
                            LocalLiquidGlassState provides LiquidGlassState(
                                backgroundBackdrop = if (state.liquidGlassEnabled) liquidBackgroundBackdrop else null,
                                timelineBackdrop = if (state.liquidGlassEnabled) liquidTimelineBackdrop else null,
                            ),
                            LocalMediaDownloadContext provides mediaDownloadContext,
                            LocalUrlPreviewContext provides urlPreviewContext,
                            LocalFloatingVideoPlayerController provides floatingVideoPlayerController,
                        ) {
                        MessagesViewContent(
                            state = state,
                            onContentClick = ::onContentClick,
                            extraTopContentPadding = if (state.frostedGlassEnabled) padding.calculateTopPadding() else 0.dp,
                            extraBottomContentPadding = extraBottomContentPadding,
                            headerHazeState = if (state.frostedGlassEnabled) chatBackgroundHazeState else null,
                            onGalleryItemClick = { event, index ->
                                val hideKeyboard = onGalleryEventItemClick(
                                    state.timelineState.isLive,
                                    event,
                                    index,
                                )
                                if (hideKeyboard) {
                                    localView.hideKeyboard()
                                }
                            },
                            onMessageLongClick = ::onMessageLongClick,
                            onUserDataClick = {
                                hidingKeyboard {
                                    state.eventSink(MessagesEvent.OnUserClicked(it))
                                }
                            },
                            onLinkClick = { link, customTab ->
                                if (customTab) {
                                    onLinkClick(link.url, true)
                                    // Do not check those links, they are internal link only
                                } else {
                                    state.linkState.eventSink(LinkEvent.OnLinkClick(link))
                                }
                            },
                            onReactionClick = ::onEmojiReactionClick,
                            onReactionLongClick = ::onEmojiReactionLongClick,
                            onMoreReactionsClick = ::onMoreReactionsClick,
                            onReadReceiptClick = { event ->
                                state.readReceiptBottomSheetState.eventSink(ReadReceiptBottomSheetEvent.EventSelected(event))
                            },
                            onSendLocationClick = onSendLocationClick,
                            onCreatePollClick = onCreatePollClick,
                            stickerController = stickerController,
                            onSwipeToReply = { targetEvent ->
                                state.eventSink(MessagesEvent.HandleAction(TimelineItemAction.Reply, targetEvent))
                            },
                            onJoinCallClick = onJoinCallClick,
                            forceJumpToBottomVisibility = forceJumpToBottomVisibility,
                            onViewAllPinnedMessagesClick = onViewAllPinnedMessagesClick,
                            knockRequestsBannerView = knockRequestsBannerView,
                        )

                        FloatingVideoPlayerOverlay(
                            data = floatingVideo,
                            onDismiss = { floatingVideo = null },
                        )

                        MessageEffectsOverlay()

                        VideoNoteOverlay(
                            onNote = { uri -> state.composerState.eventSink(MessageComposerEvent.SendVideoNote(uri)) },
                        )

                        SuggestionsPickerView(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                // When the composer floats over the chat (Liquid Glass), lift the list above it.
                                .padding(bottom = extraBottomContentPadding)
                                .shadow(10.dp)
                                .background(ElementTheme.colors.bgCanvasDefault)
                                .heightIn(max = 230.dp),
                            roomId = state.roomId,
                            roomName = state.roomName,
                            roomAvatarData = state.roomAvatar,
                            suggestions = state.composerState.suggestions,
                            onSelectSuggestion = {
                                state.composerState.eventSink(MessageComposerEvent.InsertSuggestion(it))
                            }
                        )
                        }
                    }
                },
                snackbarHost = {
                    SnackbarHost(
                        snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                },
            )
        },
        bottomSheetContent = {
            CompositionLocalProvider(LocalIsFrostedGlassEnabled provides state.frostedGlassEnabled) {
                Box(
                    modifier = if (state.liquidGlassEnabled) {
                        // Liquid Glass: the message bar floats as a rounded glass pill that bends the chat behind it.
                        Modifier
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .drawBackdrop(
                                backdrop = liquidTimelineBackdrop,
                                shape = { RoundedCornerShape(26.dp) },
                                effects = {
                                    vibrancy()
                                    blur(8f.dp.toPx())
                                    lens(14f.dp.toPx(), 28f.dp.toPx())
                                },
                                onDrawSurface = {
                                    drawRect(Color(0xFF0B1220).copy(alpha = 0.10f))
                                    drawRect(Color.White.copy(alpha = 0.08f))
                                },
                            )
                    } else if (state.frostedGlassEnabled) {
                        Modifier.hazeEffect(state = hazeState, style = rememberFrostedHazeStyle(state.composerBarOpacity))
                    } else {
                        Modifier
                    },
                ) {
                    MessagesViewComposerBottomSheetContents(
                        state = state,
                        onLinkClick = { url, customTab -> onLinkClick(url, customTab) },
                        onRoomSuccessorClick = { roomId ->
                            state.timelineState.eventSink(TimelineEvent.NavigateToPredecessorOrSuccessorRoom(roomId = roomId))
                        },
                    )
                }
            }
        },
        sheetDragHandle = @Composable { toggleAction ->
            if (state.composerState.showTextFormatting) {
                val expandA11yLabel = stringResource(CommonStrings.a11y_expand_message_text_field)
                val collapseA11yLabel = stringResource(CommonStrings.a11y_collapse_message_text_field)
                BottomSheetDragHandle(
                    modifier = Modifier.semantics {
                        role = Role.Button
                        // Accessibility action to toggle the bottom sheet state
                        val label = when (expandableState.position) {
                            ExpandableBottomSheetLayoutState.Position.COLLAPSED, ExpandableBottomSheetLayoutState.Position.DRAGGING -> expandA11yLabel
                            ExpandableBottomSheetLayoutState.Position.EXPANDED -> collapseA11yLabel
                        }
                        onClick(label) {
                            toggleAction()
                            true
                        }
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    // Ensure that the bottom sheet is collapsed
                    if (expandableState.position == ExpandableBottomSheetLayoutState.Position.EXPANDED) {
                        toggleAction()
                    }
                }
            }
        },
        isSwipeGestureEnabled = state.composerState.showTextFormatting,
        state = expandableState,
        sheetShape = if (state.composerState.showTextFormatting || state.composerState.suggestions.isNotEmpty()) {
            MaterialTheme.shapes.large
        } else {
            RectangleShape
        },
        maxBottomSheetContentHeight = maxComposerHeightPx.toDp(),
    )

    var endPollConfirmingEvent: TimelineItem.Event? by remember { mutableStateOf(null) }

    if (endPollConfirmingEvent != null) {
        ConfirmationDialog(
            content = stringResource(id = CommonStrings.common_poll_end_confirmation),
            onSubmitClick = {
                endPollConfirmingEvent?.let { event ->
                    onActionSelected(TimelineItemAction.EndPoll, event)
                }
                endPollConfirmingEvent = null
            },
            onDismiss = { endPollConfirmingEvent = null },
        )
    }

    ActionListView(
        state = state.actionListState,
        onSelectAction = { action: TimelineItemAction, event: TimelineItem.Event ->
            if (action == TimelineItemAction.EndPoll) {
                endPollConfirmingEvent = event
            } else {
                onActionSelected(action, event)
            }
        },
        onCustomReactionClick = { event ->
            state.customReactionState.eventSink(CustomReactionEvent.ShowCustomReactionSheet(event))
        },
        onEmojiReactionClick = ::onEmojiReactionClick,
        onVerifiedUserSendFailureClick = { event ->
            state.timelineState.eventSink(TimelineEvent.ComputeVerifiedUserSendFailure(event))
        },
    )

    customReactionBottomSheet()

    ReactionSummaryView(state = state.reactionSummaryState)
    ReadReceiptBottomSheet(
        state = state.readReceiptBottomSheetState,
        onUserDataClick = onUserDataClick,
    )
    ReinviteDialog(state = state)
    LinkView(
        onLinkValid = { link ->
            onLinkClick(link.url, false)
        },
        state = state.linkState,
    )
}

@Composable
internal fun RowScope.MessagesMenuActions(
    displayThreads: Boolean,
    roomCallState: RoomCallState,
    onJoinCallClick: (isAudioCall: Boolean) -> Unit,
    onThreadsListClick: () -> Unit,
    onSearchClick: () -> Unit,
) {
    Icon(
        modifier = Modifier.clickable(enabled = true, onClick = onSearchClick),
        imageVector = CompoundIcons.Search(),
        contentDescription = stringResource(CommonStrings.action_search),
    )
    Spacer(Modifier.width(8.dp))
    if (displayThreads) {
        Icon(
            modifier = Modifier.clickable(enabled = true, onClick = onThreadsListClick),
            imageVector = CompoundIcons.ThreadsSolid(),
            contentDescription = stringResource(CommonStrings.common_threads),
        )
        Spacer(Modifier.width(8.dp))
    }
    CallMenuItem(
        roomCallState = roomCallState,
        onJoinCallClick = onJoinCallClick,
    )
    Spacer(Modifier.width(8.dp))
}

@Composable
private fun ReinviteDialog(state: MessagesState) {
    if (state.showReinvitePrompt) {
        ConfirmationDialog(
            title = stringResource(id = R.string.screen_room_invite_again_alert_title),
            content = stringResource(id = R.string.screen_room_invite_again_alert_message),
            cancelText = stringResource(id = CommonStrings.action_cancel),
            submitText = stringResource(id = CommonStrings.action_invite),
            onSubmitClick = { state.eventSink(MessagesEvent.InviteDialogDismissed(InviteDialogAction.Invite)) },
            onDismiss = { state.eventSink(MessagesEvent.InviteDialogDismissed(InviteDialogAction.Cancel)) }
        )
    }
}

@Composable
private fun MessagesViewContent(
    state: MessagesState,
    onContentClick: (TimelineItem.Event) -> Unit,
    onUserDataClick: (MatrixUser) -> Unit,
    onLinkClick: (Link, Boolean) -> Unit,
    onReactionClick: (key: String, TimelineItem.Event) -> Unit,
    onReactionLongClick: (key: String, TimelineItem.Event) -> Unit,
    onMoreReactionsClick: (TimelineItem.Event) -> Unit,
    onReadReceiptClick: (TimelineItem.Event) -> Unit,
    onMessageLongClick: (TimelineItem.Event) -> Unit,
    onGalleryItemClick: ((TimelineItem.Event, Int) -> Unit),
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    onViewAllPinnedMessagesClick: () -> Unit,
    onJoinCallClick: (isAudioCall: Boolean) -> Unit,
    forceJumpToBottomVisibility: Boolean,
    stickerController: StickerController?,
    onSwipeToReply: (TimelineItem.Event) -> Unit,
    modifier: Modifier = Modifier,
    extraTopContentPadding: Dp = 0.dp,
    extraBottomContentPadding: Dp = 0.dp,
    headerHazeState: HazeState? = null,
    knockRequestsBannerView: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        var showStickerTray by remember { mutableStateOf(false) }
        var showContactPicker by remember { mutableStateOf(false) }
        AttachmentsBottomSheet(
            state = state.composerState,
            onSendLocationClick = onSendLocationClick,
            onCreatePollClick = onCreatePollClick,
            enableTextFormatting = state.enableTextFormatting,
            onStickerClick = stickerController?.let { { showStickerTray = true } },
            onContactClick = stickerController?.let { { showContactPicker = true } },
        )
        if (showStickerTray && stickerController != null) {
            StickerTray(
                controller = stickerController,
                onGifChosen = { uri -> state.composerState.eventSink(MessageComposerEvent.SendUri(uri)) },
                onDismiss = { showStickerTray = false },
            )
        }
        if (showContactPicker && stickerController != null) {
            ContactPickerSheet(controller = stickerController.extras, onDismiss = { showContactPicker = false })
        }

        if (state.voiceMessageComposerState.showPermissionRationaleDialog) {
            VoiceMessagePermissionRationaleDialog(
                onContinue = {
                    state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.AcceptPermissionRationale)
                },
                onDismiss = {
                    state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.DismissPermissionsRationale)
                },
                appName = state.appName
            )
        }
        if (state.voiceMessageComposerState.showSendFailureDialog) {
            VoiceMessageSendingFailedDialog(
                onDismiss = { state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.DismissSendFailureDialog) },
            )
        }

        Box {
            val scrollBehavior = PinnedMessagesBannerViewDefaults.rememberScrollBehavior(
                pinnedMessagesCount = (state.pinnedMessagesBannerState as? PinnedMessagesBannerState.Visible)?.pinnedMessagesCount() ?: 0,
            )
            val density = LocalDensity.current
            // Combined height of the banners overlaid above the timeline. Drives the floating
            // date badge offset so the badge sits below whichever banners are currently showing.
            var topBannersHeightDp by remember { mutableStateOf(0.dp) }

            val scheduledStore = remember { ScheduledMessages.get(UrbanExtras.context) }
            val allScheduled by scheduledStore.messages.collectAsState()
            val roomScheduled = remember(allScheduled, state.roomId) { allScheduled.filter { it.roomId == state.roomId.value }.sortedBy { it.sendAtMillis } }
            var scheduledHeightDp by remember { mutableStateOf(0.dp) }
            TimelineView(
                state = state.timelineState,
                timelineProtectionState = state.timelineProtectionState,
                onUserDataClick = onUserDataClick,
                onLinkClick = { link -> onLinkClick(link, false) },
                onContentClick = onContentClick,
                onGalleryItemClick = onGalleryItemClick,
                onMessageLongClick = onMessageLongClick,
                onSwipeToReply = onSwipeToReply,
                onReactionClick = onReactionClick,
                onReactionLongClick = onReactionLongClick,
                onMoreReactionsClick = onMoreReactionsClick,
                onReadReceiptClick = onReadReceiptClick,
                onJoinCallClick = onJoinCallClick,
                forceJumpToBottomVisibility = forceJumpToBottomVisibility,
                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                floatingDateTopOffset = topBannersHeightDp,
                extraTopContentPadding = extraTopContentPadding,
                extraBottomContentPadding = extraBottomContentPadding + scheduledHeightDp,
            )

            ScheduledMessageBubbles(
                messages = roomScheduled,
                bubbleColor = LocalBubbleColors.current.outgoing ?: ElementTheme.colors.messageFromMeBackground,
                onCancel = { scheduledStore.cancel(it) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = extraBottomContentPadding)
                    .onSizeChanged { scheduledHeightDp = with(density) { it.height.toDp() } },
            )

            if (state.timelineState.timelineMode !is Timeline.Mode.Thread) {
                // The timeline runs behind the header in the glass themes, so the banners start below it.
                Box(modifier = Modifier.padding(top = extraTopContentPadding)) {
                Column(
                    modifier = Modifier.onSizeChanged { topBannersHeightDp = with(density) { it.height.toDp() } },
                ) {
                    AnimatedVisibility(
                        visible = state.pinnedMessagesBannerState is PinnedMessagesBannerState.Visible && scrollBehavior.isVisible,
                        enter = expandVertically(),
                        exit = shrinkVertically(),
                    ) {
                        fun focusOnPinnedEvent(eventId: EventId) {
                            state.timelineState.eventSink(
                                TimelineEvent.FocusOnEvent(eventId = eventId, debounce = FOCUS_ON_PINNED_EVENT_DEBOUNCE_DURATION_IN_MILLIS.milliseconds)
                            )
                        }
                        // In the glass themes the bar is a second, smaller header under the main one: a floating glass capsule
                        // in Liquid Glass, a rounded frosted card in Frosted (same blur and transparency as the header).
                        // The background-only layer, like the message bubbles use: the timeline layer contains this bar, and a
                        // bar that draws a layer holding itself loops until the app crashes.
                        val liquidBackdrop = LocalLiquidGlassState.current.backgroundBackdrop
                        val glassModifier = when {
                            liquidBackdrop != null -> Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .liquidGlassCapsule(liquidBackdrop)
                            headerHazeState != null -> Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .hazeEffect(state = headerHazeState, style = rememberFrostedHazeStyle(state.headerBarOpacity))
                            else -> Modifier
                        }
                        val isGlass = liquidBackdrop != null || headerHazeState != null
                        PinnedMessagesBannerView(
                            state = state.pinnedMessagesBannerState,
                            onClick = ::focusOnPinnedEvent,
                            onViewAllClick = onViewAllPinnedMessagesClick,
                            modifier = glassModifier,
                            containerColor = if (isGlass) Color.Transparent else ElementTheme.colors.bgCanvasDefault,
                            showBorder = !isGlass,
                        )
                    }
                    if (state.showLiveLocationShareBanner) {
                        LiveLocationSharingBanner(
                            onClick = { state.eventSink(MessagesEvent.ShowLiveLocationShare) },
                            onStopClick = { state.eventSink(MessagesEvent.StopLiveLocationShare) }
                        )
                    }
                }
                }
            }

            knockRequestsBannerView()
        }

        // Last, so it draws above the timeline.
        if (stickerController != null) {
            StickerSendingIndicator(
                controller = stickerController,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = extraTopContentPadding + 80.dp),
            )
        }
    }
}

/**
 * Builds a frosted-glass [HazeStyle] whose tint opacity is user-configurable: 0f is a fully solid
 * bar colour, 1f fades that tint down to a small floor so it never fully disappears, revealing the
 * blur underneath as the slider increases. The blur radius/noise stay constant regardless of the
 * chosen transparency, so the "frosted" look never goes away — only how much solid colour sits on
 * top of it does.
 */
@Composable
private fun rememberFrostedHazeStyle(opacity: Float): HazeStyle {
    val containerColor = ElementTheme.colors.bgCanvasDefault
    return remember(containerColor, opacity) {
        val tintAlpha = 1f - opacity.coerceIn(0f, 1f) * 0.9f
        HazeDefaults.style(
            backgroundColor = containerColor,
            tint = HazeDefaults.tint(containerColor.copy(alpha = tintAlpha)),
            blurRadius = HazeDefaults.blurRadius,
            noiseFactor = HazeDefaults.noiseFactor,
        ).copy(fallbackTint = HazeDefaults.tint(containerColor.copy(alpha = tintAlpha.coerceAtLeast(0.85f))))
    }
}

@Composable
private fun MessagesViewComposerBottomSheetContents(
    state: MessagesState,
    onRoomSuccessorClick: (RoomId) -> Unit,
    onLinkClick: (String, Boolean) -> Unit,
) {
    val contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    when {
        state.successorRoom != null -> {
            SuccessorRoomBanner(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                roomSuccessor = state.successorRoom,
                onRoomSuccessorClick = onRoomSuccessorClick
            )
        }
        state.userEventPermissions.canSendMessage -> {
            Column(modifier = Modifier.fillMaxWidth().padding(contentPadding)) {
                // Do not show the identity change if user is composing a Rich message or is seeing suggestion(s).
                if (state.composerState.suggestions.isEmpty() &&
                    state.composerState.textEditorState is TextEditorState.Markdown) {
                    IdentityChangeStateView(
                        state = state.identityChangeState,
                        onLinkClick = onLinkClick,
                    )
                }
                val verificationViolation = state.identityChangeState.roomMemberIdentityStateChanges.firstOrNull {
                    it.identityState == IdentityState.VerificationViolation
                }
                if (verificationViolation != null) {
                    DisabledComposerView(modifier = Modifier.fillMaxWidth())
                } else {
                    UrbanRequestHost()
                    TranscribeSetupHost()
                    MessageComposerView(
                        state = state.composerState,
                        voiceMessageState = state.voiceMessageComposerState,
                        modifier = Modifier.fillMaxWidth(),
                        roomId = state.roomId.value,
                    )
                }
            }
        }
        else -> {
            CantSendMessageBanner(Modifier.padding(contentPadding))
        }
    }
}

@Composable
private fun CantSendMessageBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgSubtleSecondary)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(id = R.string.screen_room_timeline_no_permission_to_post),
            color = ElementTheme.colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            fontStyle = FontStyle.Italic,
        )
    }
}

@Composable
private fun SuccessorRoomBanner(
    roomSuccessor: SuccessorRoom,
    onRoomSuccessorClick: (RoomId) -> Unit,
    modifier: Modifier = Modifier,
) {
    ComposerAlertMolecule(
        avatar = null,
        content = stringResource(R.string.screen_room_timeline_tombstoned_room_message).toAnnotatedString(),
        onSubmitClick = { onRoomSuccessorClick(roomSuccessor.roomId) },
        modifier = modifier,
        submitText = stringResource(R.string.screen_room_timeline_tombstoned_room_action)
    )
}

@PreviewsDayNight
@Composable
internal fun MessagesViewPreview(@PreviewParameter(MessagesStateProvider::class) state: MessagesState) = ElementPreview {
    MessagesView(
        state = state,
        onBackClick = {},
        onRoomDetailsClick = {},
        onEventContentClick = { _, _ -> false },
        onGalleryEventItemClick = { _, _, _ -> false },
        onUserDataClick = {},
        onLinkClick = { _, _ -> },
        onSendLocationClick = {},
        onCreatePollClick = {},
        onJoinCallClick = {},
        onViewAllPinnedMessagesClick = { },
        forceJumpToBottomVisibility = true,
        knockRequestsBannerView = {},
        customReactionBottomSheet = {},
        onThreadsListClick = {},
        onSearchClick = {},
    )
}

@Preview
@Composable
internal fun MessagesViewA11yPreview() = ElementPreview {
    val content = aTimelineItemTextContent(
        body = "A message content"
    )
    MessagesView(
        state = aMessagesState(
            roomName = "A DM with a very looong name",
            dmUserVerificationState = IdentityState.VerificationViolation,
            timelineState = aTimelineState(
                timelineItems = persistentListOf(
                    // 1 items with isMine = false
                    aTimelineItemEvent(
                        isMine = false,
                        content = content,
                        groupPosition = TimelineItemGroupPosition.None,
                        sendState = LocalEventSendState.Failed.Unknown("Message failed to send"),
                    ),
                    // A state event on top of it
                    aTimelineItemEvent(
                        isMine = false,
                        content = aTimelineItemStateEventContent(),
                        groupPosition = TimelineItemGroupPosition.None
                    ),
                    // 1 item with isMine = true
                    aTimelineItemEvent(
                        isMine = true,
                        content = content,
                        groupPosition = TimelineItemGroupPosition.None
                    ),
                    // A grouped event on top of it
                    aGroupedEvents(),
                    // A day separator
                    aTimelineItemDaySeparator(),
                ),
                // Render a focused event for an event with sender information displayed
                focusedEventIndex = 2,
            )
        ),
        onBackClick = {},
        onRoomDetailsClick = {},
        onEventContentClick = { _, _ -> false },
        onGalleryEventItemClick = { _, _, _ -> false },
        onUserDataClick = {},
        onLinkClick = { _, _ -> },
        onSendLocationClick = {},
        onCreatePollClick = {},
        onJoinCallClick = {},
        onViewAllPinnedMessagesClick = {},
        onThreadsListClick = {},
        onSearchClick = {},
        forceJumpToBottomVisibility = true,
        knockRequestsBannerView = {},
        customReactionBottomSheet = {},
    )
}
