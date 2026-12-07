@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.playlistmaker.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.*
import coil.compose.AsyncImage
import com.example.playlistmaker.Track
import com.example.playlistmaker.data.ThemeMode
import com.example.playlistmaker.db.PlaylistEntity
import com.example.playlistmaker.utils.formatTrackTime
import kotlinx.coroutines.delay

@Composable
fun PlaylistApp(model: MusicViewModel) {
    val mode by model.theme.collectAsStateWithLifecycle()
    PlaylistTheme(mode) {
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        val snack = remember { SnackbarHostState() }
        val track by model.selectedTrack.collectAsStateWithLifecycle()
        LaunchedEffect(model) { model.messages.collect { snack.showSnackbar(it) } }
        Scaffold(
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                NavigationBar {
                    listOf(
                            Triple("search", "Поиск", Icons.Default.Search),
                            Triple("library", "Моя музыка", Icons.Default.LibraryMusic),
                            Triple("settings", "Настройки", Icons.Default.Settings),
                        )
                        .forEach { (destination, title, icon) ->
                            NavigationBarItem(
                                selected = route == destination,
                                onClick = {
                                    nav.navigate(destination) {
                                        popUpTo(nav.graph.startDestinationId) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, null) },
                                label = { Text(title) },
                            )
                        }
                }
            },
        ) { padding ->
            NavHost(nav, startDestination = "search", modifier = Modifier.padding(padding)) {
                composable("search") { SearchScreen(model) }
                composable("library") { LibraryScreen(model) { nav.navigate("playlist/$it") } }
                composable("settings") {
                    SettingsScreen(mode, model::setTheme, model::clearHistory)
                }
                composable("playlist/{id}") { backStack ->
                    val id = backStack.arguments?.getString("id")?.toIntOrNull()
                    if (id != null) PlaylistScreen(id, model) { nav.popBackStack() }
                }
            }
        }
        track?.let { selected -> key(selected.trackId) { PlayerSheet(selected, model) } }
    }
}

@Composable
private fun PageHeading(eyebrow: String, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            eyebrow.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SearchScreen(model: MusicViewModel) {
    val query by model.query.collectAsStateWithLifecycle()
    val state by model.search.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val favoriteIds = remember(favorites) { favorites.map { it.trackId }.toSet() }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeading(
                "Playlist Maker / твоя волна",
                "Найди свой звук",
                "Миллионы треков. Твои будущие плейлисты.",
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = model::setQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Трек, исполнитель или альбом") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty())
                        IconButton(onClick = { model.setQuery("") }) {
                            Icon(Icons.Default.Close, "Очистить поиск")
                        }
                },
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions =
                    KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            model.searchNow()
                        }
                    ),
            )
        }
        when (val result = state) {
            SearchUiState.Idle -> {
                if (history.isEmpty()) {
                    item { DiscoveryCard() }
                    item { Text("С чего начнём?", style = MaterialTheme.typography.titleMedium) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Daft Punk", "The Weeknd", "Muse").forEach { term ->
                                SuggestionChip(
                                    onClick = { model.setQuery(term) },
                                    label = { Text(term) },
                                )
                            }
                        }
                    }
                } else {
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Недавно слушали",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            TextButton(onClick = model::clearHistory) { Text("Очистить") }
                        }
                    }
                    items(history, key = { "history-${it.trackId}" }) { track ->
                        TrackRow(
                            track,
                            track.trackId in favoriteIds,
                            { model.selectTrack(track) },
                            { model.toggleFavorite(track) },
                        )
                    }
                }
            }
            SearchUiState.Loading ->
                item {
                    Box(
                        Modifier.fillMaxWidth().padding(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            is SearchUiState.Error ->
                item {
                    EmptyState(
                        Icons.Default.CloudOff,
                        "Не удалось найти музыку",
                        result.message,
                        "Повторить",
                        model::searchNow,
                    )
                }
            is SearchUiState.Content -> {
                if (result.offline)
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                "Офлайн · сохранённые результаты поиска",
                                Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                if (result.tracks.isEmpty())
                    item {
                        EmptyState(
                            Icons.Default.SearchOff,
                            "Пока ничего",
                            "Попробуйте другое название или исполнителя.",
                        )
                    }
                else {
                    item {
                        Text(
                            "Найдено: ${result.tracks.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(result.tracks, key = { it.trackId }) { track ->
                        TrackRow(
                            track,
                            track.trackId in favoriteIds,
                            { model.selectTrack(track) },
                            { model.toggleFavorite(track) },
                        )
                    }
                    item {
                        Text(
                            "Каталог и превью предоставлены iTunes. Доступность зависит от региона.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryCard() {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer,
                    )
                )
            )
            .padding(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Default.GraphicEq,
                null,
                Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                "Музыка, которую\nхочется сохранить",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Ищи любимое, слушай превью и собирай коллекции под любое настроение.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    favorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Artwork(track.artworkUrl100, Modifier.size(56.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    track.trackName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    track.artistName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatTrackTime(track.trackTimeMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    if (favorite) "Убрать из избранного" else "В избранное",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            if (onRemove != null)
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.RemoveCircleOutline, "Убрать из плейлиста")
                }
        }
    }
}

@Composable
private fun Artwork(url: String?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.MusicNote,
            null,
            Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!url.isNullOrBlank())
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = {
                    android.util.Log.w("Artwork", "Unable to load artwork", it.result.throwable)
                },
            )
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (action != null) FilledTonalButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun LibraryScreen(model: MusicViewModel, openPlaylist: (Int) -> Unit) {
    val saving by model.savingPlaylist.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            PageHeading(
                "Собрано тобой",
                "Моя музыка",
                "${favorites.size} в избранном · ${playlists.size} плейлистов",
            )
        }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Избранное", "Плейлисты").forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = tab == index,
                        onClick = { tab = index },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) {
                        Text(label)
                    }
                }
            }
        }
        if (tab == 0) {
            if (favorites.isEmpty())
                item {
                    EmptyState(
                        Icons.Default.FavoriteBorder,
                        "Любимое — рядом",
                        "Нажмите на сердечко у трека, чтобы сохранить его здесь.",
                    )
                }
            items(favorites, key = { it.trackId }) { track ->
                TrackRow(track, true, { model.selectTrack(track) }, { model.toggleFavorite(track) })
            }
        } else {
            item {
                FilledTonalButton(
                    onClick = { creating = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Новый плейлист")
                }
            }
            if (playlists.isEmpty())
                item {
                    EmptyState(
                        Icons.Default.LibraryMusic,
                        "Своя коллекция",
                        "Создайте первый плейлист для прогулок, работы или вечера.",
                    )
                }
            items(playlists, key = { it.id }) { playlist ->
                PlaylistRow(playlist) { openPlaylist(playlist.id) }
            }
        }
    }
    if (creating)
        PlaylistEditor(null, saving, { creating = false }) { name, description, cover ->
            model.savePlaylist(null, name, description, cover) { creating = false }
        }
}

@Composable
private fun PlaylistRow(playlist: PlaylistEntity, onClick: () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Artwork(playlist.imagePath, Modifier.size(72.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("Треков: ${playlist.tracksCount}", style = MaterialTheme.typography.bodySmall)
                playlist.description
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
private fun PlaylistScreen(id: Int, model: MusicViewModel, back: () -> Unit) {
    val saving by model.savingPlaylist.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val playlist = playlists.firstOrNull { it.id == id }
    val tracksFlow = remember(id, model) { model.tracks(id) }
    val tracks by tracksFlow.collectAsStateWithLifecycle(emptyList())
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                Spacer(Modifier.weight(1f))
                if (playlist != null) {
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Default.Edit, "Редактировать плейлист")
                    }
                    IconButton(onClick = { deleting = true }) {
                        Icon(Icons.Default.DeleteOutline, "Удалить плейлист")
                    }
                }
            }
        }
        if (playlist != null) {
            item { Artwork(playlist.imagePath, Modifier.fillMaxWidth().height(220.dp)) }
            item { PageHeading("Твоя коллекция", playlist.name, playlist.description.orEmpty()) }
            item {
                Text(
                    "Треков: ${tracks.size} · ${tracks.sumOf { it.trackTimeMillis ?: 0 } / 60_000} мин",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (tracks.isNotEmpty())
                item {
                    OutlinedButton(
                        onClick = {
                            val text = buildString {
                                appendLine(playlist.name)
                                appendLine(playlist.description.orEmpty())
                                tracks.forEachIndexed { index, track ->
                                    appendLine(
                                        "${index + 1}. ${track.artistName} — ${track.trackName}"
                                    )
                                }
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    },
                                    "Поделиться плейлистом",
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Default.Share, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Поделиться")
                    }
                }
            if (tracks.isEmpty())
                item {
                    EmptyState(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        "Место для любимого",
                        "Найдите трек и добавьте его в этот плейлист из плеера.",
                    )
                }
            items(tracks, key = { it.trackId }) { track ->
                TrackRow(
                    track,
                    favorites.any { it.trackId == track.trackId },
                    { model.selectTrack(track) },
                    { model.toggleFavorite(track) },
                    { model.removeTrack(id, track) },
                )
            }
        }
    }
    if (editing && playlist != null)
        PlaylistEditor(playlist, saving, { editing = false }) { name, description, cover ->
            model.savePlaylist(id, name, description, cover) { editing = false }
        }
    if (deleting)
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Удалить плейлист?") },
            text = { Text("Плейлист будет удалён с устройства. Треки в избранном сохранятся.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.deletePlaylist(id, back)
                        deleting = false
                    }
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Отмена") } },
        )
}

@Composable
private fun PlaylistEditor(
    playlist: PlaylistEntity?,
    saving: Boolean,
    dismiss: () -> Unit,
    save: (String, String, String?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(playlist?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(playlist?.description.orEmpty()) }
    var cover by rememberSaveable { mutableStateOf(playlist?.imagePath) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val requestDismiss = {
        if (!saving) {
            if (
                name != playlist?.name.orEmpty() ||
                    description != playlist?.description.orEmpty() ||
                    cover != playlist?.imagePath
            )
                confirmDiscard = true
            else dismiss()
        }
    }
    val context = LocalContext.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                    cover = uri.toString()
                } catch (_: SecurityException) {
                    android.widget.Toast.makeText(
                            context,
                            "Не удалось сохранить доступ к фото. Выберите другое изображение.",
                            android.widget.Toast.LENGTH_LONG,
                        )
                        .show()
                }
            }
        }
    AlertDialog(
        onDismissRequest = requestDismiss,
        title = { Text(if (playlist == null) "Новый плейлист" else "Редактировать") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    name,
                    { name = it.take(100) },
                    label = { Text("Название") },
                    singleLine = true,
                )
                OutlinedTextField(
                    description,
                    { description = it.take(500) },
                    label = { Text("Описание") },
                    maxLines = 3,
                )
                OutlinedButton(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    }
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (cover == null) "Добавить обложку" else "Заменить обложку")
                }
                if (cover != null) Artwork(cover, Modifier.size(80.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { save(name, description, cover) },
                enabled = name.isNotBlank() && !saving,
            ) {
                Text(if (saving) "Сохраняем…" else "Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = requestDismiss, enabled = !saving) { Text("Отмена") }
        },
    )
    if (confirmDiscard)
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Закрыть без сохранения?") },
            text = { Text("Изменения плейлиста будут потеряны.") },
            confirmButton = { TextButton(onClick = dismiss) { Text("Закрыть") } },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Продолжить") }
            },
        )
}

@Composable
private fun SettingsScreen(
    mode: ThemeMode,
    setTheme: (ThemeMode) -> Unit,
    clearHistory: () -> Unit,
) {
    var clearing by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { PageHeading("Как тебе удобно", "Настройки", "Твой ритм. Твои правила.") }
        item { Text("Оформление", style = MaterialTheme.typography.titleMedium) }
        items(ThemeMode.entries) { theme ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clickable { setTheme(theme) },
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = mode == theme, onClick = { setTheme(theme) })
                    Text(
                        when (theme) {
                            ThemeMode.SYSTEM -> "Как в системе"
                            ThemeMode.LIGHT -> "Светлая"
                            ThemeMode.DARK -> "Тёмная"
                        }
                    )
                }
            }
        }
        item {
            OutlinedButton(onClick = { clearing = true }) {
                Icon(Icons.Default.History, null)
                Spacer(Modifier.width(8.dp))
                Text("Очистить историю")
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = 12.dp)) }
        item { Text("Playlist Maker 2.0", style = MaterialTheme.typography.titleMedium) }
        item {
            Text(
                "Создавай коллекции и открывай музыку. Избранное, плейлисты и последние результаты доступны без сети. Для прослушивания превью нужен интернет.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item {
            Text(
                "Музыкальный каталог: iTunes Search API. Превью предоставляются для ознакомления.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (clearing)
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text("Очистить историю?") },
            text = { Text("Список недавно открытых треков будет очищен.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        clearHistory()
                        clearing = false
                    }
                ) {
                    Text("Очистить")
                }
            },
            dismissButton = { TextButton(onClick = { clearing = false }) { Text("Отмена") } },
        )
}

@Composable
private fun PlayerSheet(track: Track, model: MusicViewModel) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val player = remember(track.trackId) { PreviewPlayer(context, track.previewUrl) }
    val playback by player.state.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    var position by remember { mutableLongStateOf(0) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val saving by model.savingPlaylist.collectAsStateWithLifecycle()
    DisposableEffect(player, owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    LaunchedEffect(player, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                position = player.position
                delay(250)
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = model::closePlayer,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "СЕЙЧАС В ПЛЕЕРЕ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            item {
                Artwork(
                    track.getCoverArtwork(),
                    Modifier.sizeIn(maxWidth = 320.dp).fillMaxWidth().aspectRatio(1f),
                )
            }
            item {
                Text(
                    track.trackName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            item { Text(track.artistName, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                Column {
                    Slider(
                        value =
                            if (player.duration > 0) position.toFloat() / player.duration else 0f,
                        onValueChange = {
                            player.seek(it)
                            position = player.position
                        },
                        enabled = playback.ready,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTrackTime(position))
                        Text(formatTrackTime(player.duration))
                    }
                }
            }
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    IconButton(onClick = { model.toggleFavorite(track) }) {
                        val favorite = favorites.any { it.trackId == track.trackId }
                        Icon(
                            if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            "Избранное",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    FilledIconButton(
                        onClick = player::toggle,
                        enabled = playback.ready && !playback.error,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Icon(
                            if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            if (playback.playing) "Пауза" else "Слушать превью",
                            Modifier.size(36.dp),
                        )
                    }
                    IconButton(onClick = { adding = !adding }) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "Добавить в плейлист")
                    }
                }
            }
            item {
                Text(
                    when {
                        track.previewUrl.isNullOrBlank() -> "Для этого трека нет превью"
                        playback.error -> "Не удалось загрузить превью. Откройте трек ещё раз."
                        !playback.ready -> "Загружаем превью…"
                        else -> "Превью · до 30 секунд"
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            item {
                Text(
                    listOfNotNull(
                            track.collectionName,
                            track.releaseDate?.take(4),
                            track.primaryGenreName,
                        )
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (adding) {
                item {
                    HorizontalDivider()
                    Text(
                        "Добавить в плейлист",
                        Modifier.padding(top = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                item {
                    TextButton(onClick = { creating = true }) {
                        Icon(Icons.Default.Add, null)
                        Text("Новый плейлист")
                    }
                }
                items(playlists, key = { it.id }) { playlist ->
                    PlaylistRow(playlist) {
                        model.addToPlaylist(playlist.id, track)
                        adding = false
                    }
                }
            }
        }
    }
    if (creating)
        PlaylistEditor(null, saving, { creating = false }) { name, description, cover ->
            model.savePlaylist(null, name, description, cover) { id ->
                model.addToPlaylist(id.toInt(), track)
                creating = false
                adding = false
            }
        }
}
