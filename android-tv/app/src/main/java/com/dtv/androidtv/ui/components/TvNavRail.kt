package com.dtv.androidtv.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.dtv.androidtv.data.model.LivePlatform
import com.dtv.androidtv.ui.TvLayout
import com.dtv.androidtv.ui.browse.BrowseTab

/**
 * TV-native left navigation rail.
 *
 * Collapses to an icon-only bar when focus is in the content pane, and smoothly
 * expands when DPAD moves into the rail so labels are legible at 10-foot.
 */
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun TvNavRail(
    activeTab: BrowseTab,
    liveFollowCount: Int,
    labelOf: (LivePlatform) -> String,
    onSelectTab: (BrowseTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var railHasFocus by remember { mutableStateOf(false) }
    val width by animateDpAsState(
        targetValue = if (railHasFocus) TvLayout.RailExpandedWidth else TvLayout.RailCollapsedWidth,
        animationSpec = tween(durationMillis = 160),
        label = "nav-rail-width",
    )

    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .background(Color(0xFF0A0D14).copy(alpha = 0.94f))
            .onFocusChanged { railHasFocus = it.hasFocus }
            .padding(
                start = 14.dp,
                end = 10.dp,
                top = TvLayout.SafeVertical,
                bottom = TvLayout.SafeVertical,
            )
            .focusRestorer(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Brand mark
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = if (railHasFocus) Alignment.CenterStart else Alignment.Center,
        ) {
            Text(
                text = if (railHasFocus) "DTV 直播" else "DTV",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
        }

        Spacer(Modifier.height(6.dp))

        RailIconItem(
            icon = Icons.Rounded.Search,
            label = "搜索",
            selected = false,
            expanded = railHasFocus,
            onClick = onOpenSearch,
        )

        RailIconItem(
            icon = Icons.Rounded.Favorite,
            label = "我的",
            selected = activeTab is BrowseTab.MyLibrary,
            expanded = railHasFocus,
            badgeCount = liveFollowCount,
            onClick = { onSelectTab(BrowseTab.MyLibrary) },
        )

        Spacer(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 8.dp)
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.1f)),
        )

        LivePlatform.entries.forEach { platform ->
            RailPlatformItem(
                platform = platform,
                label = labelOf(platform),
                selected = (activeTab as? BrowseTab.Platform)?.platform == platform,
                expanded = railHasFocus,
                onClick = { onSelectTab(BrowseTab.Platform(platform)) },
            )
        }

        Spacer(Modifier.weight(1f))

        RailIconItem(
            icon = Icons.Rounded.Settings,
            label = "设置",
            selected = false,
            expanded = railHasFocus,
            onClick = onOpenSettings,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RailIconItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    badgeCount: Int = 0,
    onClick: () -> Unit,
) {
    RailSurface(
        selected = selected,
        onClick = onClick,
    ) { isFocused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        isFocused -> Color.White
                        selected -> MaterialTheme.colorScheme.primary
                        else -> Color.White.copy(alpha = 0.72f)
                    },
                    modifier = Modifier.size(22.dp),
                )
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
            if (expanded) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (badgeCount > 0) "$label ($badgeCount)" else label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected || isFocused) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isFocused || selected) Color.White else Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RailPlatformItem(
    platform: LivePlatform,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val (glyph, accent) = platformBadge(platform)
    RailSurface(
        selected = selected,
        onClick = onClick,
    ) { isFocused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected || isFocused) accent else accent.copy(alpha = 0.32f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = glyph,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                )
            }
            if (expanded) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected || isFocused) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isFocused || selected) Color.White else Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RailSurface(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable (isFocused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                Color.White.copy(alpha = 0.12f)
            } else {
                Color.Transparent
            },
            focusedContainerColor = Color.White.copy(alpha = 0.22f),
            pressedContainerColor = Color.White.copy(alpha = 0.28f),
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) {
                Border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
    ) {
        content(focused)
    }
}

internal fun platformBadge(platform: LivePlatform): Pair<String, Color> = when (platform) {
    LivePlatform.DOUYU -> "鱼" to Color(0xFFFF6A00)
    LivePlatform.HUYA -> "牙" to Color(0xFFE5A00D)
    LivePlatform.DOUYIN -> "抖" to Color(0xFFFE2C55)
    LivePlatform.BILIBILI -> "B" to Color(0xFFFB7299)
}
