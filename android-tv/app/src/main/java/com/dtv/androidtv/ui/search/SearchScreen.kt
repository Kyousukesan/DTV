package com.dtv.androidtv.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.dtv.androidtv.DtvTvApp
import com.dtv.androidtv.data.PlatformCatalog
import com.dtv.androidtv.data.model.LivePlatform
import com.dtv.androidtv.data.model.SearchHit
import com.dtv.androidtv.data.model.Streamer
import com.dtv.androidtv.ui.TvActionButton
import com.dtv.androidtv.ui.TvLayout
import com.dtv.androidtv.ui.TvScreenBackground
import com.dtv.androidtv.ui.TvStatusBlock
import com.dtv.androidtv.ui.components.CategoryChip
import com.dtv.androidtv.ui.components.platformBadge

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SearchScreen(
    catalog: PlatformCatalog,
    onOpenRoom: (Streamer) -> Unit,
    onBack: () -> Unit,
    viewModel: SearchViewModel = viewModel(
        factory = SearchViewModel.Factory(catalog, DtvTvApp.instance.libraryStore),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val queryFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { queryFocus.requestFocus() }
    }

    TvScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(TvLayout.ScreenPadding),
        ) {
            // Compact top bar: Title + Platform chips + Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "搜索",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    PlatformChips(
                        selected = state.platform,
                        labelOf = catalog::label,
                        onClick = viewModel::setPlatform,
                    )
                }
                TvActionButton(
                    label = "返回",
                    icon = Icons.Rounded.ArrowBack,
                    onClick = onBack,
                )
            }

            Spacer(Modifier.height(16.dp))

            // Single-row search input + inline Search button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val inputShape = RoundedCornerShape(10.dp)
                Surface(
                    onClick = { runCatching { queryFocus.requestFocus() } },
                    shape = ClickableSurfaceDefaults.shape(shape = inputShape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.01f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        focusedContainerColor = Color.White.copy(alpha = 0.16f),
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), shape = inputShape),
                        focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = inputShape),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    BasicTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.search() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(queryFocus)
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        decorationBox = { inner ->
                            Box {
                                if (state.query.isEmpty()) {
                                    Text(
                                        text = state.hint,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
                TvActionButton(
                    label = "搜索",
                    icon = Icons.Rounded.Search,
                    onClick = { viewModel.search() },
                    emphasized = true,
                )
            }

            // Recent search history row (one-click re-search without typing on TV)
            if (state.history.isNotEmpty() && state.hits.isEmpty() && !state.loading) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "最近搜索",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.62f),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        items(state.history, key = { it }) { item ->
                            CategoryChip(
                                label = item,
                                selected = false,
                                compact = true,
                                onClick = { viewModel.search(item) },
                            )
                        }
                    }
                    TvActionButton(
                        label = "清空",
                        icon = Icons.Rounded.Delete,
                        onClick = viewModel::clearHistory,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            when {
                state.loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = "正在搜索 ${catalog.label(state.platform)}…",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
                state.error != null && state.hits.isEmpty() -> {
                    TvStatusBlock(
                        title = "没有结果",
                        message = state.error,
                        actionLabel = "再试一次",
                        onAction = { viewModel.search() },
                    )
                }
                state.hits.isEmpty() -> {
                    TvStatusBlock(
                        title = "输入主播昵称或房间号",
                        message = "按遥控器确认键或点击「搜索」，也可以直接点选上方历史记录",
                    )
                }
                else -> {
                    // 3-column TV grid for scannable widescreen search results
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 24.dp, top = 2.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.hits, key = { it.id }) { hit ->
                            SearchHitCard(
                                hit = hit,
                                platform = state.platform,
                                onClick = { onOpenRoom(viewModel.toStreamer(hit)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlatformChips(
    selected: LivePlatform,
    labelOf: (LivePlatform) -> String,
    onClick: (LivePlatform) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(LivePlatform.entries) { _, platform ->
            CategoryChip(
                label = labelOf(platform),
                selected = platform == selected,
                compact = true,
                onClick = { onClick(platform) },
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SearchHitCard(
    hit: SearchHit,
    platform: LivePlatform,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val (_, accent) = platformBadge(platform)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            focusedContainerColor = Color(0xFF242B3A),
            pressedContainerColor = Color(0xFF2D3548),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape = shape),
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                if (hit.avatar.isNotBlank()) {
                    AsyncImage(
                        model = hit.avatar,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = hit.nickname.trim().firstOrNull()?.toString() ?: "播",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = hit.nickname.ifBlank { "房间 ${hit.id}" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (hit.isLive) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                } else {
                                    Color.White.copy(alpha = 0.08f)
                                },
                                shape = RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (hit.isLive) "直播中" else "未开播",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (hit.isLive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.5f),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = hit.title.ifBlank { "房间号 ${hit.id}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
