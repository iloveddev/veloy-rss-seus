package kg.fs.veylo.rss.ui.screens.explore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.data.remote.mcp.McpSearchClient
import kg.fs.veylo.rss.domain.ExploreUserResult
import kg.fs.veylo.rss.ui.components.common.EmptyOrErrorState
import kg.fs.veylo.rss.ui.components.common.InlineErrorBanner
import kg.fs.veylo.rss.ui.components.common.OfflineStatusBanner
import kg.fs.veylo.rss.ui.components.common.localizedErrorMessage
import kg.fs.veylo.rss.ui.components.profile.PersonalizedDisplayName
import kg.fs.veylo.rss.ui.components.profile.ReputationAndBadgesRow
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.theme.SeusTopProgressBar
import kg.fs.veylo.rss.ui.theme.seusPressScale
import kg.fs.veylo.rss.ui.theme.seusSlideUpEntrance

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    state: ExploreUiState,
    isOnline: Boolean,
    allowNetworkImages: Boolean,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onClearQuery: () -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onOpenManualSubscribe: () -> Unit,
    onOpenPublicProfile: (String) -> Unit,
    onFollowUser: (String, Boolean) -> Unit,
    onOpenFollowingTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
    ) {
        // Minimalist bordered Search Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(1.dp, scheme.outlineVariant)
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

            Surface(
                onClick = onOpenManualSubscribe,
                shape = RoundedCornerShape(8.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AddLink,
                        contentDescription = stringResource(R.string.action_add_manual),
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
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

        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)

        OfflineStatusBanner(isOnline = isOnline)

        SeusTopProgressBar(visible = state.isSearching)

        state.error?.let { err ->
            InlineErrorBanner(
                message = localizedErrorMessage(err),
                onRetry = { onSubmitSearch(null) }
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

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            if (!state.hasExecutedSearch && state.query.isBlank()) {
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
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.searchHistory.forEach { term ->
                                Surface(
                                    onClick = { onSubmitSearch(term) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = scheme.surfaceContainer,
                                    border = BorderStroke(1.dp, scheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                    }
                }

                item {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.Explore,
                        title = stringResource(R.string.explore_empty_title),
                        body = stringResource(R.string.explore_empty_body),
                        primaryActionLabel = stringResource(R.string.action_add_manual),
                        onPrimaryAction = onOpenManualSubscribe
                    )
                }
            } else if (state.hasExecutedSearch && !state.isSearching && state.results.isEmpty() && state.error == null) {
                item {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.explore_no_results, state.query.trim()),
                        body = stringResource(R.string.manual_sub_helper),
                        primaryActionLabel = stringResource(R.string.action_add_manual),
                        onPrimaryAction = onOpenManualSubscribe
                    )
                }
            } else {
                items(
                    items = state.results,
                    key = { it.username.lowercase() }
                ) { user ->
                    ExploreUserRow(
                        user = user,
                        allowNetworkImages = allowNetworkImages,
                        onOpenProfile = { onOpenPublicProfile(user.username) },
                        onFollow = { onFollowUser(user.username, user.isFederatedGhost) },
                        onManageFollowing = onOpenFollowingTab
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = scheme.outlineVariant
                    )
                }
            }
        }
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
    val card = user.enrichedProfile
    val rowInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .seusSlideUpEntrance(key = user.username)
            .seusPressScale(rowInteraction, pressedScale = 0.992f)
            .clickable(
                interactionSource = rowInteraction,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpenProfile
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
