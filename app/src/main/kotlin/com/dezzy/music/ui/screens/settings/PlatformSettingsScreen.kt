/**
 * Dezzy Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.dezzy.music.ui.screens.settings

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.dezzy.music.LocalPlayerAwareWindowInsets
import com.dezzy.music.R
import com.dezzy.music.platforms.ExternalAccountState
import com.dezzy.music.platforms.ExternalPlatform
import com.dezzy.music.platforms.ExternalPlatformViewModel
import com.dezzy.music.platforms.PlatformImportPickerState
import com.dezzy.music.ui.component.IconButton
import com.dezzy.music.ui.component.PreferenceEntry
import com.dezzy.music.ui.component.PreferenceGroupTitle
import com.dezzy.music.ui.component.SwitchPreference
import com.dezzy.music.ui.component.glass.DezzyButton as Button
import com.dezzy.music.ui.component.glass.DezzyFilterChip as FilterChip
import com.dezzy.music.ui.component.glass.DezzyOutlinedButton as OutlinedButton
import com.dezzy.music.ui.component.glass.DezzyTextButton as TextButton
import com.dezzy.music.ui.theme.isCustomStyledTheme
import com.dezzy.music.ui.utils.backToMain

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformSettingsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    platform: ExternalPlatform,
    viewModel: ExternalPlatformViewModel = hiltViewModel(),
) {
    val accounts by viewModel.accounts.collectAsState()
    val syncingPlatform by viewModel.syncingPlatform.collectAsState()
    val syncProgress by viewModel.syncProgress.collectAsState()
    val pickerState by viewModel.pickerState.collectAsState()

    val state = accounts[platform] ?: ExternalAccountState(platform = platform)
    val isSyncing = syncingPlatform == platform

    // Selector interactivo de playlists + bifurcación de Me gusta (idéntico a SpotifyPreloadScreen)
    if (pickerState !is PlatformImportPickerState.Closed) {
        PlatformImportPickerDialog(
            platform = platform,
            state = pickerState,
            likedAsPlaylistOnly = state.likedAsPlaylistOnly,
            onToggleLikedAsPlaylistOnly = { viewModel.setLikedAsPlaylistOnly(platform, it) },
            onToggleLiked = { viewModel.togglePickerLiked(it) },
            onTogglePlaylist = { viewModel.togglePickerPlaylist(it) },
            onSelectAll = { viewModel.selectAllPicker(it) },
            onConfirmImport = { viewModel.startSelectedImport(platform, state.likedAsPlaylistOnly) },
            onDismiss = { viewModel.closePicker() },
        )
    }

    Column(
        modifier = Modifier
            .windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                ),
            )
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
            ),
        )

        PreferenceGroupTitle(title = stringResource(R.string.account))

        PreferenceEntry(
            title = {
                Text(
                    text = if (state.connected) {
                        state.username.ifBlank { platform.displayName }
                    } else {
                        "No has iniciado sesión"
                    },
                    modifier = Modifier.alpha(if (state.connected) 1f else 0.55f),
                )
            },
            description = if (state.connected) {
                "Sesión cifrada localmente (Keystore)"
            } else {
                platform.description
            },
            icon = { Icon(painterResource(platform.iconRes), null) },
            trailingContent = {
                if (state.connected) {
                    OutlinedButton(onClick = { viewModel.logout(platform) }) {
                        Text(stringResource(R.string.action_logout))
                    }
                } else {
                    OutlinedButton(onClick = { navController.navigate("settings/platform/${platform.id}/login") }) {
                        Text(stringResource(R.string.action_login))
                    }
                }
            },
            onClick = {
                if (!state.connected) {
                    navController.navigate("settings/platform/${platform.id}/login")
                }
            },
        )

        PreferenceGroupTitle(title = stringResource(R.string.options))

        SwitchPreference(
            title = { Text(stringResource(R.string.platform_enable, platform.displayName)) },
            description = stringResource(R.string.platform_sync_desc),
            checked = state.enabled,
            onCheckedChange = { viewModel.setEnabled(platform, it) },
            isEnabled = state.connected,
        )

        if (state.connected && state.enabled) {
            SwitchPreference(
                title = { Text(stringResource(R.string.use_for_search)) },
                description = stringResource(R.string.platform_search_desc, platform.displayName),
                checked = state.useForSearch,
                onCheckedChange = { viewModel.setUseForSearch(platform, it) },
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.platform_auto_sync)) },
                description = stringResource(R.string.platform_auto_sync_desc, platform.displayName),
                icon = { Icon(painterResource(R.drawable.sync), null) },
                checked = state.autoSync,
                onCheckedChange = { viewModel.setAutoSync(platform, it) },
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.sync_likes)) },
                description = stringResource(R.string.platform_sync_likes_desc, platform.displayName),
                checked = state.syncLikes,
                onCheckedChange = { viewModel.setSyncLikes(platform, it) },
                isEnabled = !isSyncing,
            )

            if (isSyncing) {
                PreferenceEntry(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.size(12.dp))
                            Text(
                                text = if (syncProgress.second > 0) {
                                    stringResource(R.string.platform_syncing, syncProgress.first, syncProgress.second)
                                } else {
                                    stringResource(R.string.platform_fetching, platform.displayName)
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    },
                    description = null,
                    icon = {},
                )
            }

            // Bifurcación idéntica a Spotify para Me gusta globales vs playlist dedicada
            PreferenceGroupTitle(title = stringResource(R.string.platform_likes_dest))

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text(
                    text = stringResource(R.string.platform_likes_question, platform.displayName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = state.likedAsPlaylistOnly,
                        onClick = { viewModel.setLikedAsPlaylistOnly(platform, true) },
                        label = { Text(stringResource(R.string.platform_only_playlist, platform.displayName)) },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = !state.likedAsPlaylistOnly,
                        onClick = { viewModel.setLikedAsPlaylistOnly(platform, false) },
                        label = { Text(stringResource(R.string.preload_also_app_likes)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (state.likedAsPlaylistOnly) {
                        stringResource(R.string.platform_likes_note_playlist)
                    } else {
                        stringResource(R.string.platform_likes_note_mixed)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PreferenceGroupTitle(title = stringResource(R.string.platform_sync_section))

            val syncSubtitle = when {
                isSyncing -> stringResource(R.string.platform_importing)
                state.lastSummary.isNotBlank() && state.lastSyncedAtMs > 0L -> {
                    val rel = DateUtils.getRelativeTimeSpanString(state.lastSyncedAtMs)
                    "${state.lastSummary} ($rel)"
                }
                else -> stringResource(R.string.platform_import_now)
            }

            PreferenceEntry(
                title = { Text(stringResource(R.string.platform_sync_now)) },
                description = syncSubtitle,
                icon = { Icon(painterResource(R.drawable.library_music), null) },
                trailingContent = {
                    OutlinedButton(
                        onClick = { viewModel.syncNow(platform) },
                        enabled = !isSyncing,
                    ) {
                        Text(stringResource(if (isSyncing) R.string.platform_syncing_btn else R.string.platform_sync_btn))
                    }
                },
                isEnabled = !isSyncing,
                onClick = { viewModel.syncNow(platform) },
            )

            PreferenceEntry(
                title = { Text(stringResource(R.string.platform_choose_import)) },
                description = stringResource(R.string.platform_choose_import_desc),
                icon = { Icon(painterResource(R.drawable.playlist_add), null) },
                trailingContent = {
                    OutlinedButton(
                        onClick = { viewModel.openPlaylistPicker(platform) },
                        enabled = !isSyncing,
                    ) {
                        Text(stringResource(R.string.action_choose))
                    }
                },
                isEnabled = !isSyncing,
                onClick = { viewModel.openPlaylistPicker(platform) },
            )

            PreferenceGroupTitle(title = stringResource(R.string.information))

            PreferenceEntry(
                title = {
                    Text(
                        text = stringResource(R.string.platform_match_note, platform.displayName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                description = null,
                icon = {
                    Icon(
                        painterResource(R.drawable.info),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }

    val isStyledTopBar = isCustomStyledTheme()
    TopAppBar(
        title = { Text(stringResource(R.string.platform_integration, platform.displayName)) },
        colors = if (isStyledTopBar) {
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
            )
        } else {
            TopAppBarDefaults.topAppBarColors()
        },
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(painterResource(R.drawable.arrow_back), null)
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun PlatformImportPickerDialog(
    platform: ExternalPlatform,
    state: PlatformImportPickerState,
    likedAsPlaylistOnly: Boolean,
    onToggleLikedAsPlaylistOnly: (Boolean) -> Unit,
    onToggleLiked: (Boolean) -> Unit,
    onTogglePlaylist: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.platform_import_title, platform.displayName)) },
        text = {
            when (state) {
                PlatformImportPickerState.Closed -> Unit
                PlatformImportPickerState.Loading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.platform_searching))
                    }
                }
                is PlatformImportPickerState.Error -> {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                is PlatformImportPickerState.Selecting -> {
                    val snap = state.snapshot
                    val totalItems = snap.playlists.size + if (snap.likedTracks.isNotEmpty()) 1 else 0
                    val chosenCount = state.selectedPlaylistIds.size + if (state.includeLiked) 1 else 0

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { onSelectAll(true) }) { Text(stringResource(R.string.preload_all)) }
                            TextButton(onClick = { onSelectAll(false) }) { Text(stringResource(R.string.preload_none)) }
                            Spacer(Modifier.weight(1f))
                            Text(
                                stringResource(R.string.platform_selected_count, chosenCount, totalItems),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                        ) {
                            if (snap.likedTracks.isNotEmpty()) {
                                item(key = "__liked__") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleLiked(!state.includeLiked) }
                                            .padding(vertical = 6.dp),
                                    ) {
                                        Checkbox(
                                            checked = state.includeLiked,
                                            onCheckedChange = { onToggleLiked(it) },
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                        ) {
                                            Icon(
                                                painterResource(R.drawable.favorite),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(stringResource(R.string.platform_your_likes, platform.displayName), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${snap.likedTracks.size} canciones",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            items(snap.playlists, key = { it.id }) { pl ->
                                val checked = pl.id in state.selectedPlaylistIds
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onTogglePlaylist(pl.id) }
                                        .padding(vertical = 6.dp),
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onTogglePlaylist(pl.id) },
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    if (!pl.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = pl.thumbnailUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                        ) {
                                            Icon(painterResource(R.drawable.music_note), null, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(pl.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${pl.tracks.size} canciones",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.includeLiked) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.likes_question_generic),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = likedAsPlaylistOnly,
                                    onClick = { onToggleLikedAsPlaylistOnly(true) },
                                    label = { Text(stringResource(R.string.platform_only_playlist_short), maxLines = 1) },
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = !likedAsPlaylistOnly,
                                    onClick = { onToggleLikedAsPlaylistOnly(false) },
                                    label = { Text(stringResource(R.string.hc_also_like), maxLines = 1) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state is PlatformImportPickerState.Selecting) {
                val count = state.selectedPlaylistIds.size + if (state.includeLiked) 1 else 0
                Button(onClick = onConfirmImport, enabled = count > 0) {
                    Text(if (count > 0) "Importar ($count)" else "Importar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close_dialog)) }
        },
    )
}
