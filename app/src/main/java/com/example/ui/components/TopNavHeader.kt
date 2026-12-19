package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.BrowserUiState
import com.example.webview.AnichinWebViewHelpers

@Composable
fun TopNavHeader(
    browserState: BrowserUiState,
    isOnline: Boolean,
    isBookmarked: Boolean,
    unreadUpdatesCount: Int,
    isSearchMode: Boolean,
    onSearchModeChange: (Boolean) -> Unit,
    onSubmitSearchOrUrl: (String) -> Unit,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onRefreshOrStopClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onNotificationsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onCategoryClick: (AnichinWebViewHelpers.QuickCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var searchText by remember(isSearchMode) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchMode) {
        if (isSearchMode) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (browserState.progress / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 180),
        label = "webview_progress"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Primary interactive toolbar
            AnimatedContent(
                targetState = isSearchMode,
                transitionSpec = {
                    (fadeIn(tween(180)) togetherWith fadeOut(tween(140)))
                },
                label = "toolbar_mode"
            ) { searching ->
                if (searching) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onSearchModeChange(false) },
                            modifier = Modifier.testTag("search_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = colors.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(colors.surfaceContainerHigh)
                                .border(1.dp, colors.primary.copy(alpha = 0.55f), RoundedCornerShape(23.dp))
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicTextField(
                                value = searchText,
                                onValueChange = { searchText = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.onSurface
                                ),
                                cursorBrush = SolidColor(colors.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (searchText.isNotBlank()) {
                                            onSubmitSearchOrUrl(searchText)
                                            onSearchModeChange(false)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester)
                                    .testTag("search_url_input"),
                                decorationBox = { innerTextField ->
                                    if (searchText.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.search_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            if (searchText.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchText = "" },
                                    modifier = Modifier.testTag("search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus teks",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                if (searchText.isNotBlank()) {
                                    onSubmitSearchOrUrl(searchText)
                                }
                                onSearchModeChange(false)
                            },
                            modifier = Modifier.testTag("search_submit_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Cari",
                                tint = colors.primary
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Back button
                        IconButton(
                            onClick = onBackClick,
                            enabled = browserState.canGoBack,
                            modifier = Modifier.testTag("nav_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = if (browserState.canGoBack) colors.onSurface else colors.onSurface.copy(alpha = 0.3f),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // Center interactive URL / Title / Search pill
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(colors.surfaceContainerHigh)
                                .border(
                                    width = 1.dp,
                                    color = if (browserState.isLoading) {
                                        colors.primary.copy(alpha = 0.4f)
                                    } else {
                                        colors.outlineVariant
                                    },
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .clickable { onSearchModeChange(true) }
                                .padding(horizontal = 12.dp)
                                .testTag("url_search_pill"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (browserState.isSecure) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (browserState.isSecure) "Koneksi Aman" else "HTTP",
                                tint = if (browserState.isSecure) colors.secondary else colors.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = browserState.pageTitle
                                        .replace(" - Anichin", "", ignoreCase = true)
                                        .ifBlank { "Anichin" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (browserState.isLoading && browserState.progress in 1..99) {
                                        "Memuat ${browserState.progress}% · ${AnichinWebViewHelpers.displayHostLabel(browserState.currentUrl)}"
                                    } else {
                                        AnichinWebViewHelpers.displayHostLabel(browserState.currentUrl)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Cari anime",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Bookmark toggle
                        IconButton(
                            onClick = onBookmarkToggle,
                            modifier = Modifier.testTag("bookmark_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isBookmarked) {
                                    stringResource(R.string.action_remove_bookmark)
                                } else {
                                    stringResource(R.string.action_bookmark)
                                },
                                tint = if (isBookmarked) colors.tertiary else colors.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // Episode update notifications bell with badge
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = onNotificationsClick,
                                modifier = Modifier.testTag("updates_bell_button")
                            ) {
                                Icon(
                                    imageVector = if (unreadUpdatesCount > 0) {
                                        Icons.Rounded.NotificationsActive
                                    } else {
                                        Icons.Outlined.Notifications
                                    },
                                    contentDescription = stringResource(R.string.action_notifications),
                                    tint = if (unreadUpdatesCount > 0) colors.primary else colors.onSurface,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            if (unreadUpdatesCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 7.dp, end = 7.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (unreadUpdatesCount > 9) "9+" else unreadUpdatesCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Refresh / Stop
                        IconButton(
                            onClick = onRefreshOrStopClick,
                            modifier = Modifier.testTag("refresh_stop_button")
                        ) {
                            Icon(
                                imageVector = if (browserState.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = if (browserState.isLoading) {
                                    stringResource(R.string.action_stop)
                                } else {
                                    stringResource(R.string.action_refresh)
                                },
                                tint = colors.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // Settings menu
                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.action_settings),
                                tint = colors.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            // Quick interactive category navigation strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (browserState.canGoForward) {
                    IconButton(
                        onClick = onForwardClick,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .testTag("nav_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.action_forward),
                            tint = colors.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                AnichinWebViewHelpers.quickCategories.forEach { cat ->
                    val isSelected = cat.id == browserState.activeCategoryId && cat.url != null
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                        animationSpec = spring(),
                        label = "chip_bg"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) colors.primary.copy(alpha = 0.6f) else colors.outlineVariant,
                        animationSpec = spring(),
                        label = "chip_border"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        animationSpec = spring(),
                        label = "chip_text"
                    )

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onCategoryClick(cat) }
                            .semantics { contentDescription = cat.label }
                            .testTag("category_chip_${cat.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = textColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Offline status banner
            AnimatedVisibility(
                visible = !isOnline,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.tertiaryContainer)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = colors.onTertiaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.status_offline_cache),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onTertiaryContainer
                    )
                }
            }

            // Responsive loading progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(colors.outlineVariant.copy(alpha = 0.5f))
            ) {
                if (browserState.isLoading || browserState.progress in 1..99) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = animatedProgress.coerceAtLeast(0.06f))
                            .height(2.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(colors.primary, colors.tertiary)
                                )
                            )
                    )
                }
            }
        }
    }
}
