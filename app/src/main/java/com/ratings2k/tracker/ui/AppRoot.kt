package com.ratings2k.tracker.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ratings2k.tracker.App
import com.ratings2k.tracker.data.Era
import com.ratings2k.tracker.ui.screens.HomeScreen
import com.ratings2k.tracker.ui.screens.MoversScreen
import com.ratings2k.tracker.ui.screens.PlayerScreen
import com.ratings2k.tracker.ui.screens.ScheduleScreen
import com.ratings2k.tracker.ui.screens.SearchScreen
import com.ratings2k.tracker.ui.screens.SettingsScreen
import com.ratings2k.tracker.ui.screens.TopScreen
import com.ratings2k.tracker.ui.theme.Palette
import kotlinx.coroutines.flow.MutableStateFlow

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "בית", Icons.Filled.Home),
    Tab("top", "טופ 100", Icons.Filled.EmojiEvents),
    Tab("schedule", "עדכונים", Icons.Filled.CalendarMonth),
    Tab("search", "חיפוש", Icons.Filled.Search),
    Tab("settings", "הגדרות", Icons.Filled.Settings),
)

@Composable
fun AppRoot(app: App, pendingUpdate: MutableStateFlow<String?>) {
    val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(app))
    val nav = rememberNavController()
    val pending by pendingUpdate.collectAsState()
    LaunchedEffect(pending) {
        pending?.let {
            vm.refresh()
            nav.navigate("movers/$it")
            pendingUpdate.value = null
        }
    }
    val photos by app.repository.photos.collectAsState(initial = emptyMap())
    val back by nav.currentBackStackEntryAsState()
    val current = back?.destination?.route

    val openMovers: (String) -> Unit = { nav.navigate("movers/$it") }
    val openPlayer: (Era, String) -> Unit = { era, id -> nav.navigate("player/${era.key}/$id") }

    androidx.compose.runtime.CompositionLocalProvider(
        com.ratings2k.tracker.ui.components.LocalPhotos provides photos,
    ) {
    com.ratings2k.tracker.ui.components.UpdateDialog(vm)
    Scaffold(
        containerColor = Palette.Background,
        bottomBar = {
            NavigationBar(containerColor = Palette.Surface) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = current == t.route,
                        onClick = {
                            nav.navigate(t.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Palette.Accent, selectedTextColor = Palette.Accent,
                            indicatorColor = Palette.SurfaceHigh,
                            unselectedIconColor = Palette.TextDim, unselectedTextColor = Palette.TextDim,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm, openMovers) }
            composable("top") { TopScreen(vm, openPlayer) }
            composable("schedule") { ScheduleScreen(vm, openMovers) }
            composable("search") { SearchScreen(vm, openPlayer) }
            composable("settings") { SettingsScreen(vm) }
            composable("movers/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                MoversScreen(vm, it.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, openPlayer)
            }
            composable(
                "player/{era}/{id}",
                arguments = listOf(navArgument("era") { type = NavType.StringType },
                    navArgument("id") { type = NavType.StringType }),
            ) {
                PlayerScreen(vm, Era.of(it.arguments?.getString("era").orEmpty()),
                    it.arguments?.getString("id").orEmpty(), { nav.popBackStack() })
            }
        }
    } }
}
