package com.dtv.androidtv.ui.browse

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.dtv.androidtv.DtvTvApp
import com.dtv.androidtv.data.PlatformCatalog
import com.dtv.androidtv.data.model.Category
import com.dtv.androidtv.data.model.CategoryGroup
import com.dtv.androidtv.data.model.Streamer
import com.dtv.androidtv.ui.TvActionButton
import com.dtv.androidtv.ui.TvLayout
import com.dtv.androidtv.ui.TvScreenBackground
import com.dtv.androidtv.ui.TvStatusBlock
import com.dtv.androidtv.ui.components.CategoryChip
import com.dtv.androidtv.ui.components.RoomCard
import com.dtv.androidtv.ui.components.RoomRow
import com.dtv.androidtv.ui.components.TvNavRail

/**
 * TV home browse with an expandable left Navigation Rail and full-height
 * scrollable content pane (我的 / 斗鱼 / 虎牙 / 抖音 / B站).
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrowseScreen(
    catalog: PlatformCatalog,
    onOpenRoom: (Streamer) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: BrowseViewModel = viewModel(
        factory = BrowseViewModel.Factory(catalog, DtvTvApp.instance.libraryStore),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.reloadLibraryRows()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Prefetch next page when DPAD focus nears the end of the platform grid.
    LaunchedEffect(state.activeTab, state.focusLive, state.rooms.size, state.hasMore) {
        if (
            state.activeTab is BrowseTab.Platform &&
            state.hasMore &&
            state.rooms.isNotEmpty() &&
            state.focusLive >= state.rooms.size - GRID_COLUMNS
        ) {
            viewModel.loadMore()
        }
    }

    TvScreenBackground {
        Row(modifier = Modifier.fillMaxSize()) {
            TvNavRail(
                activeTab = state.activeTab,
                liveFollowCount = state.liveFollows.size,
                labelOf = catalog::label,
                onSelectTab = viewModel::selectTab,
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                when (state.activeTab) {
                    is BrowseTab.MyLibrary -> {
                        MyLibraryPane(
                            state = state,
                            onRefresh = viewModel::refreshLibraryMeta,
                            onFocusFollows = viewModel::setFocusFollows,
                            onFocusRecent = viewModel::setFocusRecent,
                            onOpenRoom = { room ->
                                viewModel.openRoom(room)
                                onOpenRoom(room)
                            },
                        )
                    }
                    is BrowseTab.Platform -> {
                        PlatformBrowsePane(
                            state = state,
                            platformLabel = catalog.label(state.platform),
                            onRefresh = viewModel::refresh,
                            onFocusGroup = viewModel::setFocusGroup,
                            onFocusCategory = viewModel::setFocusCategory,
                            onFocusLive = viewModel::setFocusLive,
                            onSelectGroup = { group, idx -> viewModel.selectGroup(group, idx) },
                            onSelectCategory = { cat, idx -> viewModel.selectCategory(cat, idx) },
                            onOpenRoom = { room ->
                                viewModel.openRoom(room)
                                onOpenRoom(room)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Desktop StreamerGrid density target for 1080p TV. */
private const val GRID_COLUMNS = 4

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MyLibraryPane(
    state: BrowseUiState,
    onRefresh: () -> Unit,
    onFocusFollows: (Int) -> Unit,
    onFocusRecent: (Int) -> Unit,
    onOpenRoom: (Streamer) -> Unit,
) {
    if (state.follows.isEmpty() && state.recent.isEmpty()) {
        TvStatusBlock(
            title = "还没有关注或观看记录",
            message = "从左侧选择任意平台进入直播间，观看记录和关注主播都会汇总在这里",
            modifier = Modifier.padding(TvLayout.ContentPadding),
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = TvLayout.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(TvLayout.RowSpacing),
    ) {
        item(key = "my-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "我的",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "关注 ${state.follows.size}（${state.liveFollows.size} 开播）· 最近 ${state.recent.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                TvActionButton(
                    label = if (state.refreshingLibrary) "刷新中…" else "刷新开播状态",
                    onClick = onRefresh,
                )
            }
        }

        if (state.liveFollows.isNotEmpty()) {
            item(key = "live-follows") {
                RoomRow(
                    title = "正在直播",
                    rooms = state.liveFollows,
                    focusedIndex = state.focusFollows,
                    onFocusedIndex = onFocusFollows,
                    onOpenRoom = onOpenRoom,
                    cardWidth = 236.dp,
                )
            }
        }

        if (state.recent.isNotEmpty()) {
            item(key = "recent-rooms") {
                RoomRow(
                    title = "最近观看",
                    rooms = state.recent,
                    focusedIndex = state.focusRecent,
                    onFocusedIndex = onFocusRecent,
                    onOpenRoom = onOpenRoom,
                    cardWidth = 220.dp,
                )
            }
        }

        if (state.offlineFollows.isNotEmpty()) {
            item(key = "offline-follows") {
                RoomRow(
                    title = "未开播关注",
                    rooms = state.offlineFollows,
                    focusedIndex = 0,
                    onFocusedIndex = {},
                    onOpenRoom = onOpenRoom,
                    cardWidth = 204.dp,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlatformBrowsePane(
    state: BrowseUiState,
    platformLabel: String,
    onRefresh: () -> Unit,
    onFocusGroup: (Int) -> Unit,
    onFocusCategory: (Int) -> Unit,
    onFocusLive: (Int) -> Unit,
    onSelectGroup: (CategoryGroup, Int) -> Unit,
    onSelectCategory: (Category, Int) -> Unit,
    onOpenRoom: (Streamer) -> Unit,
) {
    when {
        state.loading && state.groups.isEmpty() && state.rooms.isEmpty() -> {
            TvStatusBlock(
                title = "正在加载 $platformLabel 直播分区…",
                modifier = Modifier.padding(TvLayout.ContentPadding),
            )
            return
        }
        state.error != null && state.groups.isEmpty() && state.rooms.isEmpty() -> {
            TvStatusBlock(
                title = "加载失败",
                message = state.error,
                actionLabel = "重试",
                onAction = onRefresh,
                modifier = Modifier.padding(TvLayout.ContentPadding),
            )
            return
        }
    }

    val gridState = rememberLazyGridState()
    LaunchedEffect(state.platform, state.selectedCategoryId) {
        gridState.scrollToItem(0)
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = TvLayout.ContentPadding,
        horizontalArrangement = Arrangement.spacedBy(TvLayout.CardSpacing),
        verticalArrangement = Arrangement.spacedBy(TvLayout.CardSpacing),
    ) {
        // Scrollable top header + compact 2-row category bar (scrolls away when browsing grid)
        item(key = "platform-header", span = { GridItemSpan(maxLineSpan) }) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = platformLabel,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        val crumb = buildString {
                            if (state.selectedGroupName.isNotBlank()) append(state.selectedGroupName)
                            if (state.selectedCategoryName.isNotBlank()) {
                                if (isNotEmpty()) append(" / ")
                                append(state.selectedCategoryName)
                            }
                        }
                        if (crumb.isNotBlank()) {
                            Text(
                                text = crumb,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }
                    }
                    TvActionButton(label = "刷新", onClick = onRefresh)
                }

                if (state.groups.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    CategoryBar(
                        groups = state.groups,
                        selectedGroupId = state.selectedGroupId,
                        categories = state.categories,
                        selectedCategoryId = state.selectedCategoryId,
                        onFocusGroup = onFocusGroup,
                        onFocusCategory = onFocusCategory,
                        onSelectGroup = onSelectGroup,
                        onSelectCategory = onSelectCategory,
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        when {
            state.loading && state.rooms.isEmpty() -> {
                item(key = "loading-rooms", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "正在加载直播列表…",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        )
                    }
                }
            }
            state.rooms.isEmpty() -> {
                item(key = "empty-rooms", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.error ?: "这个分区暂时没有主播在播",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        )
                    }
                }
            }
            else -> {
                itemsIndexed(
                    items = state.rooms,
                    key = { _, room -> "${room.platform}:${room.id}" },
                ) { index, room ->
                    RoomCard(
                        room = room,
                        onClick = { onOpenRoom(room) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focus ->
                                if (focus.isFocused) onFocusLive(index)
                            },
                    )
                }
                if (state.loadingMore) {
                    item(key = "loading-more", span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "正在加载更多直播间…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact two-row category bar (cate1 tabs + cate2 pills) without redundant section headers.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CategoryBar(
    groups: List<CategoryGroup>,
    selectedGroupId: String,
    categories: List<Category>,
    selectedCategoryId: String,
    onFocusGroup: (Int) -> Unit,
    onFocusCategory: (Int) -> Unit,
    onSelectGroup: (CategoryGroup, Int) -> Unit,
    onSelectCategory: (Category, Int) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            modifier = Modifier.focusRestorer(),
        ) {
            itemsIndexed(groups, key = { _, g -> g.id }) { index, group ->
                CategoryChip(
                    label = group.name,
                    selected = group.id == selectedGroupId,
                    onClick = {
                        onFocusGroup(index)
                        onSelectGroup(group, index)
                    },
                    modifier = Modifier.onFocusChanged { focus ->
                        if (focus.isFocused) onFocusGroup(index)
                    },
                )
            }
        }

        if (categories.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                modifier = Modifier.focusRestorer(),
            ) {
                itemsIndexed(categories, key = { _, c -> c.id }) { index, category ->
                    CategoryChip(
                        label = category.name,
                        selected = category.id == selectedCategoryId,
                        compact = true,
                        onClick = {
                            onFocusCategory(index)
                            onSelectCategory(category, index)
                        },
                        modifier = Modifier.onFocusChanged { focus ->
                            if (focus.isFocused) onFocusCategory(index)
                        },
                    )
                }
            }
        }
    }
}
