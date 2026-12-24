package ai.arena.agent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import ai.arena.agent.ui.AppViewModel
import ai.arena.agent.ui.screens.AgentScreen
import ai.arena.agent.ui.screens.ProjectsScreen
import ai.arena.agent.ui.screens.SettingsScreen
import ai.arena.agent.ui.screens.SkillsScreen
import ai.arena.agent.ui.screens.VoiceScreen
import ai.arena.agent.ui.theme.ArenaAgentTheme

sealed class Dest(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    data object Agent : Dest("agent", "Arena Agent", Icons.Default.Build)
    data object Projects : Dest("projects", "المشاريع", Icons.Default.Home)
    data object Skills : Dest("skills", "المهارات", Icons.Default.Star)
    data object Voice : Dest("voice", "الصوت", Icons.Default.Phone)
    data object Settings : Dest("settings", "الإعدادات", Icons.Default.Settings)
}

private val DESTINATIONS = listOf(Dest.Agent, Dest.Projects, Dest.Skills, Dest.Voice, Dest.Settings)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: AppViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            ArenaAgentTheme(themeMode = settings.themeMode) {
                ArenaAgentApp(vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArenaAgentApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                DESTINATIONS.forEach { dest ->
                    NavigationBarItem(
                        selected = current == dest.route,
                        onClick = {
                            if (current != dest.route) {
                                nav.navigate(dest.route) {
                                    popUpTo(Dest.Agent.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Dest.Agent.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Dest.Agent.route) { AgentScreen(vm) }
            composable(Dest.Projects.route) { ProjectsScreen(vm) }
            composable(Dest.Skills.route) { SkillsScreen(vm) }
            composable(Dest.Voice.route) { VoiceScreen(vm) }
            composable(Dest.Settings.route) { SettingsScreen(vm) }
        }
    }
}
