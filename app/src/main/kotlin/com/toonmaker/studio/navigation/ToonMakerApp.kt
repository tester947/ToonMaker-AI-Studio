package com.toonmaker.studio.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.toonmaker.core.ui.theme.ToonColors
import com.toonmaker.feature.aichat.AiChatRoute
import com.toonmaker.feature.animation.AnimationStudioRoute
import com.toonmaker.feature.assets.AssetsRoute
import com.toonmaker.feature.editor.EditorRoute
import com.toonmaker.feature.editor.export.ExportRoute
import com.toonmaker.feature.home.HomeRoute
import com.toonmaker.feature.profile.ProfileRoute
import com.toonmaker.feature.projects.ProjectsRoute

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home),
    PROJECTS("projects", "Projects", Icons.Filled.Folder),
    AI("ai?projectId={projectId}", "AI Studio", Icons.Filled.AutoAwesome),
    ASSETS("assets?tab={tab}", "Assets", Icons.Filled.Category),
    PROFILE("profile", "Profile", Icons.Filled.Person),
}

private object Routes {
    const val EDITOR = "editor/{projectId}?import={import}"
    const val EXPORT = "export/{projectId}"
    const val ANIMATION = "animation"

    fun editor(projectId: String, autoImport: String? = null) =
        "editor/$projectId" + (autoImport?.let { "?import=$it" } ?: "")

    fun export(projectId: String) = "export/$projectId"
    fun ai(projectId: String?) = "ai" + (projectId?.let { "?projectId=$it" } ?: "")
    fun assets(tab: String?) = "assets" + (tab?.let { "?tab=$it" } ?: "")
}

@Composable
fun ToonMakerApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = Tab.entries.any { it.route == currentRoute }

    Scaffold(
        containerColor = ToonColors.Night,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = ToonColors.Surface) {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navController.navigateToTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = ToonColors.Violet),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = Tab.HOME.route, modifier = Modifier.padding(padding)) {
            composable(Tab.HOME.route) {
                HomeRoute(
                    onOpenEditor = { id, autoImport -> navController.navigate(Routes.editor(id, autoImport)) },
                    onAiCreate = { navController.navigateToTab(Tab.AI) },
                    onAnimate = { navController.navigate(Routes.ANIMATION) },
                    onTemplates = { navController.navigate(Routes.assets("templates")) { launchSingleTop = true } },
                    onMyProjects = { navController.navigateToTab(Tab.PROJECTS) },
                    onUpgrade = { navController.navigateToTab(Tab.PROFILE) },
                )
            }
            composable(Tab.PROJECTS.route) {
                ProjectsRoute(onOpenProject = { navController.navigate(Routes.editor(it)) })
            }
            composable(
                Tab.AI.route,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) {
                AiChatRoute(onOpenEditor = { navController.navigate(Routes.editor(it)) })
            }
            composable(
                Tab.ASSETS.route,
                arguments = listOf(navArgument("tab") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                AssetsRoute(initialTab = entry.arguments?.getString("tab"))
            }
            composable(Tab.PROFILE.route) { ProfileRoute() }

            composable(
                Routes.EDITOR,
                arguments = listOf(
                    navArgument("projectId") { type = NavType.StringType },
                    navArgument("import") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                EditorRoute(
                    onBack = { navController.popBackStack() },
                    onExport = { navController.navigate(Routes.export(it)) },
                    onOpenAi = { navController.navigate(Routes.ai(it)) },
                    autoImport = entry.arguments?.getString("import"),
                )
            }
            composable(Routes.EXPORT, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) {
                ExportRoute(onBack = { navController.popBackStack() })
            }
            composable(Routes.ANIMATION) {
                AnimationStudioRoute(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun NavHostController.navigateToTab(tab: Tab) {
    val target = when (tab) {
        Tab.AI -> Routes.ai(null)
        Tab.ASSETS -> Routes.assets(null)
        else -> tab.route
    }
    navigate(target) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
