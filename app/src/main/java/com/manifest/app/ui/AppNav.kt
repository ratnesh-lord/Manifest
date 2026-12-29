package com.manifest.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.manifest.app.ui.coach.CoachScreen
import com.manifest.app.ui.goals.GoalDetail
import com.manifest.app.ui.goals.GoalsScreen
import com.manifest.app.ui.home.CreateScreen
import com.manifest.app.ui.home.HomeScreen
import com.manifest.app.ui.journal.EntryEditor
import com.manifest.app.ui.journal.GratitudeScreen
import com.manifest.app.ui.journal.JournalScreen
import com.manifest.app.ui.practice.AffirmationsScreen
import com.manifest.app.ui.practice.HabitsScreen
import com.manifest.app.ui.practice.Method369Screen
import com.manifest.app.ui.practice.VisualizeScreen
import com.manifest.app.ui.profile.ProfileScreen
import com.manifest.app.ui.vision.BoardEditor
import com.manifest.app.ui.vision.VisionScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Default.Home),
    Tab("vision", "Vision", Icons.Default.Dashboard),
    Tab("create", "Create", Icons.Default.AddCircle),
    Tab("journal", "Journal", Icons.Default.Book),
    Tab("profile", "Profile", Icons.Default.Person),
)

@Composable
fun AppNav(vm: AppViewModel) {
    val nav = rememberNavController()
    val current = nav.currentBackStackEntryAsState().value?.destination?.route
    val go: (String) -> Unit = { route -> nav.navigate(route) { launchSingleTop = true } }
    val back: () -> Unit = { nav.popBackStack() }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (tabs.any { it.route == current }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, "home", Modifier.padding(bottom = padding.calculateBottomPadding())) {
            composable("home") { HomeScreen(vm, go) }
            composable("vision") { VisionScreen(go) }
            composable("create") { CreateScreen(go) }
            composable("journal") { JournalScreen(vm, go) }
            composable("profile") { ProfileScreen(vm) }
            val idArg = listOf(navArgument("id") { type = NavType.LongType })
            composable("board/{id}", idArg) { BoardEditor(back) }
            composable("goals") { GoalsScreen(vm, go, back) }
            composable("goal/{id}", idArg) { GoalDetail(back) }
            composable("entry/{id}", idArg) { EntryEditor(vm, it.arguments?.getLong("id") ?: 0L, back) }
            composable("gratitude") { GratitudeScreen(vm, back) }
            composable("affirmations") { AffirmationsScreen(vm, back) }
            composable("369") { Method369Screen(vm, back) }
            composable("habits") { HabitsScreen(vm, back) }
            composable("visualize") { VisualizeScreen(vm, back) }
            composable("coach") { CoachScreen(back) }
        }
    }
}
