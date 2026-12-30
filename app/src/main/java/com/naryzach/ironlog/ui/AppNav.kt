package com.naryzach.ironlog.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.exercises.ExerciseDetailScreen
import com.naryzach.ironlog.ui.exercises.ExerciseEditScreen
import com.naryzach.ironlog.ui.exercises.ExercisesScreen
import com.naryzach.ironlog.ui.history.HistoryScreen
import com.naryzach.ironlog.ui.home.HomeScreen
import com.naryzach.ironlog.ui.home.RoutineEditScreen
import com.naryzach.ironlog.ui.home.StartSheet
import com.naryzach.ironlog.ui.settings.AppearanceScreen
import com.naryzach.ironlog.ui.settings.BackupScreen
import com.naryzach.ironlog.ui.settings.DataScreen
import com.naryzach.ironlog.ui.settings.EquipmentScreen
import com.naryzach.ironlog.ui.settings.ProgramEditScreen
import com.naryzach.ironlog.ui.settings.ProgramsScreen
import com.naryzach.ironlog.ui.settings.SettingsScreen
import com.naryzach.ironlog.ui.settings.StatsSettingsScreen
import com.naryzach.ironlog.ui.settings.WorkoutSettingsScreen
import com.naryzach.ironlog.ui.stats.ExerciseSessionsScreen
import com.naryzach.ironlog.ui.stats.ExerciseStatsScreen
import com.naryzach.ironlog.ui.stats.StatsScreen
import com.naryzach.ironlog.ui.workout.WorkoutScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val EXERCISES = "exercises"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val WORKOUT = "workout/{id}"
    const val EXERCISE = "exercise/{id}"
    const val EXERCISE_EDIT = "exercise_edit?id={id}"
    const val EXERCISE_STATS = "exercise_stats/{id}"
    const val EXERCISE_SESSIONS = "exercise_sessions/{id}"
    const val ROUTINE_EDIT = "routine_edit?id={id}"
    const val EQUIPMENT = "equipment"
    const val PROGRAMS = "programs"
    const val PROGRAM_EDIT = "program_edit?id={id}"
    const val WORKOUT_SETTINGS = "workout_settings"
    const val STATS_SETTINGS = "stats_settings"
    const val DATA = "data"
    const val BACKUP = "backup"
    const val APPEARANCE = "appearance"

    fun workout(id: String) = "workout/$id"
    fun exercise(id: String) = "exercise/$id"
    fun exerciseEdit(id: String? = null) = if (id == null) "exercise_edit" else "exercise_edit?id=$id"
    fun exerciseStats(id: String) = "exercise_stats/$id"
    fun exerciseSessions(id: String) = "exercise_sessions/$id"
    fun routineEdit(id: String? = null) = if (id == null) "routine_edit" else "routine_edit?id=$id"
    fun programEdit(id: String? = null) = if (id == null) "program_edit" else "program_edit?id=$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

/** Two tabs, the raised start button, then two more tabs. */
private val tabs = listOf(
    Tab(Routes.HOME, "Today", Icons.Filled.Today),
    Tab(Routes.HISTORY, "History", Icons.Filled.History),
    Tab(Routes.STATS, "Stats", Icons.AutoMirrored.Filled.ShowChart),
    Tab(Routes.SETTINGS, "More", Icons.Filled.MoreHoriz),
)

/*
 * Navigation Compose's defaults are a 700 ms crossfade, which is what made every tap feel sluggish.
 * Tab to tab is a quick fade with no exit animation; opening a detail screen is a short slide, and
 * going back is a short fade, so the screen you're returning to is usable almost immediately.
 */
private const val TAB_FADE_MS = 90
private const val PUSH_MS = 170
private const val POP_MS = 140

private fun isTab(route: String?) = tabs.any { it.route == route }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    isTab(initialState.destination.route) && isTab(targetState.destination.route)

private val navEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (betweenTabs()) fadeIn(tween(TAB_FADE_MS))
    else slideInHorizontally(tween(PUSH_MS, easing = FastOutSlowInEasing)) { it / 6 } + fadeIn(tween(PUSH_MS))
}
private val navExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (betweenTabs()) ExitTransition.None else fadeOut(tween(PUSH_MS / 2))
}
private val navPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    fadeIn(tween(POP_MS))
}
private val navPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(tween(POP_MS, easing = FastOutSlowInEasing)) { it / 6 } + fadeOut(tween(POP_MS))
}

private fun NavHostController.goToTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** The raised center button: starts a workout from anywhere, or resumes the one in progress. */
@Composable
private fun StartButton(inProgress: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val ring = MaterialTheme.colorScheme.surfaceContainer
    val circleSize = 60.dp

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = if (inProgress) "Resume workout" else "Start workout" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .drawBehind {
                    val r = size.width * 0.78f
                    val c = Offset(size.width / 2f, size.height / 2f + 4.dp.toPx())
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent),
                            center = c,
                            radius = r,
                        ),
                        radius = r,
                        center = c,
                    )
                }
                .background(ring, CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (inProgress) Icons.Filled.FitnessCenter else Icons.Filled.Add,
                contentDescription = null,
                tint = onPrimary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (inProgress) "Resume" else "Start",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (inProgress) primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

private fun NavHostController.openWorkout(id: String) {
    val existing = runCatching { getBackStackEntry(Routes.WORKOUT) }.getOrNull()
    if (existing != null && existing.arguments?.getString("id") == id) {
        popBackStack(Routes.WORKOUT, inclusive = false)
    } else {
        navigate(Routes.workout(id)) { launchSingleTop = true }
    }
}

@Composable
fun AppNav(openWorkout: StateFlow<String?>, onOpenHandled: () -> Unit) {
    val nav = rememberNavController()
    // a tap on the workout notification asks for that workout
    val requested by openWorkout.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        val id = requested ?: return@LaunchedEffect
        nav.openWorkout(id)
        onOpenHandled()
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val c = container()
    val active by c.workouts.activeWorkout.collectAsStateWithLifecycle(initialValue = null)
    val onTab = tabs.any { it.route == route }
    var showStart by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
            Column {
                val a = active
                // On the tab screens the raised button (and the Today card) already offer "resume".
                if (a != null && route != Routes.WORKOUT && !onTab) {
                    val now by produceState(System.currentTimeMillis()) { while (true) { value = System.currentTimeMillis(); delay(1000) } }
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().clickable { nav.openWorkout(a.id) }) {
                        // the bar's own color runs behind the system bar; the text and button stay clear of the gesture pill
                        Row(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${a.name} · ${Fmt.duration(now - a.startedAt)}", Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold,
                            )
                            TextButton({ nav.openWorkout(a.id) }) { Text("Resume") }
                        }
                    }
                }
                if (onTab) NavigationBar {
                    tabs.forEachIndexed { i, tab ->
                        if (i == 2) Spacer(Modifier.weight(1f)) // the raised start button sits in this gap
                        NavigationBarItem(
                            selected = entry?.destination?.route == tab.route,
                            onClick = { nav.goToTab(tab.route) },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (showStart) StartSheet(
            onDismiss = { showStart = false },
            onOpenWorkout = { nav.navigate(Routes.workout(it)) },
            onNewRoutine = { nav.navigate(Routes.routineEdit()) },
            onEditRoutine = { nav.navigate(Routes.routineEdit(it)) },
        )
        NavHost(
            nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit,
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenWorkout = { nav.navigate(Routes.workout(it)) },
                    onEditRoutine = { nav.navigate(Routes.routineEdit(it)) },
                )
            }
            composable(Routes.HISTORY) { HistoryScreen(onOpen = { nav.navigate(Routes.workout(it)) }) }
            composable(Routes.EXERCISES) {
                ExercisesScreen(
                    onBack = { nav.popBackStack() },
                    onOpen = { nav.navigate(Routes.exercise(it)) },
                    onCreate = { nav.navigate(Routes.exerciseEdit()) },
                )
            }
            composable(Routes.STATS) {
                StatsScreen(
                    onOpenExercise = { nav.navigate(Routes.exerciseStats(it)) },
                    onEditRoutine = { nav.navigate(Routes.routineEdit(it)) },
                    onOpenWorkout = { nav.navigate(Routes.workout(it)) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onExercises = { nav.navigate(Routes.EXERCISES) },
                    onPrograms = { nav.navigate(Routes.PROGRAMS) },
                    onWorkoutSettings = { nav.navigate(Routes.WORKOUT_SETTINGS) },
                    onStatsSettings = { nav.navigate(Routes.STATS_SETTINGS) },
                    onEquipment = { nav.navigate(Routes.EQUIPMENT) },
                    onData = { nav.navigate(Routes.DATA) },
                    onBackup = { nav.navigate(Routes.BACKUP) },
                    onAppearance = { nav.navigate(Routes.APPEARANCE) },
                )
            }

            composable(Routes.WORKOUT, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                val id = e.arguments?.getString("id").orEmpty()
                WorkoutScreen(
                    workoutId = id,
                    onBack = { nav.popBackStack() },
                    onOpenExercise = { nav.navigate(Routes.exercise(it)) },
                    onCreateExercise = { nav.navigate(Routes.exerciseEdit()) },
                    onEditEquipment = { nav.navigate(Routes.EQUIPMENT) },
                    onFinished = { done -> nav.navigate(Routes.workout(done)) { popUpTo(Routes.WORKOUT) { inclusive = true } } },
                    onOpenWorkout = { other -> nav.navigate(Routes.workout(other)) { popUpTo(Routes.WORKOUT) { inclusive = true } } },
                    onRoutineSaved = { nav.navigate(Routes.routineEdit(it)) },
                )
            }
            composable(Routes.EXERCISE, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                ExerciseDetailScreen(
                    exerciseId = e.arguments?.getString("id").orEmpty(),
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(Routes.exerciseEdit(it)) },
                    onAddedToWorkout = { nav.openWorkout(it) },
                    onOpenSessions = { nav.navigate(Routes.exerciseSessions(it)) },
                    onOpenWorkout = { nav.openWorkout(it) },
                )
            }
            composable(
                Routes.EXERCISE_EDIT,
                listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { e ->
                ExerciseEditScreen(exerciseId = e.arguments?.getString("id"), onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
            }
            composable(Routes.EXERCISE_STATS, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                val id = e.arguments?.getString("id").orEmpty()
                ExerciseStatsScreen(
                    id,
                    onBack = { nav.popBackStack() },
                    onOpenAbout = { nav.navigate(Routes.exercise(id)) },
                    onOpenSessions = { nav.navigate(Routes.exerciseSessions(id)) },
                    onOpenWorkout = { nav.navigate(Routes.workout(it)) },
                )
            }
            composable(Routes.EXERCISE_SESSIONS, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                ExerciseSessionsScreen(
                    e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                    onOpenWorkout = { nav.navigate(Routes.workout(it)) },
                )
            }
            composable(
                Routes.ROUTINE_EDIT,
                listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { e ->
                RoutineEditScreen(e.arguments?.getString("id"), onBack = { nav.popBackStack() }, onCreateExercise = { nav.navigate(Routes.exerciseEdit()) })
            }
            composable(Routes.EQUIPMENT) { EquipmentScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.PROGRAMS) {
                ProgramsScreen(
                    onBack = { nav.popBackStack() },
                    onNewProgram = { nav.navigate(Routes.programEdit()) },
                    onEditProgram = { nav.navigate(Routes.programEdit(it)) },
                )
            }
            composable(
                Routes.PROGRAM_EDIT,
                listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { e ->
                ProgramEditScreen(
                    programId = e.arguments?.getString("id"),
                    onBack = { nav.popBackStack() },
                    onCreateExercise = { nav.navigate(Routes.exerciseEdit()) },
                )
            }
            composable(Routes.WORKOUT_SETTINGS) { WorkoutSettingsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.STATS_SETTINGS) { StatsSettingsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.DATA) { DataScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.BACKUP) { BackupScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.APPEARANCE) { AppearanceScreen(onBack = { nav.popBackStack() }) }
        }
    }
    if (onTab) {
        StartButton(
            inProgress = active != null,
            onClick = { val a = active; if (a != null) nav.openWorkout(a.id) else showStart = true },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
}
