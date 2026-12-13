package app.ntv.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.ntv.player.core.model.Settings
import app.ntv.player.ui.components.WORDMARK_RATIO
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvTheme
import app.ntv.player.ui.screens.DetailsScreen
import app.ntv.player.ui.screens.LibraryScreen
import app.ntv.player.ui.screens.MainScreen
import app.ntv.player.ui.screens.PlayerScreen
import app.ntv.player.ui.screens.ProfilesScreen
import app.ntv.player.ui.screens.SearchScreen
import app.ntv.player.ui.screens.SettingsScreen
import app.ntv.player.ui.screens.SetupScreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable

@Serializable object SetupRoute
@Serializable object ProfilesRoute
@Serializable object MainRoute
@Serializable data class MoviesRoute(val categoryId: String? = null)
@Serializable data class SeriesRoute(val categoryId: String? = null)
@Serializable data class MovieDetailRoute(val id: String)
@Serializable data class SeriesDetailRoute(val id: String)
@Serializable data class PlayerRoute(val kind: String, val id: String, val episodeId: String? = null)
@Serializable object SearchRoute
@Serializable object SettingsRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val container = (application as NtvApp).container
            val settings by container.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings())
            NtvTheme(fontScale = settings.fontScale) {
                NtvRoot()
            }
        }
    }
}

class RootViewModel(container: AppContainer) : ViewModel() {
    val startRoute: StateFlow<Any?> = combine(
        container.prefs.playlist,
        container.prefs.activeProfileId,
    ) { playlist, profileId ->
        when {
            playlist == null -> SetupRoute
            profileId == null -> ProfilesRoute
            else -> MainRoute
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@Composable
fun NtvRoot() {
    val vm: RootViewModel = ntvViewModel { RootViewModel(it) }
    val start by vm.startRoute.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val current = start
    if (current == null) {
        Box(Modifier.fillMaxSize().background(NtvBackground), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.ntv_wordmark_cor),
                contentDescription = "NTV",
                modifier = Modifier.height(52.dp).aspectRatio(WORDMARK_RATIO),
            )
        }
        return
    }
    NavHost(navController = nav, startDestination = current) {
        composable<SetupRoute> {
            SetupScreen(onSaved = {
                nav.navigate(ProfilesRoute) { popUpTo<SetupRoute> { inclusive = true } }
            })
        }
        composable<ProfilesRoute> {
            ProfilesScreen(onSelected = {
                nav.navigate(MainRoute) { popUpTo(0) { inclusive = true } }
            })
        }
        composable<MainRoute> {
            MainScreen(
                onChannel = { nav.navigate(PlayerRoute("live", it)) },
                onMovie = { nav.navigate(MovieDetailRoute(it)) },
                onSeries = { nav.navigate(SeriesDetailRoute(it)) },
                onPlayMovie = { nav.navigate(PlayerRoute("movie", it)) },
                onContinue = { kind, id, ep -> nav.navigate(PlayerRoute(kind, id, ep)) },
                onSeeAllMovies = { nav.navigate(MoviesRoute(it)) },
                onSeeAllSeries = { nav.navigate(SeriesRoute(it)) },
                onSearch = { nav.navigate(SearchRoute) },
                onSettings = { nav.navigate(SettingsRoute) },
                onProfiles = { nav.navigate(ProfilesRoute) },
            )
        }
        composable<MoviesRoute> { entry ->
            val route = entry.toRoute<MoviesRoute>()
            LibraryScreen(
                kind = "movie",
                initialCategoryId = route.categoryId,
                onOpen = { nav.navigate(MovieDetailRoute(it)) },
                onBack = { nav.popBackStack() },
            )
        }
        composable<SeriesRoute> { entry ->
            val route = entry.toRoute<SeriesRoute>()
            LibraryScreen(
                kind = "series",
                initialCategoryId = route.categoryId,
                onOpen = { nav.navigate(SeriesDetailRoute(it)) },
                onBack = { nav.popBackStack() },
            )
        }
        composable<MovieDetailRoute> { entry ->
            val route = entry.toRoute<MovieDetailRoute>()
            DetailsScreen(
                kind = "movie",
                id = route.id,
                onPlay = { ep -> nav.navigate(PlayerRoute("movie", route.id, ep)) },
                onBack = { nav.popBackStack() },
            )
        }
        composable<SeriesDetailRoute> { entry ->
            val route = entry.toRoute<SeriesDetailRoute>()
            DetailsScreen(
                kind = "series",
                id = route.id,
                onPlay = { ep -> nav.navigate(PlayerRoute("series", route.id, ep)) },
                onBack = { nav.popBackStack() },
            )
        }
        composable<PlayerRoute> { entry ->
            val route = entry.toRoute<PlayerRoute>()
            PlayerScreen(route = route, onBack = { nav.popBackStack() })
        }
        composable<SearchRoute> {
            SearchScreen(
                onChannel = { nav.navigate(PlayerRoute("live", it)) },
                onMovie = { nav.navigate(MovieDetailRoute(it)) },
                onSeries = { nav.navigate(SeriesDetailRoute(it)) },
                onBack = { nav.popBackStack() },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onPlaylistRemoved = {
                    nav.navigate(SetupRoute) { popUpTo(0) { inclusive = true } }
                },
            )
        }
    }
}