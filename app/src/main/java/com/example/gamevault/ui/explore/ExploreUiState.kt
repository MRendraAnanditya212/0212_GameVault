package com.example.gamevault.ui.explore

import com.example.gamevault.data.model.GameItem

enum class ExploreCategory(
    val label: String,
    val ordering: String
) {
    POPULAR(label = "Popular", ordering = "-added"),
    TOP_RATED(label = "Top Rated", ordering = "-metacritic"),
    LATEST(label = "Latest", ordering = "-released")
}

enum class ExploreGenreFilter(
    val label: String,
    val slug: String?
) {
    ALL("Semua Genre", null),
    ACTION("Action", "action"),
    RPG("RPG", "role-playing-games-rpg"),
    ADVENTURE("Adventure", "adventure"),
    SHOOTER("Shooter", "shooter"),
    INDIE("Indie", "indie"),
    STRATEGY("Strategy", "strategy")
}

enum class ExplorePlatformFilter(
    val label: String,
    val parentPlatformId: String?
) {
    ALL("Semua Platform", null),
    PC("PC", "1"),
    PLAYSTATION("PlayStation", "2"),
    XBOX("Xbox", "3"),
    NINTENDO("Nintendo", "7")
}

data class ExploreUiState(
    val games: List<GameItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExploreCategory = ExploreCategory.POPULAR,
    val selectedGenre: ExploreGenreFilter = ExploreGenreFilter.ALL,
    val selectedPlatform: ExplorePlatformFilter = ExplorePlatformFilter.ALL,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val currentPage: Int = 1,
    val hasNextPage: Boolean = false,
    val totalCount: Int = 0
) {
    val isEmpty: Boolean
        get() = !isLoading && errorMessage == null && games.isEmpty()

    val hasActiveFilters: Boolean
        get() = selectedGenre != ExploreGenreFilter.ALL ||
            selectedPlatform != ExplorePlatformFilter.ALL ||
            searchQuery.isNotBlank()
}
