package com.dtv.androidtv.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.TextureView
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.dtv.androidtv.DtvTvApp
import com.dtv.androidtv.R
import com.dtv.androidtv.data.DtvApi
import com.dtv.androidtv.data.library.DanmakuStyle
import com.dtv.androidtv.data.library.DanmakuStyleCycles
import com.dtv.androidtv.data.model.LineOption
import com.dtv.androidtv.data.model.StreamVariant
import com.dtv.androidtv.data.model.Streamer
import com.dtv.androidtv.player.StreamPlayback
import com.dtv.androidtv.ui.TvLayout
import com.dtv.androidtv.ui.components.platformShortName
import kotlinx.coroutines.delay

/** Keeps PlayerView + canvas danmaku handles for [AndroidView] update. */
private class PlayerHostViews(
    val playerView: PlayerView,
    val danmaku: DanmakuCanvasView,
)

private enum class PlayerOverlay {
    NONE,
    CHROME,
    SIDE_QUALITY,
    SIDE_DANMAKU,
    CHANNELS,
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PlayerScreen(
    api: DtvApi,
    platformId: String,
    roomId: String,
    fallbackNickname: String,
    onBack: () -> Unit,
    onSwitchRoom: (Streamer) -> Unit = {},
    viewModel: PlayerViewModel = viewModel(
        factory = PlayerViewModel.Factory(
            api = api,
            library = DtvTvApp.instance.libraryStore,
            catalog = DtvTvApp.instance.platforms,
            platformId = platformId,
            roomId = roomId,
            fallbackNickname = fallbackNickname,
        ),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }

    var isPlaying by remember { mutableStateOf(true) }
    var overlay by remember { mutableStateOf(PlayerOverlay.CHROME) }
    var interactionTick by remember { mutableStateOf(0L) }
    var backExitHintVisible by remember { mutableStateOf(false) }

    // Sync viewModel.chromeVisible -> local overlay for initial play hide
    LaunchedEffect(state.chromeVisible) {
        if (!state.chromeVisible && overlay == PlayerOverlay.CHROME) {
            overlay = PlayerOverlay.NONE
        } else if (state.chromeVisible && overlay == PlayerOverlay.NONE) {
            overlay = PlayerOverlay.CHROME
        }
    }

    // Sony / Leanback: without keep-screen-on + active MediaSession, live play
    // still trips screensaver/standby after the idle timeout.
    val keepAwakeTitle = state.info?.nickname
        ?: if (state.useTestHls) "测试流" else fallbackNickname.ifBlank { "直播" }
    PlayerKeepAwake(isPlaying = isPlaying, title = keepAwakeTitle)

    LaunchedEffect(backExitHintVisible) {
        if (backExitHintVisible) {
            delay(2_000)
            backExitHintVisible = false
        }
    }

    // Intuitive TV Back layering: close any overlay -> double-Back to exit.
    BackHandler {
        when {
            state.error != null || state.notLive -> onBack()
            overlay != PlayerOverlay.NONE -> {
                overlay = PlayerOverlay.NONE
                viewModel.setChromeVisible(false)
            }
            backExitHintVisible -> onBack()
            else -> backExitHintVisible = true
        }
    }

    val playback = remember(platformId) {
        StreamPlayback(
            context = context,
            scope = scope,
            platformId = platformId,
            resolveUrl = { quality, line -> viewModel.resolveFreshUrl(quality, line) },
        )
    }

    DisposableEffect(Unit) {
        playback.onError = { msg -> viewModel.reportPlaybackError(msg) }
        playback.onPlaying = {
            viewModel.clearError()
            if (overlay == PlayerOverlay.CHROME) {
                overlay = PlayerOverlay.NONE
                viewModel.setChromeVisible(false)
            }
        }
        playback.onIsPlayingChanged = { playing -> isPlaying = playing }
        playback.onRelayEvent = { event ->
            android.util.Log.i("PlayerScreen", "flv-relay: $event")
        }
        onDispose { playback.release() }
    }

    LaunchedEffect(state.selected, state.selectedLineId, state.useTestHls) {
        when {
            state.useTestHls -> playback.playTestHls()
            state.selected != null -> {
                val v = state.selected!!
                val info = state.info
                playback.play(
                    roomId = info?.roomId ?: roomId,
                    url = v.url,
                    format = v.format,
                    quality = v.id,
                    line = state.selectedLineId.ifBlank {
                        info?.lines?.firstOrNull()?.id.orEmpty()
                    },
                )
            }
        }
    }

    // Auto-hide overlays after inactivity (resets on every DPAD / button interaction).
    LaunchedEffect(
        overlay,
        interactionTick,
        state.error,
        state.notLive,
        state.loading,
        state.switching,
    ) {
        if (
            overlay != PlayerOverlay.NONE &&
            state.error == null &&
            !state.notLive &&
            !state.loading &&
            !state.switching
        ) {
            val timeoutMs = if (overlay == PlayerOverlay.CHROME) 5_000L else 12_000L
            delay(timeoutMs)
            overlay = PlayerOverlay.NONE
            viewModel.setChromeVisible(false)
        }
    }

    // Keep DPAD focus cleanly routed between hidden root, bottom chrome, and side drawers.
    LaunchedEffect(overlay, state.error, state.notLive) {
        if (state.error != null || state.notLive) return@LaunchedEffect
        when (overlay) {
            PlayerOverlay.NONE -> runCatching { rootFocus.requestFocus() }
            PlayerOverlay.CHROME -> runCatching { playPauseFocus.requestFocus() }
            PlayerOverlay.SIDE_QUALITY,
            PlayerOverlay.SIDE_DANMAKU,
            PlayerOverlay.CHANNELS,
            -> runCatching { panelFocus.requestFocus() }
        }
    }

    val hasQualityOrLine = state.canCycleQuality || state.canCycleLine
    val showDanmakuToggle = roomId != "test" && state.danmakuSupported
    val canQuickSwitch = roomId != "test" && state.quickChannels.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                if (overlay != PlayerOverlay.NONE && code != KeyEvent.KEYCODE_BACK) {
                    interactionTick += 1
                }
                if (state.error != null || state.notLive) return@onPreviewKeyEvent false

                when (code) {
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    -> {
                        if (overlay == PlayerOverlay.NONE) {
                            backExitHintVisible = false
                            overlay = if (canQuickSwitch) {
                                PlayerOverlay.CHANNELS
                            } else {
                                viewModel.setChromeVisible(true)
                                PlayerOverlay.CHROME
                            }
                            interactionTick += 1
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_MENU -> {
                        if (overlay == PlayerOverlay.NONE || overlay == PlayerOverlay.CHROME) {
                            backExitHintVisible = false
                            overlay = when {
                                hasQualityOrLine -> PlayerOverlay.SIDE_QUALITY
                                showDanmakuToggle -> PlayerOverlay.SIDE_DANMAKU
                                else -> PlayerOverlay.CHROME
                            }
                            interactionTick += 1
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_DPAD_RIGHT,
                    -> {
                        if (overlay == PlayerOverlay.NONE) {
                            backExitHintVisible = false
                            viewModel.setChromeVisible(true)
                            overlay = PlayerOverlay.CHROME
                            interactionTick += 1
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        if (!state.notLive && state.error == null) {
            val showDanmaku = roomId != "test" && state.danmakuSupported
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx)
                        .inflate(R.layout.player_view_texture, null, false) as PlayerView)
                        .apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            isFocusable = false
                            isFocusableInTouchMode = false
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            useController = false
                            player = playback.player

                            val surface = videoSurfaceView
                            android.util.Log.i(
                                "PlayerScreen",
                                "surface=${surface?.javaClass?.simpleName} " +
                                    "texture=${surface is TextureView}",
                            )

                            val danmaku = DanmakuCanvasView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                elevation = 4f
                            }
                            val overlayFrame = overlayFrameLayout
                                ?: error("PlayerView missing exo_overlay")
                            overlayFrame.addView(danmaku)
                            tag = PlayerHostViews(this, danmaku)
                        }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f),
                update = { playerView ->
                    val host = playerView.tag as PlayerHostViews
                    host.playerView.player = playback.player
                    if (showDanmaku) {
                        host.danmaku.applyStyle(state.danmakuStyle)
                        host.danmaku.setOverlayEnabled(state.danmakuEnabled)
                        host.danmaku.submit(state.danmakuMessages)
                    } else {
                        host.danmaku.setOverlayEnabled(false)
                        host.danmaku.submit(emptyList())
                    }
                },
            )
        }

        // Loading / switching pill with CircularProgressIndicator
        if (state.loading || state.switching) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(28.dp))
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = if (state.switching) "正在切换线路…" else "正在解析直播流…",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        when {
            state.notLive -> {
                Box(Modifier.zIndex(2f).fillMaxSize()) {
                    StatusPanel(
                        title = state.info?.nickname ?: fallbackNickname.ifBlank { "直播间" },
                        message = "主播未开播",
                        primaryLabel = "重试",
                        onPrimary = { viewModel.load() },
                        secondaryLabel = "返回",
                        onSecondary = onBack,
                    )
                }
            }
            state.error != null -> {
                Box(Modifier.zIndex(2f).fillMaxSize()) {
                    StatusPanel(
                        title = "播放出错",
                        message = state.error ?: "",
                        primaryLabel = "重试",
                        onPrimary = { viewModel.load() },
                        secondaryLabel = "返回",
                        onSecondary = onBack,
                    )
                }
            }
            overlay == PlayerOverlay.CHROME -> {
                val qualityText = state.selected?.let { "${it.label} · ${it.format.uppercase()}" }
                val lineText = state.lineLabel
                val qualityPill = listOfNotNull(state.selected?.label, state.lineLabel)
                    .joinToString(" · ")
                    .ifBlank { "画质/线路" }

                Box(Modifier.zIndex(2f).fillMaxSize()) {
                    PlayerChrome(
                        nickname = state.info?.nickname
                            ?: if (state.useTestHls) "测试流" else fallbackNickname,
                        title = state.info?.title
                            ?: if (state.useTestHls) "Media3 测试 HLS" else "",
                        qualityLabel = listOfNotNull(
                            qualityText,
                            lineText?.let { "线路 $it" },
                            if (state.danmakuEnabled && state.danmakuChatCount > 0) {
                                "弹幕 ${state.danmakuChatCount}"
                            } else {
                                null
                            },
                        ).joinToString(" · ").ifBlank { null },
                        followed = state.followed,
                        danmakuEnabled = state.danmakuEnabled,
                        playPauseFocus = playPauseFocus,
                        isPlaying = isPlaying,
                        showFollow = roomId != "test",
                        showDanmakuToggle = showDanmakuToggle,
                        showQualitySheet = hasQualityOrLine,
                        showQuickChannels = canQuickSwitch,
                        qualityButtonLabel = qualityPill,
                        onPlayPause = {
                            interactionTick += 1
                            val p = playback.player
                            if (p.isPlaying) p.pause() else p.play()
                            isPlaying = p.playWhenReady
                        },
                        onToggleFollow = {
                            interactionTick += 1
                            viewModel.toggleFollow()
                        },
                        onToggleDanmaku = {
                            interactionTick += 1
                            viewModel.toggleDanmaku()
                        },
                        onOpenQualitySheet = {
                            interactionTick += 1
                            overlay = PlayerOverlay.SIDE_QUALITY
                        },
                        onOpenDanmakuSheet = {
                            interactionTick += 1
                            overlay = PlayerOverlay.SIDE_DANMAKU
                        },
                        onOpenChannels = {
                            interactionTick += 1
                            overlay = PlayerOverlay.CHANNELS
                        },
                    )
                }
            }
            overlay == PlayerOverlay.SIDE_QUALITY || overlay == PlayerOverlay.SIDE_DANMAKU -> {
                Box(Modifier.zIndex(2f).fillMaxSize()) {
                    PlayerSideSheet(
                        mode = overlay,
                        variants = state.info?.variants.orEmpty(),
                        selectedVariantId = state.selected?.id.orEmpty(),
                        lines = state.info?.lines.orEmpty(),
                        selectedLineId = state.selectedLineId,
                        danmakuEnabled = state.danmakuEnabled,
                        danmakuStyle = state.danmakuStyle,
                        showDanmaku = showDanmakuToggle,
                        firstFocus = panelFocus,
                        onSelectVariant = { v ->
                            interactionTick += 1
                            viewModel.selectQuality(v)
                        },
                        onSelectLine = { id ->
                            interactionTick += 1
                            viewModel.selectLine(id)
                        },
                        onToggleDanmaku = {
                            interactionTick += 1
                            viewModel.toggleDanmaku()
                        },
                        onCycleFont = {
                            interactionTick += 1
                            viewModel.cycleDanmakuFont()
                        },
                        onCycleOpacity = {
                            interactionTick += 1
                            viewModel.cycleDanmakuOpacity()
                        },
                        onCycleSpeed = {
                            interactionTick += 1
                            viewModel.cycleDanmakuSpeed()
                        },
                    )
                }
            }
            overlay == PlayerOverlay.CHANNELS -> {
                Box(Modifier.zIndex(2f).fillMaxSize()) {
                    ChannelSwitchDrawer(
                        channels = state.quickChannels,
                        currentPlatform = platformId,
                        currentRoomId = roomId,
                        firstFocus = panelFocus,
                        onPick = { room ->
                            overlay = PlayerOverlay.NONE
                            viewModel.setChromeVisible(false)
                            onSwitchRoom(room)
                        },
                    )
                }
            }
        }

        if (backExitHintVisible && overlay == PlayerOverlay.NONE && state.error == null && !state.notLive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = TvLayout.SafeVertical + 12.dp)
                    .zIndex(3f)
                    .background(
                        Color.Black.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "再按一次返回键退出播放",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

/**
 * Holds the Activity window awake and publishes a playing MediaSession while
 * [PlayerScreen] is composed; both are cleared in [DisposableEffect] onDispose
 * so leaving the player restores normal TV screensaver / standby behavior.
 */
@Composable
private fun PlayerKeepAwake(isPlaying: Boolean, title: String) {
    val view = LocalView.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val mediaSession = remember(context) {
        MediaSession(context.applicationContext, "dtv-live").apply {
            setCallback(object : MediaSession.Callback() {})
        }
    }

    DisposableEffect(Unit) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        view.keepScreenOn = true
        mediaSession.isActive = true
        onDispose {
            view.keepScreenOn = false
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            mediaSession.isActive = false
            mediaSession.release()
        }
    }

    LaunchedEffect(isPlaying, title) {
        val display = title.ifBlank { "直播" }
        mediaSession.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, display)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, display)
                .build(),
        )
        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    if (isPlaying) 1f else 0f,
                )
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE,
                )
                .build(),
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerChrome(
    nickname: String,
    title: String,
    qualityLabel: String?,
    followed: Boolean,
    danmakuEnabled: Boolean,
    playPauseFocus: FocusRequester,
    isPlaying: Boolean,
    showFollow: Boolean,
    showDanmakuToggle: Boolean,
    showQualitySheet: Boolean,
    showQuickChannels: Boolean,
    qualityButtonLabel: String,
    onPlayPause: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleDanmaku: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenDanmakuSheet: () -> Unit,
    onOpenChannels: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top metadata bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent),
                    ),
                )
                .padding(
                    start = TvLayout.SafeHorizontal,
                    end = TvLayout.SafeHorizontal,
                    top = TvLayout.SafeVertical,
                    bottom = 44.dp,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    nickname,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                if (title.isNotBlank()) {
                    Text(
                        title,
                        color = Color.White.copy(alpha = 0.86f),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                qualityLabel?.let {
                    Text(
                        it,
                        color = Color.White.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            Text(
                text = if (showQuickChannels) "上下键换台 · 菜单键设置 · 返回键退出" else "菜单键设置 · 返回键退出",
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        // Bottom slim control bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)),
                    ),
                )
                .padding(
                    start = TvLayout.SafeHorizontal,
                    end = TvLayout.SafeHorizontal,
                    top = 40.dp,
                    bottom = TvLayout.SafeVertical,
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChromeButton(
                label = if (isPlaying) "暂停" else "播放",
                icon = Icons.Rounded.PlayArrow,
                onClick = onPlayPause,
                modifier = Modifier.focusRequester(playPauseFocus),
            )
            if (showFollow) {
                ChromeButton(
                    label = if (followed) "已关注" else "关注",
                    icon = if (followed) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    active = followed,
                    onClick = onToggleFollow,
                )
            }
            if (showDanmakuToggle) {
                ChromeButton(
                    label = if (danmakuEnabled) "弹幕开" else "弹幕关",
                    active = danmakuEnabled,
                    onClick = onToggleDanmaku,
                )
            }
            if (showQualitySheet) {
                ChromeButton(
                    label = qualityButtonLabel,
                    onClick = onOpenQualitySheet,
                )
            }
            if (showDanmakuToggle) {
                ChromeButton(
                    label = "弹幕设置",
                    icon = Icons.Rounded.Settings,
                    onClick = onOpenDanmakuSheet,
                )
            }
            if (showQuickChannels) {
                Spacer(Modifier.weight(1f))
                ChromeButton(
                    label = "换台",
                    icon = Icons.Rounded.List,
                    onClick = onOpenChannels,
                )
            }
        }
    }
}

/** Right-aligned translucent settings drawer for direct quality/line selection and danmaku style. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerSideSheet(
    mode: PlayerOverlay,
    variants: List<StreamVariant>,
    selectedVariantId: String,
    lines: List<LineOption>,
    selectedLineId: String,
    danmakuEnabled: Boolean,
    danmakuStyle: DanmakuStyle,
    showDanmaku: Boolean,
    firstFocus: FocusRequester,
    onSelectVariant: (StreamVariant) -> Unit,
    onSelectLine: (String) -> Unit,
    onToggleDanmaku: () -> Unit,
    onCycleFont: () -> Unit,
    onCycleOpacity: () -> Unit,
    onCycleSpeed: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(340.dp)
                .fillMaxHeight()
                .background(Color(0xFF0E1118).copy(alpha = 0.94f))
                .padding(horizontal = 24.dp, vertical = TvLayout.SafeVertical),
        ) {
            Text(
                text = if (mode == PlayerOverlay.SIDE_QUALITY) "画质与线路" else "弹幕设置",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Text(
                text = "按返回键关闭",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (mode == PlayerOverlay.SIDE_QUALITY) {
                    if (variants.isNotEmpty()) {
                        item(key = "hdr-quality") {
                            SheetSectionTitle("清晰度")
                        }
                        items(variants, key = { "q:${it.id}:${it.label}" }) { v ->
                            val isFirst = v == variants.firstOrNull()
                            SheetOptionRow(
                                label = v.label,
                                trailing = v.format.uppercase(),
                                selected = v.id == selectedVariantId,
                                onClick = { onSelectVariant(v) },
                                modifier = if (isFirst) Modifier.focusRequester(firstFocus) else Modifier,
                            )
                        }
                    }
                    if (lines.isNotEmpty()) {
                        item(key = "hdr-line") {
                            Spacer(Modifier.height(10.dp))
                            SheetSectionTitle("播放线路")
                        }
                        items(lines, key = { "l:${it.id}" }) { line ->
                            val isFirst = variants.isEmpty() && line == lines.firstOrNull()
                            SheetOptionRow(
                                label = line.label,
                                trailing = null,
                                selected = line.id == selectedLineId,
                                onClick = { onSelectLine(line.id) },
                                modifier = if (isFirst) Modifier.focusRequester(firstFocus) else Modifier,
                            )
                        }
                    }
                } else if (showDanmaku) {
                    item(key = "dm-toggle") {
                        SheetOptionRow(
                            label = "弹幕显示",
                            trailing = if (danmakuEnabled) "已开启" else "已关闭",
                            selected = danmakuEnabled,
                            onClick = onToggleDanmaku,
                            modifier = Modifier.focusRequester(firstFocus),
                        )
                    }
                    item(key = "dm-font") {
                        SheetOptionRow(
                            label = "弹幕字号",
                            trailing = "${danmakuStyle.fontSizePx}px",
                            selected = false,
                            onClick = onCycleFont,
                        )
                    }
                    item(key = "dm-opacity") {
                        SheetOptionRow(
                            label = "弹幕透明度",
                            trailing = DanmakuStyleCycles.formatOpacity(danmakuStyle.opacity),
                            selected = false,
                            onClick = onCycleOpacity,
                        )
                    }
                    item(key = "dm-speed") {
                        SheetOptionRow(
                            label = "弹幕速度",
                            trailing = DanmakuStyleCycles.formatSpeedLabel(danmakuStyle.durationMs),
                            selected = false,
                            onClick = onCycleSpeed,
                        )
                    }
                }
            }
        }
    }
}

/** Left-aligned quick channel switcher drawer (follows + recent rooms). */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelSwitchDrawer(
    channels: List<Streamer>,
    currentPlatform: String,
    currentRoomId: String,
    firstFocus: FocusRequester,
    onPick: (Streamer) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(340.dp)
                .fillMaxHeight()
                .background(Color(0xFF0E1118).copy(alpha = 0.94f))
                .padding(horizontal = 20.dp, vertical = TvLayout.SafeVertical),
        ) {
            Text(
                text = "快速换台",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Text(
                text = "关注与最近观看 · 按确认切换",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    items = channels,
                    key = { "${it.platform}:${it.id}" },
                ) { room ->
                    val isCurrent = room.id == currentRoomId &&
                        room.platform.equals(currentPlatform, ignoreCase = true)
                    val isFirst = room == channels.firstOrNull()
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        onClick = { onPick(room) },
                        shape = ClickableSurfaceDefaults.shape(shape = shape),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (isCurrent) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            },
                            focusedContainerColor = Color.White.copy(alpha = 0.22f),
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = if (isCurrent) {
                                Border(
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                                    shape = shape,
                                )
                            } else {
                                Border.None
                            },
                            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isFirst) Modifier.focusRequester(firstFocus) else Modifier),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (room.isLive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f),
                                    ),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.nickname.ifBlank { "房间 ${room.id}" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        val plat = platformShortName(room.platform)
                                        if (plat.isNotBlank()) append(plat)
                                        if (room.title.isNotBlank()) {
                                            if (isNotEmpty()) append(" · ")
                                            append(room.title)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isCurrent) {
                                Text(
                                    text = "当前",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SheetSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White.copy(alpha = 0.6f),
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SheetOptionRow(
    label: String,
    trailing: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
            } else {
                Color.White.copy(alpha = 0.08f)
            },
            focusedContainerColor = Color.White.copy(alpha = 0.22f),
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) {
                Border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                    shape = shape,
                )
            } else {
                Border.None
            },
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!trailing.isNullOrBlank()) {
                    Text(
                        text = trailing,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.secondary,
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChromeButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
            } else {
                Color.White.copy(alpha = 0.14f)
            },
            focusedContainerColor = Color.White.copy(alpha = 0.26f),
            pressedContainerColor = Color.White.copy(alpha = 0.34f),
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (active) {
                Border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                    shape = shape,
                )
            } else {
                Border.None
            },
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun StatusPanel(
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.76f))
            .padding(TvLayout.ScreenPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Text(
                message,
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChromeButton(label = primaryLabel, onClick = onPrimary, active = true)
                ChromeButton(label = secondaryLabel, onClick = onSecondary)
            }
        }
    }
}
