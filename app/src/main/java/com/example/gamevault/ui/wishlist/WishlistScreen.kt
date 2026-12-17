package com.example.gamevault.ui.wishlist

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.gamevault.data.wishlist.WishlistItemDto
import com.example.gamevault.ui.theme.PriorityHigh
import com.example.gamevault.ui.theme.PriorityLow
import com.example.gamevault.ui.theme.PriorityMedium

@Composable
fun WishlistScreen(
    viewModel: WishlistViewModel,
    onOpenHistory: () -> Unit,
    initialGameId: Int? = null,
    initialGameTitle: String = "",
    initialCover: String = "",
    initialReleasedDate: String = "",
    initialMetacriticScore: Int? = null,
    onNavigateBack: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarState = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<WishlistItemDto?>(null) }
    var showAddDialog by remember(initialGameId) { mutableStateOf(initialGameId != null) }
    var deleteTarget by remember { mutableStateOf<WishlistItemDto?>(null) }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { snackbarState.showSnackbar(it); viewModel.consumeMessage() }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarState) }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (initialGameId != null) {
                    TextButton(onClick = onNavigateBack) { Text("←") }
                }
                Column(Modifier.weight(1f)) {
                    Text("Wishlist Saya", style = MaterialTheme.typography.headlineSmall)
                    Text("Backlog game yang ingin kamu mainkan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onOpenHistory) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = "Riwayat laporan PDF", tint = MaterialTheme.colorScheme.primary)
                }
                Button(onClick = viewModel::exportReport, enabled = !state.isExporting && state.sessionAvailable) {
                    if (state.isExporting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text("Ekspor PDF")
                }
            }

            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PriorityCountCard("HIGH", state.items.count { it.priority == "HIGH" }, Modifier.weight(1f))
                PriorityCountCard("MEDIUM", state.items.count { it.priority == "MEDIUM" }, Modifier.weight(1f))
                PriorityCountCard("LOW", state.items.count { it.priority == "LOW" }, Modifier.weight(1f))
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { editing = null; showAddDialog = true }, enabled = state.sessionAvailable) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Tambah manual")
                }
            }
            OutlinedTextField(
                value = state.search,
                onValueChange = viewModel::setSearch,
                label = { Text("Cari game atau catatan wishlist") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null, "HIGH", "MEDIUM", "LOW").forEach { priority ->
                    FilterChip(
                        selected = state.priority == priority,
                        onClick = { viewModel.setPriority(priority) },
                        label = { Text(priority ?: "Semua") }
                    )
                }
            }
            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp)) }
            when {
                !state.sessionAvailable -> Text("Masuk untuk melihat wishlist pribadi dan membuat laporan.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
                state.isLoading -> CircularProgressIndicator(Modifier.padding(24.dp))
                state.items.isEmpty() -> Text("Belum ada game pada wishlist ini.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                    items(state.items, key = { it.id }) { item ->
                        WishlistCard(item, onEdit = { editing = item }, onDelete = { deleteTarget = item })
                    }
                }
            }
        }
    }

    if (showAddDialog || editing != null) {
        WishlistFormDialog(
            item = editing,
            initialGameId = initialGameId,
            initialTitle = initialGameTitle,
            initialCover = initialCover,
            initialReleasedDate = initialReleasedDate,
            initialMetacriticScore = initialMetacriticScore,
            isSaving = state.isSaving,
            onDismiss = { showAddDialog = false; editing = null },
            onSave = { id, title, cover, release, score, priority, notes ->
                viewModel.save(editing, id, title, cover, release, score, priority, notes)
                showAddDialog = false
                editing = null
            }
        )
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus dari wishlist?") },
            text = { Text("${item.gameTitle} akan dihapus dari backlog akun ini.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(item.id); deleteTarget = null }) { Text("Ya, hapus", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } }
        )
    }

    state.selectedReport?.let { report ->
        PdfPreviewDialog(
            fileName = report.file.name,
            preview = state.preview,
            loading = state.isLoadingReport,
            onPrevious = { state.preview?.let { viewModel.setReportPage(it.pageIndex - 1) } },
            onNext = { state.preview?.let { viewModel.setReportPage(it.pageIndex + 1) } },
            onDismiss = viewModel::closeReport
        )
    }
}

@Composable
private fun PriorityCountCard(priority: String, count: Int, modifier: Modifier = Modifier) {
    val color = priorityColor(priority)
    Surface(modifier, color = color.copy(alpha = 0.08f), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.25f))) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(priority, style = MaterialTheme.typography.labelSmall, color = color)
            Text(count.toString(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun WishlistCard(item: WishlistItemDto, onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(item.coverImage).crossfade(true).build(),
                    contentDescription = item.gameTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp, 76.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.gameTitle, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text("Rilis: ${item.releasedDate ?: "TBA"} • MC: ${item.metacriticScore ?: "TBD"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    PriorityBadge(item.priority)
                }
            }
            item.notes?.takeIf(String::isNotBlank)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("Edit") }
                TextButton(onClick = onDelete) { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("Hapus", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: String) {
    val color = priorityColor(priority)
    Surface(color = color.copy(alpha = 0.09f), shape = RoundedCornerShape(8.dp)) {
        Text(priority, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
    }
}

private fun priorityColor(priority: String) = when (priority) {
    "HIGH" -> PriorityHigh
    "LOW" -> PriorityLow
    else -> PriorityMedium
}

@Composable
private fun WishlistFormDialog(
    item: WishlistItemDto?, initialGameId: Int?, initialTitle: String, initialCover: String,
    initialReleasedDate: String, initialMetacriticScore: Int?, isSaving: Boolean, onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    var gameId by remember(item?.id, initialGameId) { mutableStateOf(initialGameId?.toString().orEmpty()) }
    var title by remember(item?.id, initialGameId) { mutableStateOf(item?.gameTitle ?: initialTitle) }
    var cover by remember(item?.id, initialGameId) { mutableStateOf(item?.coverImage ?: initialCover) }
    var release by remember(item?.id, initialGameId) { mutableStateOf(item?.releasedDate ?: initialReleasedDate) }
    var score by remember(item?.id, initialGameId) { mutableStateOf(item?.metacriticScore?.toString() ?: initialMetacriticScore?.toString().orEmpty()) }
    var priority by remember(item?.id) { mutableStateOf(item?.priority ?: "MEDIUM") }
    var notes by remember(item?.id) { mutableStateOf(item?.notes.orEmpty()) }
    var validation by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Simpan ke wishlist" else "Ubah prioritas & catatan") },
        text = {
            Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item == null) {
                    OutlinedTextField(gameId, { gameId = it }, label = { Text("RAWG game ID") }, singleLine = true)
                    OutlinedTextField(title, { title = it }, label = { Text("Judul game") }, singleLine = true)
                    OutlinedTextField(cover, { cover = it }, label = { Text("Cover URL (opsional)") }, singleLine = true)
                    OutlinedTextField(release, { release = it }, label = { Text("Tanggal rilis (opsional)") }, singleLine = true)
                    OutlinedTextField(score, { score = it }, label = { Text("Metacritic 0–100 (opsional)") }, singleLine = true)
                }
                Text("Prioritas", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("HIGH", "MEDIUM", "LOW").forEach { value -> FilterChip(priority == value, { priority = value }, label = { Text(value) }) }
                }
                OutlinedTextField(notes, { notes = it.take(1000) }, label = { Text("Catatan pribadi") }, minLines = 3)
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (item == null && (gameId.toIntOrNull()?.let { it > 0 } != true || title.isBlank())) validation = "ID RAWG dan judul game wajib diisi."
                else onSave(gameId, title, cover, release, score, priority, notes)
            }, enabled = !isSaving) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun PdfPreviewDialog(
    fileName: String,
    preview: com.example.gamevault.data.storage.PdfPagePreview?,
    loading: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pratinjau PDF", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 560.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(fileName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                when {
                    loading -> CircularProgressIndicator()
                    preview != null -> {
                        Image(bitmap = preview.bitmap.asImageBitmap(), contentDescription = "Halaman PDF ${preview.pageIndex + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 440.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onPrevious, enabled = preview.pageIndex > 0) { Text("Sebelumnya") }
                            Text("${preview.pageIndex + 1} / ${preview.pageCount}", style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = onNext, enabled = preview.pageIndex + 1 < preview.pageCount) { Text("Berikutnya") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
