package com.dtv.androidtv.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.dtv.androidtv.BuildConfig
import com.dtv.androidtv.DtvTvApp
import com.dtv.androidtv.data.PlatformCatalog
import com.dtv.androidtv.data.library.DanmakuStyle
import com.dtv.androidtv.data.library.DanmakuStyleCycles
import com.dtv.androidtv.data.model.AuthAccount
import com.dtv.androidtv.data.model.LivePlatform
import com.dtv.androidtv.data.model.QRLoginStatus
import com.dtv.androidtv.ui.TvActionButton
import com.dtv.androidtv.ui.TvConfirmDialog
import com.dtv.androidtv.ui.TvLayout
import com.dtv.androidtv.ui.TvScreenBackground
import com.dtv.androidtv.ui.TvSectionHeader
import com.dtv.androidtv.ui.TvSettingsRow

private enum class SettingsCategory(val label: String, val icon: ImageVector) {
    ACCOUNTS("账号管理", Icons.Rounded.AccountCircle),
    PLAYBACK("弹幕与播放", Icons.Rounded.PlayArrow),
    DATA("数据管理", Icons.Rounded.Delete),
    ABOUT("关于", Icons.Rounded.Info),
}

private enum class PendingClearAction {
    FOLLOWS,
    RECENT,
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsScreen(
    catalog: PlatformCatalog,
    onBack: () -> Unit,
    onPlayTest: (() -> Unit)? = null,
    viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            catalog = catalog,
            authStore = DtvTvApp.instance.authStore,
            library = DtvTvApp.instance.libraryStore,
        ),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val qr by viewModel.qr.collectAsStateWithLifecycle()
    var pendingClear by remember { mutableStateOf<PendingClearAction?>(null) }

    BackHandler {
        when {
            pendingClear != null -> pendingClear = null
            qr != null -> viewModel.cancelQr()
            else -> onBack()
        }
    }

    TvScreenBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            if (qr != null) {
                QrLoginPanel(
                    state = qr!!,
                    platformLabel = catalog.label(qr!!.platform),
                    onRefresh = viewModel::refreshQr,
                    onCancel = viewModel::cancelQr,
                )
            } else {
                SettingsTwoPane(
                    catalog = catalog,
                    state = state,
                    onBack = onBack,
                    onLogin = viewModel::startQrLogin,
                    onLogout = viewModel::logout,
                    onToggleDanmaku = viewModel::toggleDanmakuDefault,
                    onCycleFont = viewModel::cycleDanmakuFont,
                    onCycleOpacity = viewModel::cycleDanmakuOpacity,
                    onCycleSpeed = viewModel::cycleDanmakuSpeed,
                    onRequestClearFollows = {
                        if (state.followCount > 0) pendingClear = PendingClearAction.FOLLOWS
                    },
                    onRequestClearRecent = {
                        if (state.recentCount > 0) pendingClear = PendingClearAction.RECENT
                    },
                    onPlayTest = onPlayTest,
                )
            }

            pendingClear?.let { action ->
                val isFollows = action == PendingClearAction.FOLLOWS
                TvConfirmDialog(
                    title = if (isFollows) "确认清空关注列表？" else "确认清空最近观看？",
                    message = if (isFollows) {
                        "将删除本机保存的 ${state.followCount} 个关注主播，操作不可恢复。"
                    } else {
                        "将删除本机保存的 ${state.recentCount} 条观看记录，操作不可恢复。"
                    },
                    confirmLabel = "确认清空",
                    cancelLabel = "取消",
                    onConfirm = {
                        if (isFollows) viewModel.clearFollows() else viewModel.clearRecent()
                        pendingClear = null
                    },
                    onDismiss = { pendingClear = null },
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun SettingsTwoPane(
    catalog: PlatformCatalog,
    state: SettingsUiState,
    onBack: () -> Unit,
    onLogin: (LivePlatform) -> Unit,
    onLogout: (LivePlatform) -> Unit,
    onToggleDanmaku: () -> Unit,
    onCycleFont: () -> Unit,
    onCycleOpacity: () -> Unit,
    onCycleSpeed: () -> Unit,
    onRequestClearFollows: () -> Unit,
    onRequestClearRecent: () -> Unit,
    onPlayTest: (() -> Unit)?,
) {
    var activeCategory by remember { mutableStateOf(SettingsCategory.ACCOUNTS) }

    Row(modifier = Modifier.fillMaxSize()) {
        // Left category menu
        Column(
            modifier = Modifier
                .width(236.dp)
                .fillMaxHeight()
                .background(Color(0xFF0A0D14).copy(alpha = 0.94f))
                .padding(
                    start = 24.dp,
                    end = 16.dp,
                    top = TvLayout.SafeVertical,
                    bottom = TvLayout.SafeVertical,
                )
                .focusRestorer(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
            )

            SettingsCategory.entries.forEach { cat ->
                val selected = cat == activeCategory
                val shape = RoundedCornerShape(10.dp)
                Surface(
                    onClick = { activeCategory = cat },
                    shape = ClickableSurfaceDefaults.shape(shape = shape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (selected) {
                            Color.White.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        },
                        focusedContainerColor = Color.White.copy(alpha = 0.22f),
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = if (selected) {
                            Border(
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                                shape = shape,
                            )
                        } else {
                            Border.None
                        },
                        focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.8f),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            TvActionButton(
                label = "返回首页",
                icon = Icons.Rounded.ArrowBack,
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Right detail pane
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(TvLayout.ContentPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            when (activeCategory) {
                SettingsCategory.ACCOUNTS -> {
                    TvSectionHeader(
                        title = "账号管理",
                        subtitle = "扫码登录解锁斗鱼原画与 B 站更高清晰度（虎牙、抖音暂无扫码）",
                    )
                    catalog.loginPlatforms.forEach { platform ->
                        val account = state.accounts.firstOrNull { it.platform == platform.id }
                            ?: AuthAccount(platform = platform.id, loggedIn = false)
                        TvSettingsRow(
                            title = catalog.label(platform),
                            subtitle = if (account.loggedIn) {
                                "已登录 · ${account.userName.ifBlank { "账号" }}"
                            } else {
                                "未登录 · 按确认键展示大屏二维码"
                            },
                            actionLabel = if (account.loggedIn) "退出登录" else "扫码登录",
                            destructive = account.loggedIn,
                            onClick = {
                                if (account.loggedIn) onLogout(platform) else onLogin(platform)
                            },
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }

                SettingsCategory.PLAYBACK -> {
                    TvSectionHeader(
                        title = "弹幕与播放",
                        subtitle = "实时预览当前弹幕样式，播放页按菜单键也可随时调整",
                    )
                    DanmakuPreviewBox(
                        enabled = state.danmakuDefaultOn,
                        style = state.danmakuStyle,
                    )
                    Spacer(Modifier.height(16.dp))
                    TvSettingsRow(
                        title = "默认开启弹幕",
                        subtitle = if (state.danmakuDefaultOn) "进入直播间自动开启" else "进入直播间默认关闭",
                        actionLabel = if (state.danmakuDefaultOn) "已开启" else "已关闭",
                        onClick = onToggleDanmaku,
                    )
                    Spacer(Modifier.height(10.dp))
                    val style = state.danmakuStyle
                    TvSettingsRow(
                        title = "弹幕字号",
                        subtitle = "范围 14px – 30px（步进 2）",
                        actionLabel = "${style.fontSizePx}px",
                        onClick = onCycleFont,
                    )
                    Spacer(Modifier.height(10.dp))
                    TvSettingsRow(
                        title = "弹幕透明度",
                        subtitle = "范围 20% – 100%",
                        actionLabel = DanmakuStyleCycles.formatOpacity(style.opacity),
                        onClick = onCycleOpacity,
                    )
                    Spacer(Modifier.height(10.dp))
                    TvSettingsRow(
                        title = "弹幕滚动速度",
                        subtitle = "屏幕横穿时长",
                        actionLabel = DanmakuStyleCycles.formatSpeedLabel(style.durationMs),
                        onClick = onCycleSpeed,
                    )
                }

                SettingsCategory.DATA -> {
                    TvSectionHeader(
                        title = "本地数据管理",
                        subtitle = "数据仅保存在本机 SharedPreferences 中",
                    )
                    TvSettingsRow(
                        title = "清空关注列表",
                        subtitle = "当前已关注 ${state.followCount} 位主播",
                        actionLabel = if (state.followCount > 0) "清空" else "无数据",
                        destructive = state.followCount > 0,
                        onClick = onRequestClearFollows,
                    )
                    Spacer(Modifier.height(12.dp))
                    TvSettingsRow(
                        title = "清空最近观看",
                        subtitle = "当前已记录 ${state.recentCount} 个直播间",
                        actionLabel = if (state.recentCount > 0) "清空" else "无数据",
                        destructive = state.recentCount > 0,
                        onClick = onRequestClearRecent,
                    )
                }

                SettingsCategory.ABOUT -> {
                    TvSectionHeader(
                        title = "关于 DTV",
                        subtitle = "多平台 Android TV 直播客户端",
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = state.versionLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                        Text(
                            text = "支持平台：斗鱼 · 虎牙 · 抖音 · B站",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                        Text(
                            text = "技术栈：Compose for TV · Media3 · 原生多平台弹幕引擎",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.55f),
                        )
                    }
                    if (BuildConfig.DEBUG && onPlayTest != null) {
                        Spacer(Modifier.height(18.dp))
                        TvActionButton(
                            label = "播放调试测试流 (HLS)",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = onPlayTest,
                        )
                    }
                }
            }

            state.message?.let { msg ->
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Simulated video screen previewing live danmaku font size and opacity. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DanmakuPreviewBox(
    enabled: Boolean,
    style: DanmakuStyle,
) {
    val previewFontSp = (style.fontSizePx * 0.85f).coerceIn(12f, 26f).sp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(124.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF141B29), Color(0xFF1E2638), Color(0xFF101520)),
                ),
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        if (!enabled) {
            Text(
                text = "弹幕已设为默认关闭",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "666666666 这波操作太丝滑了！",
                    fontSize = previewFontSp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = style.opacity),
                    maxLines = 1,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "前排围观 · 大屏看直播真爽",
                        fontSize = previewFontSp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF7CE8FF).copy(alpha = style.opacity),
                        maxLines = 1,
                    )
                }
                Text(
                    text = "速度：${DanmakuStyleCycles.formatSpeedLabel(style.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.5f),
                )
            }
        }
    }
}

/** Two-column TV QR login screen with clear step guide and status badge. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun QrLoginPanel(
    state: QrLoginUiState,
    platformLabel: String,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(TvLayout.ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        // Left: QR code card
        Box(
            modifier = Modifier
                .size(280.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (state.success) Color(0xFF162A22) else Color.White)
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            val url = state.code?.url
            when {
                state.success -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color(0xFF7CFFB2),
                            modifier = Modifier.size(64.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "登录成功",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF7CFFB2),
                        )
                    }
                }
                state.loading -> {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                !url.isNullOrBlank() -> {
                    val bitmap = remember(url) { encodeQrImageBitmap(url, sizePx = 720) }
                    Image(
                        bitmap = bitmap,
                        contentDescription = "登录二维码",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    Text(
                        text = "二维码获取失败",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.DarkGray,
                    )
                }
            }
        }

        Spacer(Modifier.width(48.dp))

        // Right: instructions + status + actions
        Column(
            modifier = Modifier.width(380.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "$platformLabel 扫码登录",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = state.statusMessage,
                style = MaterialTheme.typography.titleMedium,
                color = when (state.status) {
                    QRLoginStatus.SUCCESS -> Color(0xFF7CFFB2)
                    QRLoginStatus.EXPIRED, QRLoginStatus.ERROR -> Color(0xFFFF8A80)
                    QRLoginStatus.SCANNED -> Color(0xFFFFD54F)
                    else -> MaterialTheme.colorScheme.secondary
                },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "1. 打开手机 $platformLabel App\n2. 使用扫一扫扫描左侧二维码\n3. 在手机上确认登录即可解锁更高画质",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.72f),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (state.status == QRLoginStatus.EXPIRED || state.error != null) {
                    TvActionButton(
                        label = "刷新二维码",
                        onClick = onRefresh,
                        emphasized = true,
                    )
                }
                TvActionButton(
                    label = if (state.success) "完成" else "取消",
                    onClick = onCancel,
                    emphasized = state.success,
                )
            }
        }
    }
}
