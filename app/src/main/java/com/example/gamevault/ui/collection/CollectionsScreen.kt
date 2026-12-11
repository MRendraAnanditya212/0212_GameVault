package com.example.gamevault.ui.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gamevault.data.collection.CollectionGameDto
import com.example.gamevault.data.collection.CuratedCollectionDto

@Composable
fun CollectionsScreen(viewModel: CollectionViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CuratedCollectionDto?>(null) }
    var showCollectionForm by remember { mutableStateOf(false) }
    var showGameDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CuratedCollectionDto?>(null) }

    state.selected?.let { collection ->
        CollectionDetailScreen(
            collection = collection,
            isAdmin = state.isAdmin,
            isSaving = state.isSaving,
            errorMessage = state.errorMessage,
            onBack = viewModel::closeDetail,
            onEdit = { editing = collection },
            onDeleteGame = { game -> deleteTarget = collection.copy(games = listOf(game)) },
            onAddGame = { showGameDialog = true }
        )
        if (showGameDialog) {
            CollectionGameDialog(onDismiss = { showGameDialog = false }) { gameId, title, cover, note ->
                viewModel.addGame(collection.id, gameId, title, cover, note)
                showGameDialog = false
            }
        }
        deleteTarget?.let { target ->
            val game = target.games.firstOrNull()
            ConfirmDeleteDialog(
                title = if (game == null) "Hapus koleksi?" else "Hapus game?",
                onDismiss = { deleteTarget = null },
                onConfirm = {
                    if (game == null) viewModel.deleteCollection(target.id)
                    else viewModel.removeGame(target.id, game.idEntry)
                    deleteTarget = null
                }
            )
        }
    } ?: CollectionListContent(
        collections = state.collections,
        search = state.search,
        category = state.category,
        isLoading = state.isLoading,
        isAdmin = state.isAdmin,
        errorMessage = state.errorMessage,
        onSearch = viewModel::setSearch,
        onCategory = viewModel::setCategory,
        onOpen = viewModel::openDetail,
        onCreate = { editing = null; showCollectionForm = true },
        onEdit = { editing = it; showCollectionForm = true },
        onDelete = { deleteTarget = it }
    )

    if (showCollectionForm) {
        CollectionFormDialog(
            collection = editing,
            isSaving = state.isSaving,
            onDismiss = { showCollectionForm = false; editing = null }
        ) { title, category, description, banner ->
            viewModel.saveCollection(editing?.id, title, category, description, banner)
            showCollectionForm = false
            editing = null
        }
    }
    if (state.selected == null) deleteTarget?.let { target ->
        ConfirmDeleteDialog(title = "Hapus koleksi '${target.title}'?", onDismiss = { deleteTarget = null }) {
            viewModel.deleteCollection(target.id)
            deleteTarget = null
        }
    }
}

@Composable
private fun CollectionListContent(
    collections: List<CuratedCollectionDto>, search: String, category: String,
    isLoading: Boolean, isAdmin: Boolean, errorMessage: String?, onSearch: (String) -> Unit,
    onCategory: (String) -> Unit, onOpen: (Int) -> Unit, onCreate: () -> Unit,
    onEdit: (CuratedCollectionDto) -> Unit, onDelete: (CuratedCollectionDto) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Curated Collections", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 12.dp))
            if (isAdmin) Button(onClick = onCreate, modifier = Modifier.padding(top = 8.dp)) { Text("Tambah") }
        }
        OutlinedTextField(value = search, onValueChange = onSearch, label = { Text("Cari judul atau deskripsi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            listOf("", "RPG", "Indie", "Action", "GOTY").forEach { item ->
                FilterChip(selected = category.equals(item, true), onClick = { onCategory(item) }, label = { Text(item.ifBlank { "Semua" }) })
            }
        }
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 6.dp)) }
        when {
            isLoading -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            collections.isEmpty() -> Text("Belum ada koleksi yang cocok.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(collections, key = { it.id }) { collection ->
                    Card(onClick = { onOpen(collection.id) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(collection.title, style = MaterialTheme.typography.titleMedium)
                            Text("${collection.category} • oleh ${collection.curatorName} • ${collection.gameCount} game", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text(collection.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                            if (isAdmin) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onEdit(collection) }) { Text("Edit") }
                                TextButton(onClick = { onDelete(collection) }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CollectionDetailScreen(
    collection: CuratedCollectionDto, isAdmin: Boolean, isSaving: Boolean, errorMessage: String?,
    onBack: () -> Unit, onEdit: () -> Unit, onDeleteGame: (CollectionGameDto) -> Unit, onAddGame: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("← Koleksi") }
        Text(collection.title, style = MaterialTheme.typography.headlineSmall)
        Text("${collection.category} • dikurasi ${collection.curatorName}", color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(collection.description, style = MaterialTheme.typography.bodyMedium)
        if (isAdmin) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onEdit, enabled = !isSaving) { Text("Edit koleksi") }
            Button(onClick = onAddGame, enabled = !isSaving) { Text("Tambah game") }
        }
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
        Spacer(Modifier.height(16.dp))
        Text("Game dalam koleksi (${collection.games.size})", style = MaterialTheme.typography.titleLarge)
        collection.games.forEach { game ->
            Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(game.gameTitle, style = MaterialTheme.typography.titleSmall)
                        Text("RAWG #${game.rawgGameId}${game.curatorNote?.takeIf(String::isNotBlank)?.let { " • $it" }.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isAdmin) TextButton(onClick = { onDeleteGame(game) }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        if (collection.games.isEmpty()) Text("Koleksi ini belum memiliki game.", modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun CollectionFormDialog(collection: CuratedCollectionDto?, isSaving: Boolean, onDismiss: () -> Unit, onSave: (String, String, String, String) -> Unit) {
    var title by remember(collection?.id) { mutableStateOf(collection?.title.orEmpty()) }
    var category by remember(collection?.id) { mutableStateOf(collection?.category.orEmpty()) }
    var description by remember(collection?.id) { mutableStateOf(collection?.description.orEmpty()) }
    var banner by remember(collection?.id) { mutableStateOf(collection?.bannerUrl.orEmpty()) }
    var formError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (collection == null) "Koleksi baru" else "Edit koleksi") },
        text = { Column(Modifier.height(360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Judul") }, singleLine = true)
            OutlinedTextField(category, { category = it }, label = { Text("Kategori") }, singleLine = true)
            OutlinedTextField(description, { description = it }, label = { Text("Deskripsi") }, minLines = 3)
            OutlinedTextField(banner, { banner = it }, label = { Text("Banner URL (opsional)") }, singleLine = true)
            formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { Button(onClick = {
            if (title.isBlank() || category.isBlank() || description.isBlank()) formError = "Judul, kategori, dan deskripsi wajib diisi."
            else onSave(title, category, description, banner)
        }, enabled = !isSaving) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun CollectionGameDialog(onDismiss: () -> Unit, onAdd: (String, String, String, String) -> Unit) {
    var gameId by remember { mutableStateOf("") }; var title by remember { mutableStateOf("") }
    var cover by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Tambah game ke koleksi") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(gameId, { gameId = it }, label = { Text("RAWG game ID") }, singleLine = true)
            OutlinedTextField(title, { title = it }, label = { Text("Judul game") }, singleLine = true)
            OutlinedTextField(cover, { cover = it }, label = { Text("Cover URL (opsional)") }, singleLine = true)
            OutlinedTextField(note, { note = it }, label = { Text("Catatan kurator (opsional)") })
        } }, confirmButton = { Button(onClick = { onAdd(gameId, title, cover, note) }) { Text("Tambah") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}

@Composable
private fun ConfirmDeleteDialog(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text("Tindakan ini tidak dapat dibatalkan.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Hapus", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}
