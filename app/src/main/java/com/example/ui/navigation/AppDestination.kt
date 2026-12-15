package com.example.ui.navigation

/**
 * مسیرهای ناوبری پوسته پایه در فاز ۱.
 */
sealed interface AppDestination {
    data object Home : AppDestination
    data object Settings : AppDestination
    data class GameDetail(val gameId: String) : AppDestination
}
