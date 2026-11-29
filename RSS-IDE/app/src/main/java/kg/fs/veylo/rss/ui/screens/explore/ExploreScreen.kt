package kg.fs.veylo.rss.ui.screens.explore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.data.remote.mcp.McpSearchClient
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.ExploreBoardItem
import kg.fs.veylo.rss.domain.ExploreCategory
import kg.fs.veylo.rss.domain.ExploreCommentItem
import kg.fs.veylo.rss.domain.ExplorePostItem
import kg.fs.veylo.rss.domain.ExploreTopicItem
import kg.fs.veylo.rss.domain.ExploreUserResult
import kg.fs.veylo.rss.ui.TextTranslationUiState
import kg.fs.veylo.rss.ui.components.common.EmptyOrErrorState
import kg.fs.veylo.rss.ui.components.common.InlineErrorBanner
import kg.fs.veylo.rss.ui.components.common.OfflineStatusBanner
import kg.fs.veylo.rss.ui.components.common.SkeletonFeedPlaceholder
import kg.fs.veylo.rss.ui.components.common.localizedErrorMessage
import kg.fs.veylo.rss.ui.components.profile.PersonalizedDisplayName
import kg.fs.veylo.rss.ui.components.profile.ReputationAndBadgesRow
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.theme.GlassIconWell
import kg.fs.veylo.rss.ui.theme.GlassPill
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.SeusTopProgressBar
import kg.fs.veylo.rss.ui.theme.liquidGlass
import kg.fs.veylo.rss.ui.theme.seusPressScale
import kg.fs.veylo.rss.ui.theme.seusSlideUpEntrance

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: ExploreUiState,
    isOnline: Boolean,
    allowNetworkImages: Boolean,
    textTranslations: Map<String, TextTranslationUiState>,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onClearQuery: () -> Unit,
    onCategorySelected: (ExploreCategory) -> Unit,
    onRefreshExplore: () -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onOpenManualSubscribe: () -> Unit,
    onOpenPublicProfile: (String) -> Unit,
    onOpenPostDetail: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onShareUrl: (String, String) -> Unit,
    onFollowUser: (String, Boolean) -> Unit,
    onOpenFollowingTab: () -> Unit,
    onToggleTextTranslation: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (glass.enabled) Color.Transparent else scheme.background)
            .statusBarsPadding()
    ) {
        // iOS 26 Liquid Glass Floating Search Header + Glass Icon Wells
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlass(shape = RoundedCornerShape(26.dp), elevated = true)
            ) {
                TextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.explore_search_hint),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = onClearQuery) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.explore_clear_search),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(null) }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            GlassIconWell(
                onClick = onRefreshExplore,
                size = 50.dp,
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_refresh),
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            GlassIconWell(
                onClick = onOpenManualSubscribe,
                size = 50.dp,
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddLink,
                    contentDescription = stringResource(R.string.action_add_manual),
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (state.query.isNotEmpty()) {
            Text(
                text = "${state.query.trim().length} / ${McpSearchClient.MAX_QUERY_LENGTH}",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = 18.dp, bottom = 4.dp)
            )
        }

        // Category selector row (Liquid Glass pills)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExploreCategory.entries.forEach { cat ->
                val selected = state.selectedCategory == cat
                val label = when (cat) {
                    ExploreCategory.POSTS -> stringResource(R.string.explore_tab_posts)
                    ExploreCategory.USERS -> stringResource(R.string.explore_tab_users)
                    ExploreCategory.TOPICS -> stringResource(R.string.explore_tab_topics)
                    ExploreCategory.COMMUNITIES -> stringResource(R.string.explore_tab_communities)
                    ExploreCategory.COMMENTS -> stringResource(R.string.explore_tab_comments)
                }
                GlassPill(
                    selected = selected,
                    onClick = { onCategorySelected(cat) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        if (!glass.enabled) {
            HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
        }

        OfflineStatusBanner(isOnline = isOnline)

        SeusTopProgressBar(visible = state.isSearching || state.isLoadingInitialFeed)

        state.error?.let { err ->
            InlineErrorBanner(
                message = localizedErrorMessage(err),
                onRetry = { onSubmitSearch(null) }
            )
        }

        if (state.query.isBlank() && state.initialFeedError != null && state.publicFeed.isNotEmpty()) {
            InlineErrorBanner(
                message = localizedErrorMessage(state.initialFeedError),
                onRetry = onRefreshExplore
            )
        }

        state.followMessageError?.let { err ->
            val msg = if (state.ghostWarningUsername != null) {
                stringResource(R.string.explore_ghost_unsupported)
            } else {
                localizedErrorMessage(err)
            }
            InlineErrorBanner(message = msg)
        }

        PullToRefreshBox(
            isRefreshing = state.isLoadingInitialFeed && state.query.isBlank(),
            onRefresh = onRefreshExplore,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 112.dp)
            ) {
                if (state.query.isBlank()) {
                    if (state.searchHistory.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.explore_history_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurfaceVariant
                                )
                                TextButton(onClick = onClearAllHistory) {
                                    Text(
                                        text = stringResource(R.string.explore_clear_history),
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        item {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.searchHistory.forEach { term ->
                                    GlassPill(
                                        onClick = { onSubmitSearch(term) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = scheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = term,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = scheme.onSurface
                                            )
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = null,
                                                tint = scheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable { onDeleteHistoryItem(term) }
                                            )
                                        }
                                    }
                                }
                            }
                            if (!glass.enabled) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(top = 8.dp),
                                    thickness = 1.dp,
                                    color = scheme.outlineVariant
                                )
                            }
                        }
                    }

                    if (state.selectedCategory == ExploreCategory.COMMUNITIES) {
                        if (state.isLoadingInitialFeed && state.boardsCatalog.isEmpty()) {
                            item { SkeletonFeedPlaceholder() }
                        } else if (state.boardsCatalog.isEmpty()) {
                            item {
                                EmptyOrErrorState(
                                    icon = Icons.Rounded.Explore,
                                    title = stringResource(R.string.explore_boards_empty),
                                    body = stringResource(R.string.explore_empty_body),
                                    primaryActionLabel = stringResource(R.string.action_retry),
                                    onPrimaryAction = onRefreshExplore
                                )
                            }
                        } else {
                            items(
                                items = state.boardsCatalog,
                                key = { "board_${it.slug}" }
                            ) { board ->
                                ExploreBoardRow(
                                    board = board,
                                    onOpenBoard = { onOpenExternalUrl(board.webUrl) }
                                )
                                if (!glass.enabled) {
                                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                }
                            }
                        }
                    } else {
                        if (state.isLoadingInitialFeed && state.publicFeed.isEmpty()) {
                            item { SkeletonFeedPlaceholder() }
                        } else if (state.initialFeedError != null && state.publicFeed.isEmpty()) {
                            item {
                                EmptyOrErrorState(
                                    icon = Icons.Rounded.Explore,
                                    title = localizedErrorMessage(state.initialFeedError),
                                    body = stringResource(R.string.explore_feed_error_body),
                                    primaryActionLabel = stringResource(R.string.action_retry),
                                    onPrimaryAction = onRefreshExplore
                                )
                            }
                        } else if (state.publicFeed.isEmpty()) {
                            item {
                                EmptyOrErrorState(
                                    icon = Icons.Rounded.Explore,
                                    title = stringResource(R.string.explore_empty_title),
                                    body = stringResource(R.string.explore_empty_body),
                                    primaryActionLabel = stringResource(R.string.action_add_manual),
                                    onPrimaryAction = onOpenManualSubscribe
                                )
                            }
                        } else {
                            item {
                                Text(
                                    text = stringResource(R.string.explore_public_feed_header),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                                if (!glass.enabled) {
                                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                }
                            }
                            items(
                                items = state.publicFeed,
                                key = { "feed_${it.postId}" }
                            ) { post ->
                                val trKey = "explore_post_${post.postId}"
                                val sourceText = "${post.title}\n${post.summary}"
                                ExplorePostCard(
                                    post = post,
                                    allowNetworkImages = allowNetworkImages,
                                    translationState = textTranslations[trKey],
                                    isSubscribing = post.authorUsername.lowercase() in state.subscribingUsernames,
                                    onOpenPost = { onOpenPostDetail(post.postId) },
                                    onOpenAuthor = { onOpenPublicProfile(post.authorUsername) },
                                    onFollowAuthor = { onFollowUser(post.authorUsername, false) },
                                    onManageFollowing = onOpenFollowingTab,
                                    onShare = { onShareUrl(post.canonicalUrl, post.title) },
                                    onOpenExternal = { onOpenExternalUrl(post.canonicalUrl) },
                                    onToggleTranslate = { onToggleTextTranslation(trKey, sourceText) }
                                )
                                if (!glass.enabled) {
                                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                }
                            }
                        }
                    }
                } else {
                    when (state.selectedCategory) {
                        ExploreCategory.POSTS -> {
                            if (state.hasExecutedSearch && !state.isSearching && state.searchedPosts.isEmpty() && state.error == null) {
                                item { SearchNoResultsView(state.query, onOpenManualSubscribe) }
                            } else {
                                items(
                                    items = state.searchedPosts,
                                    key = { "spost_${it.postId}" }
                                ) { post ->
                                    val trKey = "explore_post_${post.postId}"
                                    val sourceText = "${post.title}\n${post.summary}"
                                    ExplorePostCard(
                                        post = post,
                                        allowNetworkImages = allowNetworkImages,
                                        translationState = textTranslations[trKey],
                                        isSubscribing = post.authorUsername.lowercase() in state.subscribingUsernames,
                                        onOpenPost = { onOpenPostDetail(post.postId) },
                                        onOpenAuthor = { onOpenPublicProfile(post.authorUsername) },
                                        onFollowAuthor = { onFollowUser(post.authorUsername, false) },
                                        onManageFollowing = onOpenFollowingTab,
                                        onShare = { onShareUrl(post.canonicalUrl, post.title) },
                                        onOpenExternal = { onOpenExternalUrl(post.canonicalUrl) },
                                        onToggleTranslate = { onToggleTextTranslation(trKey, sourceText) }
                                    )
                                    if (!glass.enabled) {
                                        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                    }
                                }
                            }
                        }
                        ExploreCategory.USERS -> {
                            if (state.hasExecutedSearch && !state.isSearching && state.results.isEmpty() && state.error == null) {
                                item { SearchNoResultsView(state.query, onOpenManualSubscribe) }
                            } else {
                                items(
                                    items = state.results,
                                    key = { "user_${it.username.lowercase()}" }
                                ) { user ->
                                    ExploreUserRow(
                                        user = user,
                                        allowNetworkImages = allowNetworkImages,
                                        onOpenProfile = { onOpenPublicProfile(user.username) },
                                        onFollow = { onFollowUser(user.username, user.isFederatedGhost) },
                                        onManageFollowing = onOpenFollowingTab
                                    )
                                    if (!glass.enabled) {
                                        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                    }
                                }
                            }
                        }
                        ExploreCategory.TOPICS -> {
                            if (state.hasExecutedSearch && !state.isSearching && state.searchedTopics.isEmpty() && state.error == null) {
                                item { SearchNoResultsView(state.query, onOpenManualSubscribe) }
                            } else {
                                items(
                                    items = state.searchedTopics,
                                    key = { "topic_${it.slug}" }
                                ) { topic ->
                                    ExploreTopicRow(
                                        topic = topic,
                                        onOpenTopic = { onOpenExternalUrl(topic.webUrl) }
                                    )
                                    if (!glass.enabled) {
                                        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                    }
                                }
                            }
                        }
                        ExploreCategory.COMMUNITIES -> {
                            if (state.hasExecutedSearch && !state.isSearching && state.searchedBoards.isEmpty() && state.error == null) {
                                item { SearchNoResultsView(state.query, onOpenManualSubscribe) }
                            } else {
                                items(
                                    items = state.searchedBoards,
                                    key = { "sboard_${it.slug}" }
                                ) { board ->
                                    ExploreBoardRow(
                                        board = board,
                                        onOpenBoard = { onOpenExternalUrl(board.webUrl) }
                                    )
                                    if (!glass.enabled) {
                                        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                    }
                                }
                            }
                        }
                        ExploreCategory.COMMENTS -> {
                            if (state.hasExecutedSearch && !state.isSearching && state.searchedComments.isEmpty() && state.error == null) {
                                item { SearchNoResultsView(state.query, onOpenManualSubscribe) }
                            } else {
                                items(
                                    items = state.searchedComments,
                                    key = { "comment_${it.commentId}" }
                                ) { comment ->
                                    val trKey = "explore_comment_${comment.commentId}"
                                    ExploreCommentRow(
                                        comment = comment,
                                        translationState = textTranslations[trKey],
                                        onOpenPost = { onOpenPostDetail(comment.postId) },
                                        onOpenAuthor = { comment.authorUsername?.let(onOpenPublicProfile) },
                                        onToggleTranslate = { onToggleTextTranslation(trKey, comment.excerpt) }
                                    )
                                    if (!glass.enabled) {
                                        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchNoResultsView(
    query: String,
    onOpenManualSubscribe: () -> Unit
) {
    EmptyOrErrorState(
        icon = Icons.Rounded.Search,
        title = stringResource(R.string.explore_no_results, query.trim()),
        body = stringResource(R.string.manual_sub_helper),
        primaryActionLabel = stringResource(R.string.action_add_manual),
        onPrimaryAction = onOpenManualSubscribe
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplorePostCard(
    post: ExplorePostItem,
    allowNetworkImages: Boolean,
    translationState: TextTranslationUiState?,
    isSubscribing: Boolean,
    onOpenPost: () -> Unit,
    onOpenAuthor: () -> Unit,
    onFollowAuthor: () -> Unit,
    onManageFollowing: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleTranslate: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val timeLabel = when (post.dateValidity) {
        DateValidity.EXACT -> DateTimeUtils.formatCompactLocal(post.publishedAtMillis)
        DateValidity.APPROXIMATE -> "~" + DateTimeUtils.formatCompactLocal(post.publishedAtMillis)
        DateValidity.UNAVAILABLE -> stringResource(R.string.feed_date_unavailable)
    }

    val showingTranslated = translationState?.showTranslated == true && !translationState.translatedText.isNullOrBlank()
    val translatedLines = remember(translationState?.translatedText) {
        val raw = translationState?.translatedText.orEmpty()
        val firstBreak = raw.indexOf('\n')
        if (firstBreak > 0) {
            raw.substring(0, firstBreak).trim() to raw.substring(firstBreak + 1).trim()
        } else {
            raw.trim() to ""
        }
    }
    val activeTitle = if (showingTranslated) translatedLines.first.ifBlank { post.title } else post.title
    val activeSummary = if (showingTranslated) translatedLines.second.ifBlank { post.summary } else post.summary

    val glass = LocalGlassConfig.current
    val postCardModifier = if (glass.enabled) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .seusSlideUpEntrance(key = post.postId)
            .seusPressScale(interaction, pressedScale = 0.988f)
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpenPost
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .seusSlideUpEntrance(key = post.postId)
            .seusPressScale(interaction, pressedScale = 0.992f)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpenPost
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }

    Column(
        modifier = postCardModifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatarWithEffect(
                avatarUrl = post.authorAvatarUrl,
                displayName = post.authorDisplayName,
                size = 38.dp,
                allowNetworkImages = allowNetworkImages,
                modifier = Modifier.clickable(onClick = onOpenAuthor)
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenAuthor)
            ) {
                PersonalizedDisplayName(
                    displayName = post.authorDisplayName,
                    namePerk = post.authorNamePerk,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "@${post.authorUsername} · $timeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (post.authorUsername.isNotBlank() && post.authorUsername != "s.eus") {
                Spacer(Modifier.width(8.dp))
                if (post.isLocallyFollowingAuthor) {
                    Surface(
                        onClick = onManageFollowing,
                        shape = RoundedCornerShape(8.dp),
                        color = scheme.surfaceContainer,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.action_following),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurface
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onFollowAuthor,
                        enabled = !isSubscribing,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        if (isSubscribing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = scheme.onPrimary
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.action_follow),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = activeTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface
        )

        if (showingTranslated) {
            Text(
                text = stringResource(R.string.publication_translated_badge),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }

        if (activeSummary.isNotBlank()) {
            Text(
                text = activeSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface.copy(alpha = 0.85f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!post.imageUrl.isNullOrBlank() && allowNetworkImages) {
            AsyncImage(
                model = post.imageUrl,
                contentDescription = post.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(scheme.surfaceContainer)
            )
        }

        if (post.boardName != null || post.topics.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                post.boardName?.let { board ->
                    Box(
                        modifier = Modifier
                            .liquidGlass(shape = RoundedCornerShape(999.dp), elevated = true)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = board,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface
                        )
                    }
                }
                post.topics.take(3).forEach { topic ->
                    Box(
                        modifier = Modifier
                            .liquidGlass(shape = RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "#$topic",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniCounter(Icons.Rounded.FavoriteBorder, post.likeCount)
                MiniCounter(Icons.Rounded.ChatBubbleOutline, post.commentCount)
                if (post.views > 0) {
                    MiniCounter(Icons.Rounded.Visibility, post.views)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = translationState?.isTranslating != true, onClick = onToggleTranslate)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (translationState?.isTranslating == true) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = if (showingTranslated) scheme.onSurface else scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (showingTranslated) {
                        stringResource(R.string.publication_show_original)
                    } else {
                        stringResource(R.string.publication_translate)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (showingTranslated) scheme.onSurface else scheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.action_share),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onOpenExternal, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.action_open_original),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniCounter(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ExploreBoardRow(
    board: ExploreBoardItem,
    onOpenBoard: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    val rowMod = if (glass.enabled) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .liquidGlass(shape = RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenBoard)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenBoard)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }
    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlass(shape = RoundedCornerShape(14.dp), elevated = true),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = board.icon?.takeIf { it.isNotBlank() } ?: "#",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = board.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (board.postCount > 0) {
                    Text(
                        text = stringResource(R.string.explore_board_posts_count, board.postCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
            if (!board.description.isNullOrBlank()) {
                Text(
                    text = board.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ExploreTopicRow(
    topic: ExploreTopicItem,
    onOpenTopic: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    val topicMod = if (glass.enabled) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .liquidGlass(shape = RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenTopic)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTopic)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }
    Row(
        modifier = topicMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidGlass(shape = RoundedCornerShape(14.dp), elevated = true),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tag,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = topic.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface
            )
            if (!topic.description.isNullOrBlank()) {
                Text(
                    text = topic.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ExploreCommentRow(
    comment: ExploreCommentItem,
    translationState: TextTranslationUiState?,
    onOpenPost: () -> Unit,
    onOpenAuthor: () -> Unit,
    onToggleTranslate: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    val showingTranslated = translationState?.showTranslated == true && !translationState.translatedText.isNullOrBlank()
    val bodyText = if (showingTranslated) translationState!!.translatedText!! else comment.excerpt

    val commentMod = if (glass.enabled) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .liquidGlass(shape = RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenPost)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPost)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }

    Column(
        modifier = commentMod,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.clickable(enabled = !comment.authorUsername.isNullOrBlank(), onClick = onOpenAuthor)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = comment.authorUsername?.let { "@$it" } ?: stringResource(R.string.explore_comment_author_fallback),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = translationState?.isTranslating != true, onClick = onToggleTranslate)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (showingTranslated) {
                        stringResource(R.string.publication_show_original)
                    } else {
                        stringResource(R.string.publication_translate)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = bodyText,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.feed_open_detail),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary
        )
    }
}

@Composable
private fun ExploreUserRow(
    user: ExploreUserResult,
    allowNetworkImages: Boolean,
    onOpenProfile: () -> Unit,
    onFollow: () -> Unit,
    onManageFollowing: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    val card = user.enrichedProfile
    val rowInteraction = remember { MutableInteractionSource() }

    val userRowModifier = if (glass.enabled) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .seusSlideUpEntrance(key = user.username)
            .seusPressScale(rowInteraction, pressedScale = 0.988f)
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = rowInteraction,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpenProfile
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .seusSlideUpEntrance(key = user.username)
            .seusPressScale(rowInteraction, pressedScale = 0.992f)
            .clickable(
                interactionSource = rowInteraction,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpenProfile
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }

    Row(
        modifier = userRowModifier,
        verticalAlignment = Alignment.Top
    ) {
        UserAvatarWithEffect(
            avatarUrl = card?.avatarUrl,
            displayName = user.displayName,
            size = 44.dp,
            avatarEffect = card?.avatarEffect,
            allowNetworkImages = allowNetworkImages
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PersonalizedDisplayName(
                    displayName = user.displayName,
                    namePerk = card?.namePerk,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isFederatedGhost) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = scheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, scheme.outlineVariant)
                    ) {
                        Text(
                            text = stringResource(R.string.explore_ghost_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Text(
                text = "@${user.username}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )

            if (!card?.bio.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = card!!.bio!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (card != null) {
                Spacer(Modifier.height(6.dp))
                ReputationAndBadgesRow(
                    growthLevel = card.growthLevel,
                    growthName = card.growthName,
                    growthBadgePngUrl = card.growthBadgePngUrl,
                    staff = card.staff,
                    badges = card.badges.take(2),
                    allowNetworkImages = allowNetworkImages
                )
            }
        }

        Spacer(Modifier.width(10.dp))
        if (user.isLocallyFollowing) {
            Surface(
                onClick = onManageFollowing,
                shape = RoundedCornerShape(8.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.height(34.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_following),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurface
                    )
                }
            }
        } else {
            Button(
                onClick = onFollow,
                enabled = !user.isSubscribing,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                if (user.isSubscribing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = scheme.onPrimary
                    )
                } else {
                    Text(
                        text = stringResource(R.string.action_follow),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
