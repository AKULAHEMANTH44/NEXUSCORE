package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.CoreMode
import com.example.data.HudStage
import com.example.data.NexusRepository
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.ui.NexusViewModel
import com.example.ui.components.LiveNotificationBanner
import com.example.ui.components.StartupJarvisSplash
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ModulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreamScreen
import com.example.ui.theme.LocalNexusPalette
import com.example.ui.theme.NexusCoreTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private const val PREFS_NAME = "nexus_prefs"
private const val KEY_THEME_MODE = "theme_mode"

enum class NexusTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    CORE(R.string.nav_dashboard, Icons.Rounded.Hub, Icons.Outlined.Hub, "nav_core"),
    MODULES(R.string.nav_modules, Icons.Rounded.Memory, Icons.Outlined.Memory, "nav_modules"),
    ALERTS(R.string.nav_alerts, Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_alerts"),
    STREAM(R.string.nav_stream, Icons.Rounded.WifiTethering, Icons.Outlined.WifiTethering, "nav_stream"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Black.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Black.toArgb())
        )
        setContent {
            NexusAppRoot()
        }
    }
}

@Composable
private fun NexusAppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    var localThemeMode by remember {
        mutableStateOf(ThemeMode.fromRaw(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name)))
    }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var showLaunchIntro by remember { mutableStateOf(true) }

    val persistLocalTheme: (ThemeMode) -> Unit = { mode ->
        localThemeMode = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    AnimatedContent(
        targetState = if (showLaunchIntro) "launch" else (currentUser?.uid ?: "signed_out"),
        transitionSpec = {
            (fadeIn(tween(420, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.98f, animationSpec = tween(420))) togetherWith
                (fadeOut(tween(340)) + scaleOut(targetScale = 1.02f, animationSpec = tween(340)))
        },
        label = "app_launch_and_auth_transition"
    ) { stateKey ->
        when (stateKey) {
            "launch" -> {
                StartupJarvisSplash(onFinished = { showLaunchIntro = false })
            }
            "signed_out" -> {
                NexusCoreTheme(themeMode = localThemeMode, coreMode = CoreMode.CYAN) {
                    AuthScreen(
                        themeMode = localThemeMode,
                        onToggleTheme = {
                            persistLocalTheme(if (localThemeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT)
                        },
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                    )
                }
            }
            else -> {
                val user = currentUser
                if (user != null) {
                    key(user.uid) {
                        AuthenticatedNexusShell(
                            user = user,
                            localThemeMode = localThemeMode,
                            onLocalThemeChange = persistLocalTheme
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedNexusShell(
    user: FirebaseUser,
    localThemeMode: ThemeMode,
    onLocalThemeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NexusViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                NexusViewModel(
                    repository = NexusRepository(db),
                    currentUserId = user.uid,
                    displayName = user.displayName ?: "Operator"
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val modulesState by viewModel.modulesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val commandsState by viewModel.commandsState.collectAsStateWithLifecycle()
    val socketSnapshot by viewModel.socketSnapshot.collectAsStateWithLifecycle()
    val socketFrames by viewModel.socketFrames.collectAsStateWithLifecycle()
    val liveBanner by viewModel.liveBanner.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val modules = (modulesState as? UiState.Success)?.data ?: emptyList()
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val commands = (commandsState as? UiState.Success)?.data ?: emptyList()

    val themeMode = profile?.themeMode?.let { ThemeMode.fromRaw(it) } ?: localThemeMode
    val coreMode = CoreMode.fromRaw(profile?.coreMode)
    val unreadCount = notifications.count { !it.read }
    val displayName = profile?.displayName?.ifBlank { user.displayName ?: "Operator" }
        ?: (user.displayName ?: "Operator")

    val applyThemeMode: (ThemeMode) -> Unit = { next ->
        onLocalThemeChange(next)
        viewModel.setThemeMode(next)
    }

    val quickToggleTheme: () -> Unit = {
        applyThemeMode(if (themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    LaunchedEffect(profile?.themeMode) {
        profile?.themeMode?.let {
            val remote = ThemeMode.fromRaw(it)
            if (remote != localThemeMode) onLocalThemeChange(remote)
        }
    }

    var currentTab by remember { mutableStateOf(NexusTab.CORE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(liveBanner?.id) {
        if (liveBanner != null) {
            delay(4500L)
            viewModel.dismissBanner()
        }
    }

    BackHandler(enabled = currentTab != NexusTab.CORE) {
        currentTab = NexusTab.CORE
    }

    NexusCoreTheme(themeMode = themeMode, coreMode = coreMode) {
        val palette = LocalNexusPalette.current
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NexusTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            unreadCount = unreadCount,
                                            badgeColor = palette.critical
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NexusTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            unreadCount = unreadCount,
                                            badgeColor = palette.critical
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val enter = fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { width ->
                                        if (forward) width / 8 else -width / 8
                                    }
                                val exit = fadeOut(tween(180)) +
                                    slideOutHorizontally(tween(200)) { width ->
                                        if (forward) -width / 10 else width / 10
                                    }
                                enter togetherWith exit
                            },
                            label = "tab_content_transition"
                        ) { tab ->
                            when (tab) {
                                NexusTab.CORE -> {
                                    if (profileState is UiState.Loading && modulesState is UiState.Loading) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = palette.corePrimary)
                                        }
                                    } else {
                                        DashboardScreen(
                                            operatorName = displayName,
                                            photoUrl = user.photoUrl?.toString(),
                                            modules = modules,
                                            notifications = notifications,
                                            socketSnapshot = socketSnapshot,
                                            onToggleTheme = quickToggleTheme,
                                            onToggleModule = { mod, en -> viewModel.toggleModuleEnabled(mod, en) },
                                            onInitializeSubsystems = { viewModel.initializeCoreSubsystems() },
                                            onOpenModules = { currentTab = NexusTab.MODULES },
                                            onOpenAlerts = { currentTab = NexusTab.ALERTS },
                                            onOpenStream = { currentTab = NexusTab.STREAM }
                                        )
                                    }
                                }

                                NexusTab.MODULES -> ModulesScreen(
                                    modules = modules,
                                    onSaveModule = viewModel::saveModule,
                                    onToggleModule = viewModel::toggleModuleEnabled,
                                    onDeleteModule = viewModel::deleteModule,
                                    onInitializeSubsystems = viewModel::initializeCoreSubsystems,
                                    onToggleTheme = quickToggleTheme
                                )

                                NexusTab.ALERTS -> AlertsScreen(
                                    notifications = notifications,
                                    onMarkRead = viewModel::markNotificationRead,
                                    onMarkAllRead = { viewModel.markAllRead(notifications) },
                                    onDelete = viewModel::deleteNotification,
                                    onBroadcast = viewModel::broadcastNotification,
                                    onToggleTheme = quickToggleTheme
                                )

                                NexusTab.STREAM -> StreamScreen(
                                    savedEndpoint = profile?.wsEndpoint.orEmpty(),
                                    socketSnapshot = socketSnapshot,
                                    socketFrames = socketFrames,
                                    commands = commands,
                                    onConnect = viewModel::connectWebSocket,
                                    onDisconnect = viewModel::disconnectWebSocket,
                                    onPing = viewModel::pingWebSocket,
                                    onSendFrame = viewModel::sendWebSocketMessage,
                                    onToggleTheme = quickToggleTheme
                                )

                                NexusTab.SETTINGS -> SettingsScreen(
                                    displayName = displayName,
                                    email = user.email,
                                    photoUrl = user.photoUrl?.toString(),
                                    themeMode = themeMode,
                                    coreMode = coreMode,
                                    notificationsEnabled = profile?.notificationsEnabled ?: true,
                                    onSaveDisplayName = viewModel::updateDisplayName,
                                    onThemeModeChange = applyThemeMode,
                                    onCoreModeChange = viewModel::setCoreMode,
                                    onNotificationsToggle = viewModel::setNotificationsEnabled,
                                    onSignOut = {
                                        viewModel.releaseSocket()
                                        signOut(credentialManager, scope)
                                    }
                                )
                            }
                        }

                        LiveNotificationBanner(
                            notification = liveBanner,
                            onOpen = {
                                liveBanner?.id?.let { viewModel.markNotificationRead(it, true) }
                                viewModel.dismissBanner()
                                currentTab = NexusTab.ALERTS
                            },
                            onDismiss = { viewModel.dismissBanner() },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .windowInsetsPadding(WindowInsets.safeDrawing.takeIf { useRail } ?: WindowInsets(0, 0, 0, 0))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: NexusTab,
    selected: Boolean,
    unreadCount: Int,
    badgeColor: Color
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "tab_icon_scale"
    )
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val iconModifier = Modifier.scale(scale)
    if (tab == NexusTab.ALERTS && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = badgeColor) {
                    Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                }
            }
        ) {
            Icon(icon, contentDescription = stringResource(tab.labelRes), modifier = iconModifier)
        }
    } else {
        Icon(icon, contentDescription = stringResource(tab.labelRes), modifier = iconModifier)
    }
}
