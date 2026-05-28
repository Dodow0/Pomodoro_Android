package com.codex.pomodoro

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.codex.pomodoro.ui.screens.CategoriesScreen
import com.codex.pomodoro.ui.screens.HomeScreen
import com.codex.pomodoro.ui.screens.StatsScreen
import com.codex.pomodoro.ui.screens.SyncScreen
import com.codex.pomodoro.ui.theme.PomodoroColors
import com.codex.pomodoro.ui.theme.PomodoroTheme
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingNotificationReadyAction: (() -> Unit)? = null
    private var hasAskedTimerNotificationPermission = false
    private var isTimerRunningForPictureInPicture = false
    private var isPictureInPictureEnabled = false
    private var isInPictureInPictureUi by mutableStateOf(false)
    private lateinit var container: AppContainer

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            pendingNotificationReadyAction?.invoke()
        }
        pendingNotificationReadyAction = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        container = (application as PomodoroApplication).container
        lifecycleScope.launch {
            container.repository.ensureDefaultCategories()
        }
        lifecycleScope.launch {
            container.preferencesManager.timerNotificationPermissionAsked.collect {
                hasAskedTimerNotificationPermission = it
            }
        }
        lifecycleScope.launch {
            container.preferencesManager.timerSession.collect { session ->
                isTimerRunningForPictureInPicture = session.isRunning && session.hasCategory
            }
        }
        lifecycleScope.launch {
            container.preferencesManager.pictureInPictureEnabled.collect {
                isPictureInPictureEnabled = it
            }
        }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (enterTimerPictureInPictureIfAvailable()) return
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            },
        )
        setContent {
            val darkTheme by container.preferencesManager.darkThemeEnabled
                .collectAsStateWithLifecycle(initialValue = false)
            PomodoroTheme(darkTheme = darkTheme) {
                SyncSystemBars(darkTheme = darkTheme)
                PomodoroApp(
                    container = container,
                    onRequestTimerNotificationPermission = ::requestTimerNotificationPermission,
                    onEnterPictureInPicture = ::enterTimerPictureInPictureIfAvailable,
                    isInPictureInPicture = isInPictureInPictureUi,
                )
            }
        }
    }

    private fun requestTimerNotificationPermission(onReady: () -> Unit) {
        if (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            onReady()
            return
        }

        if (hasAskedTimerNotificationPermission) {
            return
        }

        hasAskedTimerNotificationPermission = true
        lifecycleScope.launch {
            container.preferencesManager.setTimerNotificationPermissionAsked(true)
        }
        pendingNotificationReadyAction = onReady
        requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onUserLeaveHint() {
        enterTimerPictureInPictureIfAvailable()
        super.onUserLeaveHint()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPictureInPictureUi = isInPictureInPictureMode
    }

    private fun enterTimerPictureInPictureIfAvailable(requireEnabledPreference: Boolean = true): Boolean {
        if (!canUsePictureInPicture()) return false
        if (
            (requireEnabledPreference && !isPictureInPictureEnabled) ||
            !isTimerRunningForPictureInPicture ||
            isInPictureInPictureMode
        ) {
            return false
        }

        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(1, 1))
            .build()
        return enterPictureInPictureMode(params)
    }

    private fun canUsePictureInPicture(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
}

@Composable
private fun MainActivity.SyncSystemBars(darkTheme: Boolean) {
    val barColor = if (darkTheme) {
        PomodoroColors.DarkBackground
    } else {
        PomodoroColors.LightBackground
    }

    SideEffect {
        window.statusBarColor = barColor.toArgb()
        window.navigationBarColor = barColor.toArgb()

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}

@Composable
private fun PomodoroApp(
    container: AppContainer,
    onRequestTimerNotificationPermission: (() -> Unit) -> Unit,
    onEnterPictureInPicture: (Boolean) -> Boolean,
    isInPictureInPicture: Boolean,
) {
    val navController = rememberNavController()
    val routes = listOf(
        AppRoute.Home,
        AppRoute.Stats,
        AppRoute.Categories,
        AppRoute.Sync,
    )
    val darkTheme by container.preferencesManager.darkThemeEnabled
        .collectAsStateWithLifecycle(initialValue = false)
    val pictureInPictureEnabled by container.preferencesManager.pictureInPictureEnabled
        .collectAsStateWithLifecycle(initialValue = false)
    val timerSession by container.preferencesManager.timerSession
        .collectAsStateWithLifecycle(initialValue = com.codex.pomodoro.data.preferences.TimerSession())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val canUsePictureInPicture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    val backStackEntry = navController.currentBackStackEntryAsState().value
    val currentDestination = backStackEntry?.destination
    val isFocusingOnTimer = currentDestination?.hierarchy?.any { it.route == AppRoute.Home.route } == true &&
        (timerSession.isRunning || timerSession.elapsed > 0)

    if (isInPictureInPicture) {
        HomeScreen(
            container = container,
            onRequestTimerNotificationPermission = onRequestTimerNotificationPermission,
            darkTheme = darkTheme,
            isInPictureInPicture = true,
        )
        return
    }

    Scaffold(
        bottomBar = {
            if (!isInPictureInPicture) {
                PwaBottomBar(
                    routes = routes,
                    currentDestinationRoute = currentDestination?.route,
                    darkTheme = darkTheme,
                    isFocusingOnTimer = isFocusingOnTimer,
                    onNavigate = { route ->
                        navController.navigate(route.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!isInPictureInPicture) {
                GlobalActionButtons(
                    darkTheme = darkTheme,
                    pictureInPictureEnabled = pictureInPictureEnabled,
                    canUsePictureInPicture = canUsePictureInPicture,
                    isFocusingOnTimer = isFocusingOnTimer,
                    onToggleTheme = {
                        scope.launch {
                            container.preferencesManager.setDarkThemeEnabled(!darkTheme)
                        }
                    },
                    onTogglePictureInPicture = {
                        val nextEnabled = !pictureInPictureEnabled
                        scope.launch {
                            container.preferencesManager.setPictureInPictureEnabled(nextEnabled)
                        }
                        if (nextEnabled && timerSession.isRunning) {
                            onEnterPictureInPicture(false)
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoute.Home.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            composable(AppRoute.Home.route) {
                HomeScreen(
                    container = container,
                    onRequestTimerNotificationPermission = onRequestTimerNotificationPermission,
                    darkTheme = darkTheme,
                    isInPictureInPicture = false,
                )
            }
            composable(AppRoute.Stats.route) {
                StatsScreen(container = container)
            }
            composable(AppRoute.Categories.route) {
                CategoriesScreen(container = container)
            }
            composable(AppRoute.Sync.route) {
                SyncScreen(container = container)
            }
        }
    }
}

@Composable
private fun PwaBottomBar(
    routes: List<AppRoute>,
    currentDestinationRoute: String?,
    darkTheme: Boolean,
    isFocusingOnTimer: Boolean,
    onNavigate: (AppRoute) -> Unit,
) {
    val navBackground = when {
        isFocusingOnTimer && darkTheme -> PomodoroColors.FocusDarkBackground
        isFocusingOnTimer -> PomodoroColors.FocusLightBackground
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        isFocusingOnTimer && darkTheme -> PomodoroColors.DarkPrimary.copy(alpha = 0.08f)
        isFocusingOnTimer -> PomodoroColors.FocusLightForeground.copy(alpha = 0.06f)
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = navBackground,
        border = BorderStroke(0.5.dp, borderColor.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            routes.forEach { route ->
                val selected = currentDestinationRoute == route.route
                PwaNavItem(
                    route = route,
                    selected = selected,
                    isFocusingOnTimer = isFocusingOnTimer,
                    darkTheme = darkTheme,
                    onClick = { onNavigate(route) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun GlobalActionButtons(
    darkTheme: Boolean,
    pictureInPictureEnabled: Boolean,
    canUsePictureInPicture: Boolean,
    isFocusingOnTimer: Boolean,
    onToggleTheme: () -> Unit,
    onTogglePictureInPicture: () -> Unit,
) {
    val borderColor = if (isFocusingOnTimer) {
        if (darkTheme) {
            PomodoroColors.FocusDarkForeground.copy(alpha = 0.22f)
        } else {
            PomodoroColors.FocusLightForeground.copy(alpha = 0.16f)
        }
    } else {
        MaterialTheme.colorScheme.outline
    }
    val containerColor = if (isFocusingOnTimer && darkTheme) {
        PomodoroColors.FocusDarkForeground.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isFocusingOnTimer && darkTheme) {
        PomodoroColors.FocusDarkForeground.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundActionButton(
            icon = R.drawable.ic_lucide_picture_in_picture_2,
            contentDescription = if (pictureInPictureEnabled) "关闭画中画" else "开启画中画",
            enabled = canUsePictureInPicture,
            selected = pictureInPictureEnabled,
            containerColor = containerColor,
            contentColor = contentColor,
            borderColor = borderColor,
            onClick = onTogglePictureInPicture,
        )
        RoundActionButton(
            icon = if (darkTheme) R.drawable.ic_lucide_sun else R.drawable.ic_lucide_moon,
            contentDescription = if (darkTheme) "切换浅色模式" else "切换深色模式",
            enabled = true,
            selected = false,
            containerColor = containerColor,
            contentColor = contentColor,
            borderColor = borderColor,
            onClick = onToggleTheme,
        )
    }
}

@Composable
private fun RoundActionButton(
    icon: Int,
    contentDescription: String,
    enabled: Boolean,
    selected: Boolean,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(44.dp)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = CircleShape,
                ambientColor = Color(0x05000000),
                spotColor = Color(0x0D000000),
            )
            .clickable(enabled = enabled, onClick = onClick),
        color = if (selected) contentColor.copy(alpha = 0.12f) else containerColor,
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.32f),
        shape = CircleShape,
        border = BorderStroke(
            0.5.dp,
            borderColor.copy(alpha = if (selected) 0.72f else 0.6f),
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun PwaNavItem(
    route: AppRoute,
    selected: Boolean,
    isFocusingOnTimer: Boolean,
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = when {
        isFocusingOnTimer && darkTheme -> PomodoroColors.DarkPrimary.copy(alpha = 0.68f)
        isFocusingOnTimer -> PomodoroColors.FocusLightForeground.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.primary
    }
    val inactiveColor = when {
        isFocusingOnTimer && darkTheme -> PomodoroColors.DarkPrimary.copy(alpha = 0.32f)
        isFocusingOnTimer -> PomodoroColors.FocusLightForeground.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor = if (selected) activeColor else inactiveColor

    Box(
        modifier = modifier
            .height(64.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 0.dp)
                    .width(42.dp)
                    .height(3.dp)
                    .background(activeColor, androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                painter = painterResource(route.icon),
                contentDescription = route.label,
                tint = contentColor,
                modifier = Modifier
                    .size(22.dp)
                    .scale(if (selected) 1.1f else 1f),
            )
            Text(
                route.label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private sealed class AppRoute(
    val route: String,
    val label: String,
    @DrawableRes val icon: Int,
) {
    data object Home : AppRoute("home", "计时", R.drawable.ic_lucide_timer)
    data object Stats : AppRoute("stats", "统计", R.drawable.ic_lucide_chart_column)
    data object Categories : AppRoute("categories", "分类", R.drawable.ic_lucide_tags)
    data object Sync : AppRoute("sync", "数据", R.drawable.ic_lucide_database)
}
