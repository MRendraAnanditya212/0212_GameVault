package com.example.gamevault.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.gamevault.core.auth.SessionManager
import com.example.gamevault.ui.auth.AuthViewModel
import com.example.gamevault.ui.auth.LoginScreen
import com.example.gamevault.ui.auth.ProfileAuthGatewayScreen
import com.example.gamevault.ui.auth.RegisterScreen
import com.example.gamevault.ui.detail.GameDetailScreen
import com.example.gamevault.ui.detail.GameDetailViewModel
import com.example.gamevault.ui.collection.CollectionViewModel
import com.example.gamevault.ui.collection.CollectionsScreen
import com.example.gamevault.ui.review.ReviewViewModel
import com.example.gamevault.ui.review.ReviewsScreen
import com.example.gamevault.ui.explore.ExploreGamesScreen
import com.example.gamevault.ui.explore.ExploreViewModel

@Composable
fun GameVaultNavGraph(
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val topLevelRoutes = gameVaultBottomNavItems.map { it.screen.route }.toSet()
    val showBottomBar = currentDestination?.route in topLevelRoutes

    val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.factory())
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    gameVaultBottomNavItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == item.screen.route
                        } == true

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Explore.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Explore.route) {
                val exploreViewModel: ExploreViewModel = viewModel(
                    factory = ExploreViewModel.factory()
                )
                ExploreGamesScreen(
                    viewModel = exploreViewModel,
                    onGameClick = { gameId ->
                        navController.navigate(Screen.GameDetail.createRoute(gameId))
                    }
                )
            }

            composable(Screen.Collections.route) {
                val collectionViewModel: CollectionViewModel = viewModel(factory = CollectionViewModel.factory())
                CollectionsScreen(collectionViewModel)
            }

            composable(Screen.Wishlist.route) {
                val activeTag = authState.session?.gamerTag ?: "Guest"
                ModulePlaceholderScreen(
                    title = "Gamer Wishlist ($activeTag)",
                    subtitle = "Backlog prioritas & ekspor laporan koleksi lokal (.txt/.pdf) dijadwalkan pada Week 14."
                )
            }

            composable(Screen.Profile.route) {
                ProfileAuthGatewayScreen(
                    authViewModel = authViewModel,
                    onNavigateToLogin = { navController.navigate(Screen.Login.route) },
                    onNavigateToRegister = { navController.navigate(Screen.Register.route) }
                )
            }

            composable(Screen.Login.route) {
                LoginScreen(
                    authViewModel = authViewModel,
                    onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                    onLoginSuccess = {
                        navController.navigate(Screen.Profile.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Register.route) {
                RegisterScreen(
                    authViewModel = authViewModel,
                    onNavigateToLogin = { navController.popBackStack() },
                    onRegisterSuccess = {
                        navController.navigate(Screen.Profile.route) {
                            popUpTo(Screen.Register.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = Screen.GameDetail.route,
                arguments = listOf(
                    navArgument(Screen.GameDetail.ARG_GAME_ID) { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val gameId = backStackEntry.arguments?.getInt(Screen.GameDetail.ARG_GAME_ID) ?: -1
                val detailViewModel: GameDetailViewModel = viewModel(
                    key = "game_detail_$gameId",
                    factory = GameDetailViewModel.factory(gameId)
                )
                GameDetailScreen(
                    viewModel = detailViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenReviews = { id, title -> navController.navigate(Screen.Reviews.createRoute(id, title)) }
                )
            }

            composable(
                route = Screen.Reviews.route,
                arguments = listOf(
                    navArgument(Screen.Reviews.ARG_GAME_ID) { type = NavType.IntType },
                    navArgument(Screen.Reviews.ARG_GAME_TITLE) { type = NavType.StringType; defaultValue = "" }
                )
            ) { backStackEntry ->
                val gameId = backStackEntry.arguments?.getInt(Screen.Reviews.ARG_GAME_ID)
                val gameTitle = backStackEntry.arguments?.getString(Screen.Reviews.ARG_GAME_TITLE).orEmpty()
                val reviewViewModel: ReviewViewModel = viewModel(
                    key = "reviews_${gameId ?: "all"}",
                    factory = ReviewViewModel.factory(gameId, SessionManager.getInstance())
                )
                ReviewsScreen(reviewViewModel, gameId, gameTitle, onNavigateBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
internal fun ModulePlaceholderScreen(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.SportsEsports,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
