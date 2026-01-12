package com.folio.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.folio.ui.screens.addbook.AddBookScreen
import com.folio.ui.screens.bookdetail.BookDetailScreen
import com.folio.ui.screens.library.LibraryScreen
import com.folio.ui.screens.settings.SettingsScreen
import com.folio.ui.screens.stats.StatsScreen
import com.folio.ui.screens.wishlist.WishlistScreen

sealed class Screen(val route: String) {
    object Library : Screen("library")
    object Wishlist : Screen("wishlist")
    object Stats : Screen("stats")
    object Settings : Screen("settings")
    object AddBook : Screen("add_book")
    object BookDetail : Screen("book/{bookId}") {
        fun createRoute(bookId: String) = "book/$bookId"
    }
}

@Composable
fun NavGraph(
    navController: NavHostController,
    isAuthenticated: Boolean,
    onSignIn: () -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Library.route
    ) {
        composable(Screen.Library.route) {
            LibraryScreen(
                isAuthenticated = isAuthenticated,
                onSignIn = onSignIn,
                onBookClick = { bookId ->
                    navController.navigate(Screen.BookDetail.createRoute(bookId))
                },
                onAddBook = {
                    navController.navigate(Screen.AddBook.route)
                }
            )
        }

        composable(Screen.Wishlist.route) {
            WishlistScreen(
                isAuthenticated = isAuthenticated,
                onSignIn = onSignIn,
                onBookClick = { bookId ->
                    navController.navigate(Screen.BookDetail.createRoute(bookId))
                },
                onAddBook = {
                    navController.navigate(Screen.AddBook.route)
                }
            )
        }

        composable(Screen.Stats.route) {
            StatsScreen(
                isAuthenticated = isAuthenticated,
                onSignIn = onSignIn
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                isAuthenticated = isAuthenticated,
                onSignIn = onSignIn
            )
        }

        composable(Screen.AddBook.route) {
            AddBookScreen(
                onNavigateBack = { navController.popBackStack() },
                onBookAdded = { bookId ->
                    navController.popBackStack()
                    navController.navigate(Screen.BookDetail.createRoute(bookId))
                }
            )
        }

        composable(
            route = Screen.BookDetail.route,
            arguments = listOf(
                navArgument("bookId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val bookId = backStackEntry.arguments?.getString("bookId") ?: return@composable
            BookDetailScreen(
                bookId = bookId,
                onNavigateBack = { navController.popBackStack() },
                onDeleted = {
                    navController.popBackStack()
                }
            )
        }
    }
}
