package com.dtv.androidtv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.dtv.androidtv.data.model.LivePlatform
import com.dtv.androidtv.data.model.Streamer
import com.dtv.androidtv.ui.TvLayout
import java.util.Locale

/**
 * Horizontal TV row with per-row focus memory.
 */
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun RoomRow(
    title: String,
    rooms: List<Streamer>,
    focusedIndex: Int,
    onFocusedIndex: (Int) -> Unit,
    onOpenRoom: (Streamer) -> Unit,
    emptyHint: String? = null,
    indexOffset: Int = 0,
    cardWidth: Dp = 240.dp,
    showPlatformBadge: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = TvLayout.SectionTitleBottom),
            )
        }
        if (rooms.isEmpty()) {
            Text(
                text = emptyHint ?: "暂无内容",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp),
            )
            return
        }

        val listState = rememberLazyListState()
        val localFocused = focusedIndex - indexOffset
        LaunchedEffect(localFocused, rooms.size) {
            if (rooms.isEmpty()) return@LaunchedEffect
            if (localFocused !in rooms.indices) return@LaunchedEffect
            listState.animateScrollToItem(localFocused)
        }

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(TvLayout.CardSpacing),
            contentPadding = TvLayout.RowContentPadding,
            modifier = Modifier
                .fillMaxWidth()
                .focusRestorer(),
        ) {
            itemsIndexed(rooms, key = { _, room -> "${room.platform}:${room.id}" }) { index, room ->
                RoomCard(
                    room = room,
                    onClick = { onOpenRoom(room) },
                    showPlatformBadge = showPlatformBadge,
                    modifier = Modifier
                        .width(cardWidth)
                        .onFocusChanged { state ->
                            if (state.isFocused) onFocusedIndex(indexOffset + index)
                        },
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RoomCard(
    room: Streamer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showPlatformBadge: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    val platform = LivePlatform.fromId(room.platform)
    val (_, platformAccent) = platformBadge(platform)
    val platformLabel = platformShortName(room.platform)
    val viewersText = formatViewers(room.viewers)

    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = Color(0xFF232938),
            pressedContainerColor = Color(0xFF2B3244),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape = shape),
            focusedBorder = Border(BorderStroke(2.5.dp, Color.White), shape = shape),
        ),
        modifier = modifier,
    ) {
        Column {
            // 16:9 Cover with LIVE / platform badge & bottom viewer scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF1F2433)),
            ) {
                if (room.cover.isNotBlank()) {
                    AsyncImage(
                        model = room.cover,
                        contentDescription = room.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Top-left live / platform badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(
                            color = Color.Black.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (room.isLive) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = if (showPlatformBadge && platformLabel.isNotBlank()) {
                                platformLabel
                            } else {
                                "LIVE"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    } else {
                        Text(
                            text = if (showPlatformBadge && platformLabel.isNotBlank()) {
                                "$platformLabel · 未开播"
                            } else {
                                "未开播"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                }

                // Bottom scrim: category (left) + viewer count (right)
                if (room.categoryName.isNotBlank() || viewersText != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                                ),
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = room.categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (viewersText != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = viewersText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Bottom metadata row: circular avatar + title + nickname
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(platformAccent.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (room.avatar.isNotBlank()) {
                        AsyncImage(
                            model = room.avatar,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val initial = room.nickname.trim().firstOrNull()?.toString() ?: "播"
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.title.ifBlank { room.nickname.ifBlank { "房间 ${room.id}" } },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = room.nickname.ifBlank { "房间 ${room.id}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

internal fun platformShortName(raw: String): String = when (raw.lowercase(Locale.ROOT)) {
    "huya" -> "虎牙"
    "douyin" -> "抖音"
    "bilibili" -> "B站"
    "douyu" -> "斗鱼"
    else -> raw
}

internal fun formatViewers(viewers: Long): String? = when {
    viewers <= 0L -> null
    viewers >= 10_000L -> String.format(Locale.US, "%.1f万", viewers / 10_000.0)
    else -> viewers.toString()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val shape = RoundedCornerShape(if (compact) 16.dp else 10.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            },
            focusedContainerColor = Color.White.copy(alpha = 0.22f),
            pressedContainerColor = Color.White.copy(alpha = 0.30f),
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
        modifier = modifier,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = if (compact) 14.dp else 16.dp,
                vertical = if (compact) 7.dp else 9.dp,
            ),
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            maxLines = 1,
        )
    }
}
