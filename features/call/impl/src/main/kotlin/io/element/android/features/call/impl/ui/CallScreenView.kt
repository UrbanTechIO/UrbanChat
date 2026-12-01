/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.call.impl.ui

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.element.android.features.call.impl.R
import io.element.android.features.call.impl.pip.PictureInPictureEvent
import io.element.android.features.call.impl.pip.PictureInPictureState
import io.element.android.features.call.impl.pip.aPictureInPictureState
import io.element.android.features.call.impl.services.ScreenCaptureService
import io.element.android.features.call.impl.utils.AudioPickerInterceptor
import io.element.android.features.call.impl.utils.InvalidAudioDeviceReason
import io.element.android.features.call.impl.utils.ScreenShareBridge
import io.element.android.features.call.impl.utils.WebViewAudioManager
import io.element.android.features.call.impl.utils.WebViewPipController
import io.element.android.features.call.impl.utils.WebViewWidgetMessageInterceptor
import io.element.android.libraries.architecture.AsyncData
import io.element.android.libraries.designsystem.components.ProgressDialog
import io.element.android.libraries.designsystem.components.dialogs.ErrorDialog
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import timber.log.Timber

typealias RequestPermissionCallback = (Array<String>) -> Unit

interface CallScreenNavigator {
    fun close()
}

@Composable
internal fun CallScreenView(
    state: CallScreenState,
    pipState: PictureInPictureState,
    onConsoleMessage: (ConsoleMessage) -> Unit,
    requestPermissions: (Array<String>, RequestPermissionCallback) -> Unit,
    requestScreenCapture: () -> Unit = {},
    stopScreenCapture: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var callWebView by remember { mutableStateOf<WebView?>(null) }

    fun handleBack(fromNative: Boolean = false) {
        when (CallScreenBackPressPolicy.resolve(supportPip = pipState.supportPip, hasWebView = callWebView != null, fromNative)) {
            CallScreenBackPressAction.EnterPictureInPicture ->
                pipState.eventSink(PictureInPictureEvent.EnterPictureInPicture)
            CallScreenBackPressAction.DispatchEscapeToWebView ->
                callWebView?.dispatchEscKeyEvent()
            null -> Timber.d("Back press with unsupported pip is a no-op")
        }
    }

    BackHandler {
        handleBack(fromNative = true)
    }
    if (state.webViewError != null) {
        ErrorDialog(
            content = buildString {
                append(stringResource(CommonStrings.error_unknown))
                state.webViewError.takeIf { it.isNotEmpty() }?.let { append("\n\n").append(it) }
            },
            onSubmit = { state.eventSink(CallScreenEvent.Hangup) },
        )
    } else {
        var webViewAudioManager by remember { mutableStateOf<WebViewAudioManager?>(null) }
        var showAudioSheet by remember { mutableStateOf(false) }
        var pendingAudioPick by remember { mutableStateOf<String?>(null) }
        var showReactionsShareSheet by remember { mutableStateOf(false) }
        var isScreenSharing by remember { mutableStateOf(false) }
        var screenShareBridge by remember { mutableStateOf<ScreenShareBridge?>(null) }
        val coroutineScope = rememberCoroutineScope()

        var invalidAudioDeviceReason by remember { mutableStateOf<InvalidAudioDeviceReason?>(null) }
        invalidAudioDeviceReason?.let {
            InvalidAudioDeviceDialog(invalidAudioDeviceReason = it) {
                invalidAudioDeviceReason = null
            }
        }

        LaunchedEffect(webViewAudioManager, state.answeredAtMillis) {
            if (state.answeredAtMillis != null) webViewAudioManager?.setAnswered()
        }

        Box(modifier = modifier.fillMaxSize()) {
        CallWebView(
            modifier = Modifier.consumeWindowInsets(WindowInsets.systemBars).fillMaxSize(),
            url = state.urlState,
            userAgent = state.userAgent,
            onPermissionsRequest = { request ->
                val androidPermissions = mapWebkitPermissions(request.resources)
                val callback: RequestPermissionCallback = { request.grant(it) }
                requestPermissions(androidPermissions.toTypedArray(), callback)
            },
            onConsoleMessage = onConsoleMessage,
            onCreateWebView = { webView ->
                callWebView = webView
                webView.addBackHandler(onBackPressed = ::handleBack)
                val newScreenShareBridge = ScreenShareBridge(
                    webView = webView,
                    onStartRequested = requestScreenCapture,
                    onStopRequested = stopScreenCapture,
                    onMenuRequested = { sharing ->
                        isScreenSharing = sharing
                        showReactionsShareSheet = true
                    },
                )
                screenShareBridge = newScreenShareBridge
                ScreenShareBridge.install(webView, newScreenShareBridge)
                ScreenCaptureService.listener = newScreenShareBridge
                AudioPickerInterceptor.install(
                    webView,
                    AudioPickerInterceptor(
                        onOpenPicker = {
                            webViewAudioManager?.refreshAudioOptions()
                            showAudioSheet = true
                        },
                        onOutputPickedInWeb = { deviceId -> webViewAudioManager?.onUserPickedDevice(deviceId) },
                        onPicked = { success ->
                            val id = pendingAudioPick
                            pendingAudioPick = null
                            if (success) {
                                // Close Element Call's settings menu, which was only opened to make the pick.
                                webView.dispatchEscKeyEvent()
                                if (id != null) webViewAudioManager?.ensureSelectedAfterWebPick(id)
                            } else if (id != null) {
                                webViewAudioManager?.selectDeviceFromNativeUi(id)
                            }
                        },
                    ),
                )
                val interceptor = WebViewWidgetMessageInterceptor(
                    webView = webView,
                    onUrlLoaded = { url ->
                        webView.evaluateJavascript("controls.onBackButtonPressed = () => { backHandler.onBackPressed() }", null)
                        webView.evaluateJavascript(AudioPickerInterceptor.script(), null)
                        webView.evaluateJavascript(ScreenShareBridge.script(), null)
                        if (webViewAudioManager?.isInCallMode?.get() == false) {
                            Timber.d("URL $url is loaded, starting in-call audio mode")
                            webViewAudioManager?.onCallStarted()
                        } else {
                            Timber.d("Can't start in-call audio mode since the app is already in it.")
                        }
                    },
                    onError = { state.eventSink(CallScreenEvent.OnWebViewError(it)) },
                )
                webViewAudioManager = WebViewAudioManager(
                    webView = webView,
                    coroutineScope = coroutineScope,
                    onInvalidAudioDeviceAdded = { invalidAudioDeviceReason = it },
                    preferLoudspeaker = !state.isAudioCall,
                )
                state.eventSink(CallScreenEvent.SetupMessageChannels(interceptor))
                val pipController = WebViewPipController(webView)
                pipState.eventSink(PictureInPictureEvent.SetPipController(pipController))
            },
            onDestroyWebView = {
                callWebView = null
                ScreenCaptureService.listener = null
                stopScreenCapture()
                // Reset audio mode
                webViewAudioManager?.onCallStopped()
            }
        )
        when (state.urlState) {
            AsyncData.Uninitialized,
            is AsyncData.Loading ->
                ProgressDialog(text = stringResource(id = CommonStrings.common_please_wait))
            is AsyncData.Failure -> {
                Timber.e(state.urlState.error, "WebView failed to load URL: ${state.urlState.error.message}")
                ErrorDialog(
                    content = state.urlState.error.message.orEmpty(),
                    onSubmit = { state.eventSink(CallScreenEvent.Hangup) },
                )
            }
            is AsyncData.Success -> Unit
        }

        if (state.urlState is AsyncData.Success && !pipState.isInPictureInPicture) {
            CallTimerLabel(
                answeredAtMillis = state.answeredAtMillis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 76.dp),
            )

            val audioOptions by (webViewAudioManager?.availableDevices ?: remember { MutableStateFlow(emptyList()) }).collectAsState()
            val selectedAudioId by (webViewAudioManager?.selectedDeviceId ?: remember { MutableStateFlow(null) }).collectAsState()
            // Keep Element Call's speaker button (icon and colours) in sync with the real output.
            val selectedAudioType = audioOptions.find { it.id == selectedAudioId }?.type
            LaunchedEffect(selectedAudioType, callWebView) {
                val kind = when (selectedAudioType) {
                    null -> return@LaunchedEffect
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "earpiece"
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
                    else -> "headset"
                }
                // Re-applied periodically because the script may not be installed yet when the output is first known.
                while (true) {
                    callWebView?.evaluateJavascript("window.__audioIcon && window.__audioIcon('$kind');", null)
                    delay(2_000)
                }
            }
            if (showReactionsShareSheet) {
                CallReactionsShareSheet(
                    isSharing = isScreenSharing,
                    onReactions = {
                        showReactionsShareSheet = false
                        screenShareBridge?.openReactions()
                    },
                    onToggleShare = {
                        showReactionsShareSheet = false
                        screenShareBridge?.toggleShare()
                    },
                    onDismiss = { showReactionsShareSheet = false },
                )
            }
            if (showAudioSheet) {
                CallAudioOutputSheet(
                    options = audioOptions,
                    selectedId = selectedAudioId,
                    onSelect = { option ->
                        // Pick it through Element Call's own audio menu, the way that already works from its
                        // three-dots menu; falls back to setting the device directly if that isn't possible.
                        pendingAudioPick = option.id
                        webViewAudioManager?.onUserPickedDevice(option.id)
                        callWebView?.evaluateJavascript(AudioPickerInterceptor.pickOutputScript(option.id), null)
                            ?: webViewAudioManager?.selectDeviceFromNativeUi(option.id)
                        showAudioSheet = false
                    },
                    onDismiss = { showAudioSheet = false },
                )
            }
        }
        }
    }
}

@Composable
private fun InvalidAudioDeviceDialog(
    invalidAudioDeviceReason: InvalidAudioDeviceReason,
    onDismiss: () -> Unit,
) {
    ErrorDialog(
        content = when (invalidAudioDeviceReason) {
            InvalidAudioDeviceReason.BT_AUDIO_DEVICE_DISABLED -> {
                stringResource(R.string.call_invalid_audio_device_bluetooth_devices_disabled)
            }
        },
        onSubmit = onDismiss,
    )
}

@Composable
private fun CallWebView(
    url: AsyncData<String>,
    userAgent: String,
    onPermissionsRequest: (PermissionRequest) -> Unit,
    onConsoleMessage: (ConsoleMessage) -> Unit,
    onCreateWebView: (WebView) -> Unit,
    onDestroyWebView: (WebView) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("WebView - can't be previewed")
        }
    } else {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                WebView(context).apply {
                    onCreateWebView(this)
                    setup(
                        userAgent = userAgent,
                        onPermissionsRequested = onPermissionsRequest,
                        onConsoleMessage = onConsoleMessage,
                    )
                }
            },
            update = { webView ->
                if (url is AsyncData.Success && webView.url != url.data) {
                    webView.loadUrl(url.data)
                }
            },
            onRelease = { webView ->
                onDestroyWebView(webView)
                webView.destroy()
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.setup(
    userAgent: String,
    onPermissionsRequested: (PermissionRequest) -> Unit,
    onConsoleMessage: (ConsoleMessage) -> Unit,
) {
    layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )

    with(settings) {
        javaScriptEnabled = true
        allowContentAccess = true
        allowFileAccess = true
        domStorageEnabled = true
        mediaPlaybackRequiresUserGesture = false
        @Suppress("DEPRECATION")
        databaseEnabled = true
        loadsImagesAutomatically = true
        userAgentString = userAgent
    }

    webChromeClient = object : WebChromeClient() {
        override fun onPermissionRequest(request: PermissionRequest) {
            onPermissionsRequested(request)
        }

        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
            onConsoleMessage(consoleMessage)
            return true
        }
    }
}

private fun WebView.addBackHandler(onBackPressed: () -> Unit) {
    addJavascriptInterface(
        JavascriptBackHandlerBridge(callback = onBackPressed),
        "backHandler"
    )
}

private fun WebView.dispatchEscKeyEvent() {
    dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ESCAPE))
    dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_ESCAPE))
}

@PreviewsDayNight
@Composable
internal fun CallScreenViewPreview(
    @PreviewParameter(CallScreenStateProvider::class) state: CallScreenState,
) = ElementPreview {
    CallScreenView(
        state = state,
        pipState = aPictureInPictureState(),
        requestPermissions = { _, _ -> },
        onConsoleMessage = {},
    )
}

@PreviewsDayNight
@Composable
internal fun InvalidAudioDeviceDialogPreview() = ElementPreview {
    InvalidAudioDeviceDialog(invalidAudioDeviceReason = InvalidAudioDeviceReason.BT_AUDIO_DEVICE_DISABLED) {}
}

internal class JavascriptBackHandlerBridge(
    private val callback: () -> Unit,
) {
    @JavascriptInterface
    fun onBackPressed() {
        callback()
    }
}
