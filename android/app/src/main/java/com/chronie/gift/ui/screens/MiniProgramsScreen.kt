package com.chronie.gift.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.chronie.gift.R
import com.chronie.gift.data.MiniProgramApi
import com.chronie.gift.data.MiniProgramManifest
import com.chronie.gift.data.MiniProgramOfflineCache
import com.chronie.gift.data.MiniProgramStore
import com.chronie.gift.data.ServerConfig
import com.chronie.gift.ui.LocalShellIsWide
import com.chronie.gift.ui.LocalShowFloatingNavBar
import com.chronie.gift.ui.permissions.rememberLocalNetworkPermissionRequester
import com.chronie.gift.ui.theme.GiftIcons
import com.chronie.gift.ui.theme.GlassActionButton
import com.chronie.gift.ui.theme.GlassSurfaceCard
import com.chronie.gift.ui.theme.PageBackdrop
import com.chronie.gift.ui.theme.floatingNavBarScrollBottomPadding
import com.chronie.gift.ui.theme.isDarkGlassTheme
import com.chronie.gift.ui.theme.rememberPageBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Mini-program center: title, search, recently opened, and starred entries.
 *
 * The catalog is fetched from the configurable event server, which also hosts
 * the static web front-ends. Local recent/star state is refreshed whenever the
 * user returns from a mini-program runner ([stateVersion]).
 */
@Composable
fun MiniProgramsScreen(
    stateVersion: Int = 0,
    onOpen: (MiniProgramManifest) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val screenBackdrop = rememberPageBackdrop()
    val isWideShell = LocalShellIsWide.current
    val hideInnerTopBar = isWideShell && LocalShowFloatingNavBar.current
    val store = remember { MiniProgramStore(context) }
    val baseUrl = remember { ServerConfig.getApiBaseUrl(context) }

    var manifests by remember { mutableStateOf<List<MiniProgramManifest>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val queryState = rememberTextFieldState()
    var starredOnly by remember { mutableStateOf(false) }
    var refreshToken by remember { mutableIntStateOf(0) }

    val lnpRequester = rememberLocalNetworkPermissionRequester(
        onDenied = {
            isLoading = false
            errorMessage = context.getString(R.string.lan_permission_denied)
        }
    )

    fun loadCatalog() {
        lnpRequester.ensure {
            scope.launch {
                isLoading = true
                errorMessage = null
                try {
                    manifests = withContext(Dispatchers.IO) {
                        MiniProgramApi.fetchMiniPrograms(context, ServerConfig.getApiBaseUrl(context))
                    }
                } catch (e: Exception) {
                    errorMessage = context.getString(R.string.mini_programs_error)
                } finally {
                    isLoading = false
                }
            }
        }
    }

    LaunchedEffect(refreshToken) {
        loadCatalog()
    }

    // Recompute persisted local state every time the runner screen is popped.
    val recentIds = remember(stateVersion, refreshToken) { store.recentIds() }
    val starredIds = remember(stateVersion, refreshToken) { store.starredIds() }

    val byId = remember(manifests) { manifests.associateBy { it.id } }
    val recentItems = remember(recentIds, byId) {
        recentIds.mapNotNull { byId[it] }
    }
    val searchText = queryState.text.toString().trim()
    val visibleItems = remember(manifests, starredIds, searchText, starredOnly) {
        manifests.filter { item ->
            val matchesQuery = searchText.isEmpty() ||
                item.name.contains(searchText, ignoreCase = true) ||
                item.description.contains(searchText, ignoreCase = true) ||
                item.category.orEmpty().contains(searchText, ignoreCase = true)
            val matchesStar = !starredOnly || item.id in starredIds
            matchesQuery && matchesStar
        }
    }

    Scaffold(
        topBar = {
            if (!hideInnerTopBar) {
                GlassTopAppBar(
                    style = GlassDefaults.style(isDarkGlassTheme()),
                    title = stringResource(R.string.mini_programs_title),
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = screenBackdrop,
                    defaultWindowInsetsPadding = !isWideShell,
                )
            }
        },
        contentWindowInsets = if (hideInnerTopBar) {
            WindowInsets(0)
        } else {
            WindowInsets.statusBars.union(WindowInsets.displayCutout)
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            PageBackdrop(screenBackdrop)

            PullToRefresh(
                isRefreshing = isLoading,
                onRefresh = { refreshToken++ },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp)
                        // GlassTopAppBar with progressiveBlur paints a 10.dp overhang
                        // below the bar; keep at least 12.dp clearance.
                        .padding(top = 12.dp),
                ) {
                    GlassTextField(
                        state = queryState,
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.mini_programs_search_hint),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )

                    Spacer(Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(
                            bottom = floatingNavBarScrollBottomPadding(isWideShell) + 16.dp,
                        ),
                    ) {
                        if (searchText.isEmpty() && recentItems.isNotEmpty()) {
                            item(key = "recent") {
                                SectionHeader(
                                    title = stringResource(R.string.mini_programs_recent),
                                    actionText = stringResource(R.string.mini_programs_clear_recent),
                                    onAction = {
                                        store.clearRecent()
                                        refreshToken++
                                    },
                                )
                            }
                            item(key = "recent_row") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                ) {
                                    items(recentItems, key = { "recent_${it.id}" }) { item ->
                                        MiniProgramCard(
                                            manifest = item,
                                            backdrop = screenBackdrop,
                                            compact = true,
                                            starred = item.id in starredIds,
                                            baseUrl = baseUrl,
                                            onOpen = { onOpen(item) },
                                            onToggleStar = {
                                                store.toggleStar(item.id)
                                                refreshToken++
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "filters") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    text = stringResource(R.string.mini_programs_filter_all),
                                    selected = !starredOnly,
                                    backdrop = screenBackdrop,
                                    onClick = { starredOnly = false },
                                )
                                FilterChip(
                                    text = stringResource(R.string.mini_programs_filter_starred),
                                    selected = starredOnly,
                                    backdrop = screenBackdrop,
                                    onClick = { starredOnly = true },
                                )
                            }
                        }

                        if (errorMessage != null) {
                            item(key = "error") {
                                GlassSurfaceCard(backdrop = screenBackdrop, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = errorMessage ?: "",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    GlassActionButton(
                                        onClick = { refreshToken++ },
                                        backdrop = screenBackdrop,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(stringResource(R.string.mini_programs_retry))
                                    }
                                }
                            }
                        } else if (visibleItems.isEmpty() && !isLoading) {
                            item(key = "empty") {
                                val emptyText = when {
                                    searchText.isNotEmpty() -> stringResource(R.string.mini_programs_search_empty)
                                    starredOnly -> stringResource(R.string.mini_programs_star_empty)
                                    else -> stringResource(R.string.mini_programs_empty)
                                }
                                GlassSurfaceCard(backdrop = screenBackdrop, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = emptyText,
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                                    )
                                }
                            }
                        } else {
                            item(key = "all_header") {
                                SectionHeader(
                                    title = stringResource(
                                        if (starredOnly) R.string.mini_programs_starred
                                        else R.string.mini_programs_all,
                                    ),
                                )
                            }
                            items(visibleItems, key = { "app_${it.id}" }) { item ->
                                MiniProgramCard(
                                    manifest = item,
                                    backdrop = screenBackdrop,
                                    compact = false,
                                    starred = item.id in starredIds,
                                    baseUrl = baseUrl,
                                    onOpen = { onOpen(item) },
                                    onToggleStar = {
                                        val nowStarred = store.toggleStar(item.id)
                                        Toast.makeText(
                                            context,
                                            context.getString(
                                                if (nowStarred) R.string.mini_programs_star
                                                else R.string.mini_programs_unstar,
                                            ),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        refreshToken++
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            modifier = Modifier.weight(1f),
        )
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier.clickable(role = Role.Button, onClick = onAction),
            )
        }
    }
}

@Composable
private fun FilterChip(
    text: String,
    selected: Boolean,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    onClick: () -> Unit,
) {
    GlassActionButton(
        onClick = onClick,
        backdrop = backdrop,
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MiniProgramCard(
    manifest: MiniProgramManifest,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    compact: Boolean,
    starred: Boolean,
    baseUrl: String,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
) {
    val cardModifier = if (compact) Modifier.width(164.dp) else Modifier.fillMaxWidth()
    GlassSurfaceCard(
        backdrop = backdrop,
        modifier = cardModifier,
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(12.dp),
        onClick = onOpen,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniProgramIcon(manifest, baseUrl)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = manifest.name,
                    style = MiuixTheme.textStyles.body1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                if (!compact && manifest.description.isNotBlank()) {
                    Text(
                        text = manifest.description,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    )
                }
                if (!compact && manifest.version.isNotBlank()) {
                    Text(
                        text = "v${manifest.version}",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleStar),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (starred) GiftIcons.StarFilled else GiftIcons.Star,
                    contentDescription = stringResource(
                        if (starred) R.string.mini_programs_unstar else R.string.mini_programs_star,
                    ),
                    tint = if (starred) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurfaceContainerVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniProgramIcon(manifest: MiniProgramManifest, baseUrl: String) {
    val context = LocalContext.current
    val iconUrl = remember(manifest, baseUrl) { manifest.iconUrl(baseUrl) }
    val iconPath = remember(manifest) { manifest.icon?.trimStart('/')?.takeIf { it.isNotBlank() } }
    var cachedBytes by remember(manifest, baseUrl) { mutableStateOf<ByteArray?>(null) }
    var loadFailed by remember(iconUrl) { mutableStateOf(false) }

    // Cache the icon while online so the catalog still renders icons offline.
    LaunchedEffect(iconUrl, iconPath) {
        if (iconUrl == null || iconPath == null) return@LaunchedEffect
        cachedBytes = withContext(Dispatchers.IO) {
            MiniProgramOfflineCache.fetchAndCache(
                context.applicationContext, iconUrl, baseUrl, manifest.id, iconPath,
            ) ?: MiniProgramOfflineCache.readFile(
                context.applicationContext, baseUrl, manifest.id, iconPath,
            )
        }
    }

    val model = cachedBytes ?: iconUrl
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MiuixTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (model != null && !loadFailed) {
            AsyncImage(
                model = model,
                contentDescription = manifest.name,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = manifest.name.take(1).ifBlank { "M" },
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.primary,
            )
        }
    }
}
