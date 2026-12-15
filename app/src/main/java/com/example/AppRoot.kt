package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.gameapi.DefaultGameRegistry
import com.example.core.gameapi.GameRegistry
import com.example.core.resources.AndroidDrawableResourceValidator
import com.example.data.local.preferences.jamBaziPreferencesDataStore
import com.example.data.repository.DataStoreAppPreferencesRepository
import com.example.domain.repository.AppPreferencesRepository
import com.example.ui.gamedetail.GameDetailScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.navigation.AppDestination
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.JamBaziTheme

/**
 * ریشه رابط کاربری «جمع‌بازی».
 * در اجرای عادی وابستگی‌ها را از [JamBaziApplication.appContainer] دریافت می‌کند و
 * امکان تزریق مستقیم [GameRegistry]، [AppPreferencesRepository] یا [HomeViewModel] را برای آزمون‌ها فراهم می‌سازد.
 */
@Composable
fun AppRoot(
    gameRegistry: GameRegistry? = null,
    appPreferencesRepository: AppPreferencesRepository? = null,
    homeViewModel: HomeViewModel? = null
) {
    val context = LocalContext.current
    val appContainer = (context.applicationContext as? JamBaziApplication)?.appContainer

    val resolvedRegistry = gameRegistry ?: appContainer?.gameRegistry ?: remember(context) {
        DefaultGameRegistry.create(
            drawableResourceValidator = AndroidDrawableResourceValidator(context)
        )
    }
    val resolvedPreferencesRepository = appPreferencesRepository
        ?: appContainer?.appPreferencesRepository
        ?: remember(context) {
            DataStoreAppPreferencesRepository(context.applicationContext.jamBaziPreferencesDataStore)
        }

    val resolvedViewModel = homeViewModel ?: viewModel(
        factory = HomeViewModel.factory(
            gameRegistry = resolvedRegistry,
            appPreferencesRepository = resolvedPreferencesRepository
        )
    )
    val uiState by resolvedViewModel.uiState.collectAsStateWithLifecycle()

    JamBaziTheme(themeMode = uiState.themeMode) {
        when (val destination = uiState.destination) {
            AppDestination.Home -> {
                HomeScreen(
                    uiState = uiState,
                    onCreateRoomClick = resolvedViewModel::onCreateRoomClicked,
                    onJoinRoomClick = resolvedViewModel::onJoinRoomClicked,
                    onDismissPlaceholderDialog = resolvedViewModel::onDismissPlaceholderDialog,
                    onOpenSettings = resolvedViewModel::onOpenSettings,
                    onGameClick = resolvedViewModel::onOpenGameDetail
                )
            }
            AppDestination.Settings -> {
                SettingsScreen(
                    themeMode = uiState.themeMode,
                    onThemeModeSelected = resolvedViewModel::onThemeModeSelected,
                    onNavigateBack = resolvedViewModel::onNavigateHome
                )
            }
            is AppDestination.GameDetail -> {
                val game = resolvedViewModel.findGameMetadata(destination.gameId)
                if (game != null) {
                    GameDetailScreen(
                        game = game,
                        onNavigateBack = resolvedViewModel::onNavigateHome
                    )
                } else {
                    HomeScreen(
                        uiState = uiState,
                        onCreateRoomClick = resolvedViewModel::onCreateRoomClicked,
                        onJoinRoomClick = resolvedViewModel::onJoinRoomClicked,
                        onDismissPlaceholderDialog = resolvedViewModel::onDismissPlaceholderDialog,
                        onOpenSettings = resolvedViewModel::onOpenSettings,
                        onGameClick = resolvedViewModel::onOpenGameDetail
                    )
                }
            }
        }
    }
}
