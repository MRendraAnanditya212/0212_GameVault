package com.example.gamevault.ui.review

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.example.gamevault.data.review.GameReviewDto

@Composable
fun ReviewsScreen(
    viewModel: ReviewViewModel,
    initialGameId: Int? = null,
    initialGameTitle: String = "",
    onNavigateBack: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var formReview by remember { mutableStateOf<GameReviewDto?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteReview by remember { mutableStateOf<GameReviewDto?>(null) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (initialGameId != null) TextButton(onClick = onNavigateBack) { Text("← Detail game") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Community Reviews", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
                if (initialGameId != null) Text(initialGameTitle.ifBlank { "RAWG #$initialGameId" }, color = MaterialTheme.colorScheme.primary)
            }
            if (state.currentUserId != null) Button(onClick = { formReview = null; showForm = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Tulis") }
        }
        OutlinedTextField(state.search, viewModel::setSearch, label = { Text("Cari game atau isi ulasan") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null, "PLAYING", "COMPLETED", "DROPPED").forEach { status ->
                FilterChip(selected = state.status == status, onClick = { viewModel.setStatus(status) }, label = { Text(status ?: "Semua") })
            }
            FilterChip(selected = state.mine, onClick = { viewModel.setMine(!state.mine) }, label = { Text("Ulasan saya") })
        }
        state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp)) }
        if (state.reviews.isNotEmpty()) {
            val average = state.reviews.map { it.ratingScore }.average()
            Text("Rata-rata ${"%.1f".format(average)} • ${state.reviews.size} ulasan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp))
        }
        when {
            state.isLoading -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            state.reviews.isEmpty() -> Text("Belum ada ulasan yang cocok.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(state.reviews, key = { it.id }) { review ->
                    ReviewCard(
                        review = review,
                        canEdit = review.userId == state.currentUserId,
                        canDelete = review.userId == state.currentUserId || state.isAdmin,
                        onEdit = { formReview = review; showForm = true },
                        onDelete = { deleteReview = review }
                    )
                }
            }
        }
    }

    if (showForm) {
        ReviewFormDialog(
            review = formReview,
            gameId = initialGameId,
            gameTitle = initialGameTitle,
            isSaving = state.isSaving,
            errorMessage = state.errorMessage,
            onDismiss = { showForm = false; formReview = null }
        ) { rawgId, title, rating, status, text ->
            viewModel.save(formReview?.id, rawgId, title, rating, status, text)
            showForm = false
            formReview = null
        }
    }
    deleteReview?.let { review ->
        AlertDialog(
            onDismissRequest = { deleteReview = null },
            title = { Text("Hapus ulasan?") },
            text = { Text("Ulasan untuk ${review.gameTitle} akan dihapus.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(review.id); deleteReview = null }) { Text("Hapus", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteReview = null }) { Text("Batal") } }
        )
    }
}

@Composable
private fun ReviewCard(review: GameReviewDto, canEdit: Boolean, canDelete: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Text(review.gameTitle, style = MaterialTheme.typography.titleMedium)
            Text("★ ${"%.1f".format(review.ratingScore)} • ${review.playStatus} • ${review.gamerTag}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(review.reviewText, style = MaterialTheme.typography.bodyMedium)
            Text("Diperbarui: ${review.updatedAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            if (canEdit || canDelete) Row {
                if (canEdit) TextButton(onClick = onEdit) { Text("Edit") }
                if (canDelete) TextButton(onClick = onDelete) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun ReviewFormDialog(
    review: GameReviewDto?, gameId: Int?, gameTitle: String, isSaving: Boolean, errorMessage: String?,
    onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit
) {
    var rawgId by remember(review?.id) { mutableStateOf((review?.rawgGameId ?: gameId)?.toString().orEmpty()) }
    var title by remember(review?.id) { mutableStateOf(review?.gameTitle ?: gameTitle) }
    var rating by remember(review?.id) { mutableStateOf(review?.ratingScore?.toString() ?: "5.0") }
    var status by remember(review?.id) { mutableStateOf(review?.playStatus ?: "PLAYING") }
    var text by remember(review?.id) { mutableStateOf(review?.reviewText.orEmpty()) }
    var formError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (review == null) "Tulis ulasan" else "Edit ulasan") },
        text = { Column(Modifier.height(440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(rawgId, { rawgId = it }, label = { Text("RAWG game ID") }, singleLine = true)
            OutlinedTextField(title, { title = it }, label = { Text("Judul game") }, singleLine = true)
            OutlinedTextField(rating, { rating = it }, label = { Text("Rating (1.0–5.0)") }, singleLine = true)
            Text("Status bermain", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("PLAYING", "COMPLETED", "DROPPED").forEach { option ->
                    FilterChip(selected = status == option, onClick = { status = option }, label = { Text(option) })
                }
            }
            OutlinedTextField(text, { text = it }, label = { Text("Ulasan (minimal 5 karakter)") }, minLines = 4)
            formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { Button(onClick = {
            val game = rawgId.toIntOrNull()
            val score = rating.toDoubleOrNull()
            if (game == null || game <= 0 || title.isBlank() || score == null || score !in 1.0..5.0 ||
                rating.substringAfter('.', "").length > 1 || text.trim().length < 5) {
                formError = "Game, rating 1.0–5.0, status, dan ulasan minimal 5 karakter wajib valid."
            } else onSave(rawgId, title, rating, status, text)
        }, enabled = !isSaving) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
