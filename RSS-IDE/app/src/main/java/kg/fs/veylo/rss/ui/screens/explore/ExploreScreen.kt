package kg.fs.veylo.rss.ui.screens.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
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
import kg.fs.veylo.rss.ui.theme.GlassSurface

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
            .statusBarsPadding()
    ) {
        // Glass Search Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassSurface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(28.dp),
                elevated = true
            ) {
                TextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.explore_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = onClearQuery) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.explore_clear_search)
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

            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                elevated = true
            ) {
                IconButton(onClick = onOpenManualSubscribe) {
                    Icon(
                        imageVector = Icons.Rounded.AddLink,
                        contentDescription = stringResource(R.string.action_add_manual),
                        tint = scheme.primary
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
                    .padding(end = 22.dp, bottom = 4.dp)
            )
        }

        OfflineStatusBanner(isOnline = isOnline)

        if (state.isSearching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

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
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            if (!state.hasExecutedSearch && state.query.isBlank()) {
                if (state.searchHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.explore_history_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurfaceVariant
                            )
                            TextButton(onClick = onClearAllHistory) {
                                Text(stringResource(R.string.explore_clear_history))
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
                                AssistChip(
                                    onClick = { onSubmitSearch(term) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onDeleteHistoryItem(term) }
                                        )
                                    },
                                    label = { Text(term) }
                                )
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
                        thickness = 0.6.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.45f)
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        UserAvatarWithEffect(
            avatarUrl = card?.avatarUrl,
            displayName = user.displayName,
            size = 48.dp,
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
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isFederatedGhost) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = scheme.secondaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.explore_ghost_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                    color = scheme.onSurface,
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
            FilledTonalButton(
                onClick = onManageFollowing,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(stringResource(R.string.action_following))
            }
        } else {
            Button(
                onClick = onFollow,
                enabled = !user.isSubscribing,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                if (user.isSubscribing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = scheme.onPrimary
                    )
                } else {
                    Text(stringResource(R.string.action_follow))
                }
            }
        }
    }
}
