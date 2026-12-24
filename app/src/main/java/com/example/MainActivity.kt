package com.example

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.service.PrivacyTileService
import com.example.ui.MainViewModel
import com.example.ui.screens.BlurZonesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.Appearance
import com.example.ui.theme.AppearanceStore
import com.example.ui.theme.isDark
import com.example.ui.theme.PrivacyScreenTheme

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_BLUR_ZONES = "blur_zones"
private const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val AppDestinations = listOf(
    NavDestination(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Lock,
        unselectedIcon = Icons.Outlined.Lock,
        testTag = "nav_dashboard"
    ),
    NavDestination(
        route = ROUTE_BLUR_ZONES,
        labelRes = R.string.nav_blur_zones,
        selectedIcon = Icons.Rounded.BlurOn,
        unselectedIcon = Icons.Outlined.BlurOn,
        testTag = "nav_blur_zones"
    ),
    NavDestination(
        route = ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appearanceStore = AppearanceStore.get(this)
        setContent {
            val appearance by appearanceStore.appearance.collectAsStateWithLifecycle()
            val dark = appearance.isDark()
            // The bars follow the theme picked in the app, which can differ from the system's.
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            PrivacyScreenTheme(appearance) {
                PrivacyScreenApp(appearance, appearanceStore)
            }
        }
    }
}

@Composable
private fun PrivacyScreenApp(
    appearance: Appearance,
    appearanceStore: AppearanceStore,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    // Refresh permissions every time user returns from Android Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshCapabilities()
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    val openAccessibilitySettings: () -> Unit = {
        runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            .onFailure { viewModel.postMessage("تنظیمات دسترس‌پذیری در این گوشی باز نشد.") }
    }

    val openAppInfo: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
            .onFailure { viewModel.postMessage("صفحه‌ی اطلاعات برنامه باز نشد.") }
    }

    val tileLabel = stringResource(R.string.qs_tile_label)
    val requestAddQuickTile: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val statusBarManager = context.getSystemService(StatusBarManager::class.java)
            if (statusBarManager != null) {
                statusBarManager.requestAddTileService(
                    ComponentName(context, PrivacyTileService::class.java),
                    tileLabel,
                    Icon.createWithResource(context, R.drawable.ic_qs_privacy_lock),
                    ContextCompat.getMainExecutor(context)
                ) { resultCode ->
                    when (resultCode) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                            viewModel.postMessage("تایل Privacy Screen به کنترل سنتر اضافه شد!")
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                            viewModel.postMessage("تایل Privacy Screen قبلاً در کنترل سنتر وجود دارد.")
                        else ->
                            viewModel.postMessage("می‌توانید از قسمت ویرایش کنترل سنتر، تایل Privacy Screen را اضافه کنید.")
                    }
                }
            }
        } else {
            viewModel.postMessage("نوار کنترل سنتر را پایین بکشید، دکمه ویرایش را بزنید و تایل Privacy Screen را اضافه کنید.")
        }
    }

    val openSecuritySettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_SECURITY_SETTINGS)
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row {
            if (useNavigationRail) {
                WideNavigationRail {
                    AppDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        WideNavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(dest.route) },
                            icon = { NavIcon(dest, selected) },
                            label = { Text(stringResource(dest.labelRes)) },
                            railExpanded = false,
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                // Each screen handles the top inset itself, so content can scroll under the bar.
                contentWindowInsets = WindowInsets(0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        ShortNavigationBar {
                            AppDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                ShortNavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = { NavIcon(dest, selected) },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                val motion = MaterialTheme.motionScheme
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    enterTransition = {
                        fadeIn(motion.defaultEffectsSpec()) +
                            scaleIn(motion.defaultSpatialSpec(), initialScale = 0.94f)
                    },
                    exitTransition = { fadeOut(motion.fastEffectsSpec()) }
                ) {
                    composable(ROUTE_DASHBOARD) {
                        HomeScreen(
                            uiState = uiState,
                            onActivateShield = viewModel::activateShield,
                            onUnlockShield = viewModel::requestUnlock,
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onOpenAppInfo = openAppInfo,
                            onRequestAddQuickTile = requestAddQuickTile,
                            onOpenSecuritySettings = openSecuritySettings,
                            onSelectTimeout = viewModel::setTimeoutOption,
                            onChangeCustomMinutes = viewModel::setCustomTimeoutMinutes,
                            onSelectBlurMode = viewModel::setBlurMode,
                            onOpenBlurZonesStudio = { navigateTo(ROUTE_BLUR_ZONES) },
                            contentPadding = innerPadding
                        )
                    }

                    composable(ROUTE_BLUR_ZONES) {
                        BlurZonesScreen(
                            uiState = uiState,
                            onSelectBlurMode = viewModel::setBlurMode,
                            onBlurIntensityChange = viewModel::setBlurIntensity,
                            onFrostOpacityChange = viewModel::setFrostOpacity,
                            onAddRegion = { viewModel.addBlurRegion() },
                            onUpdateRegion = viewModel::updateBlurRegion,
                            onToggleRegion = viewModel::toggleBlurRegion,
                            onDeleteRegion = viewModel::deleteBlurRegion,
                            onApplyPreset = viewModel::applyRegionPreset,
                            contentPadding = innerPadding
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            appearance = appearance,
                            onSelectThemeMode = appearanceStore::setThemeMode,
                            onToggleWallpaperColors = appearanceStore::setUseWallpaperColors,
                            onSelectUnlockTrigger = viewModel::setUnlockTrigger,
                            onToggleSeamlessBiometric = viewModel::setSeamlessBiometric,
                            onToggleStealthIndicator = viewModel::setStealthIndicator,
                            onSaveCustomPin = viewModel::saveCustomPin,
                            onClearCustomPin = viewModel::clearCustomPin,
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onOpenSecuritySettings = openSecuritySettings,
                            contentPadding = innerPadding
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavIcon(destination: NavDestination, selected: Boolean) {
    // The label next to it already names the destination.
    Icon(
        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
        contentDescription = null
    )
}
