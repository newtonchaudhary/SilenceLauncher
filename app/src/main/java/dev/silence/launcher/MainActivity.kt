package dev.silence.launcher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import dev.silence.launcher.core.LaunchableApp
import dev.silence.launcher.data.LauncherPrefsState
import dev.silence.launcher.data.LauncherPrefsStore
import dev.silence.launcher.health.HealthStatusKind
import dev.silence.launcher.health.MovementHealthRepository
import dev.silence.launcher.health.MovementSnapshot
import dev.silence.launcher.launcher.ProfileAppsRepository
import dev.silence.launcher.media.ActiveMediaController
import dev.silence.launcher.media.MediaNowPlaying
import dev.silence.launcher.notifications.NotificationStore
import dev.silence.launcher.notifications.PagerNotificationListener
import dev.silence.launcher.ui.AccessAndCountersScreen
import dev.silence.launcher.ui.AppDrawerScreen
import dev.silence.launcher.ui.FocusCodePromptDialog
import dev.silence.launcher.ui.FocusSettingsDialog
import dev.silence.launcher.ui.HomeBoxWidget
import dev.silence.launcher.ui.InsightsStrip
import dev.silence.launcher.ui.RetroGamesScreen
import dev.silence.launcher.ui.RetroLcdTheme
import dev.silence.launcher.ui.SilenceHomeScreen
import dev.silence.launcher.ui.ThemeAndWallpaperCard
import dev.silence.launcher.ui.ToolsScreen
import dev.silence.launcher.ui.WeatherHealthMediaStrip
import dev.silence.launcher.usage.UsageMetricsRepository
import dev.silence.launcher.usage.UsageSnapshot
import dev.silence.launcher.weather.BundledCities
import dev.silence.launcher.weather.OpenMeteoClient
import dev.silence.launcher.widgets.CalendarEventSummary
import dev.silence.launcher.widgets.CalendarReader
import kotlinx.coroutines.launch

private enum class ActiveScreen {
    HOME,
    DRAWER,
    ACCESS_SETTINGS,
    TOOLS,
    GAMES
}

class MainActivity : ComponentActivity() {

    private lateinit var prefsStore: LauncherPrefsStore
    private lateinit var appsRepo: ProfileAppsRepository
    private lateinit var usageRepo: UsageMetricsRepository
    private lateinit var calendarReader: CalendarReader
    private lateinit var healthRepo: MovementHealthRepository
    private lateinit var mediaController: ActiveMediaController

    private var installedAppsState = mutableStateOf<List<LaunchableApp>>(emptyList())
    private var activeScreenState = mutableStateOf(ActiveScreen.HOME)
    private var isFocusSettingsOpenState = mutableStateOf(false)
    private var pendingFocusAppState = mutableStateOf<LaunchableApp?>(null)
    private var statusMessageState = mutableStateOf<String?>(null)
    private var calendarEventsState = mutableStateOf<List<CalendarEventSummary>>(emptyList())
    private var usageSnapshotState = mutableStateOf(
        UsageSnapshot(false, 0L, emptyMap(), emptyList(), "")
    )
    private var weatherStatusNoteState = mutableStateOf<String?>(null)
    private var movementSnapshotState = mutableStateOf(
        MovementSnapshot(HealthStatusKind.PERMISSION_NEEDED, detail = "Disabled")
    )
    private var nowPlayingState = mutableStateOf(MediaNowPlaying(hasActiveSession = false))

    private val requestCalendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) refreshCalendar()
    }

    private val requestHealthPermissionsLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        refreshHealth()
    }

    private val userPresentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                lifecycleScope.launch { prefsStore.incrementUnlockCountIfEnabled() }
            }
        }
    }

    private val launcherAppsCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = refreshApps()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = refreshApps()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = refreshApps()
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refreshApps()
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refreshApps()
        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) = refreshApps()
        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) = refreshApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val recoveredFrom = intent?.getStringExtra(PagerApplication.EXTRA_CRASH_RECOVERY)
        if (recoveredFrom != null) {
            statusMessageState.value = "Recovered to Home after $recoveredFrom."
        }

        prefsStore = LauncherPrefsStore(this)
        appsRepo = ProfileAppsRepository(this)
        usageRepo = UsageMetricsRepository(this)
        calendarReader = CalendarReader(this)
        healthRepo = MovementHealthRepository(this)
        mediaController = ActiveMediaController(this)

        appsRepo.registerCallback(launcherAppsCallback)
        ContextCompat.registerReceiver(
            this,
            userPresentReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_EXPORTED
        )

        refreshAll()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (activeScreenState.value != ActiveScreen.HOME) {
                    activeScreenState.value = ActiveScreen.HOME
                }
            }
        })

        setContent {
            val prefs by prefsStore.stateFlow.collectAsState(initial = LauncherPrefsState())

            LaunchedEffect(prefs.themeId) {
                val style = if (prefs.themeId.isLight) {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            RetroLcdTheme(themeId = prefs.themeId) {
                val installedApps by installedAppsState
                val activeScreen by activeScreenState
                val isFocusSettingsOpen by isFocusSettingsOpenState
                val pendingFocusApp by pendingFocusAppState
                val statusMessage by statusMessageState
                val usageSnapshot by usageSnapshotState
                val calendarEvents by calendarEventsState
                val notifStats by NotificationStore.stats.collectAsState()
                val weatherStatusNote by weatherStatusNoteState
                val movementSnapshot by movementSnapshotState
                val nowPlaying by nowPlayingState

                val pinnedUidKeys = prefs.pinnedApps.map { it.uidKey }.toSet()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (activeScreen) {
                        ActiveScreen.GAMES -> {
                            RetroGamesScreen(
                                onBackHome = { activeScreenState.value = ActiveScreen.HOME }
                            )
                        }

                        ActiveScreen.TOOLS -> {
                            ToolsScreen(
                                cachedRates = prefs.cachedRates,
                                onSaveRates = { prefsStore.saveCachedRates(it) },
                                countdownTitle = prefs.countdownTitle,
                                countdownTargetMillis = prefs.countdownTargetMillis,
                                onSaveCountdown = { title, ms -> prefsStore.saveCountdown(title, ms) },
                                onOpenExactAlarmSettings = { openExactAlarmSettings() },
                                onBackHome = { activeScreenState.value = ActiveScreen.HOME }
                            )
                        }

                        ActiveScreen.ACCESS_SETTINGS -> {
                            AccessAndCountersScreen(
                                unlockEnabled = prefs.unlockCounterEnabled,
                                unlockCount = prefs.unlockCountToday,
                                usageEnabled = prefs.usageCounterEnabled,
                                hasUsagePermission = usageRepo.hasUsageStatsPermission(),
                                usageSnapshot = usageSnapshot,
                                notifEnabled = prefs.notificationCounterEnabled,
                                notifStats = notifStats,
                                onToggleUnlock = { enabled ->
                                    lifecycleScope.launch { prefsStore.setUnlockCounterEnabled(enabled) }
                                },
                                onToggleUsageAndOpenSettings = { enabled ->
                                    lifecycleScope.launch {
                                        prefsStore.setUsageCounterEnabled(enabled)
                                        if (enabled && !usageRepo.hasUsageStatsPermission()) {
                                            openUsageAccessSettings()
                                        }
                                        refreshUsage()
                                    }
                                },
                                onOpenUsageSettings = { openUsageAccessSettings() },
                                onToggleNotifAndOpenSettings = { enabled ->
                                    lifecycleScope.launch {
                                        prefsStore.setNotificationCounterEnabled(enabled)
                                        if (enabled) {
                                            PagerNotificationListener.requestRebindIfPossible(this@MainActivity)
                                            openNotificationAccessSettings()
                                        }
                                    }
                                },
                                onOpenNotifSettings = { openNotificationAccessSettings() },
                                onBackHome = { activeScreenState.value = ActiveScreen.HOME }
                            )
                        }

                        ActiveScreen.DRAWER -> {
                            AppDrawerScreen(
                                installedApps = installedApps,
                                pinnedUidKeys = pinnedUidKeys,
                                focusEnabled = prefs.focusEnabled,
                                onLaunchApp = { app ->
                                    val requiresCode = prefs.focusEnabled && app.uidKey !in pinnedUidKeys
                                    if (requiresCode) {
                                        pendingFocusAppState.value = app
                                    } else {
                                        val ok = appsRepo.launchApp(app)
                                        statusMessageState.value = if (ok) null else "Unable to open ${app.label}"
                                    }
                                },
                                onTogglePin = { app ->
                                    lifecycleScope.launch {
                                        prefsStore.togglePin(app.uidKey, app.packageName, app.className)
                                    }
                                },
                                onBackHome = { activeScreenState.value = ActiveScreen.HOME }
                            )
                        }

                        ActiveScreen.HOME -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                SilenceHomeScreen(
                                    pinnedItems = prefs.pinnedApps,
                                    installedApps = installedApps,
                                    focusEnabled = prefs.focusEnabled,
                                    statusMessage = statusMessage,
                                    onLaunchPinned = { pinned ->
                                        val ok = appsRepo.launchByPinnedItem(
                                            pinned.packageName,
                                            pinned.className,
                                            installedApps
                                        )
                                        statusMessageState.value = if (ok) null else "App unavailable (${pinned.packageName})"
                                    },
                                    onReorderPinned = { fromIndex, toIndex ->
                                        val mutable = prefs.pinnedApps.toMutableList()
                                        if (fromIndex in mutable.indices && toIndex in mutable.indices) {
                                            val moved = mutable.removeAt(fromIndex)
                                            mutable.add(toIndex, moved)
                                            lifecycleScope.launch { prefsStore.setPinnedApps(mutable) }
                                        }
                                    },
                                    onEditPinnedItem = { item, glyph, customLabel ->
                                        lifecycleScope.launch {
                                            prefsStore.updateCustomization(item.uidKey, glyph, customLabel)
                                        }
                                    },
                                    onUnpinApp = { uidKey ->
                                        lifecycleScope.launch {
                                            prefsStore.setPinnedApps(prefs.pinnedApps.filterNot { it.uidKey == uidKey })
                                        }
                                    },
                                    onOpenDrawer = { activeScreenState.value = ActiveScreen.DRAWER },
                                    onOpenFocusSetup = { isFocusSettingsOpenState.value = true },
                                    onRefreshApps = { refreshAll() },
                                    modifier = Modifier.height(350.dp)
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { activeScreenState.value = ActiveScreen.TOOLS },
                                        shape = RectangleShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("TOOLS")
                                    }
                                    OutlinedButton(
                                        onClick = { activeScreenState.value = ActiveScreen.GAMES },
                                        shape = RectangleShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("GAMES")
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                ThemeAndWallpaperCard(
                                    selectedTheme = prefs.themeId,
                                    onSelectTheme = { chosen ->
                                        lifecycleScope.launch { prefsStore.setThemeId(chosen) }
                                    },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                WeatherHealthMediaStrip(
                                    weatherEnabled = prefs.weatherEnabled,
                                    selectedCityId = prefs.selectedCityId,
                                    cachedWeather = prefs.cachedWeather,
                                    weatherStatusNote = weatherStatusNote,
                                    onToggleWeather = { enabled ->
                                        lifecycleScope.launch {
                                            prefsStore.setWeatherEnabled(enabled)
                                            if (enabled) fetchWeatherFor(prefs.selectedCityId)
                                        }
                                    },
                                    onCycleCity = { nextCityId ->
                                        lifecycleScope.launch {
                                            prefsStore.setWeatherCityId(nextCityId)
                                            if (prefs.weatherEnabled) fetchWeatherFor(nextCityId)
                                        }
                                    },
                                    onRefreshWeather = { fetchWeatherFor(prefs.selectedCityId) },
                                    healthEnabled = prefs.healthEnabled,
                                    movementSnapshot = movementSnapshot,
                                    onToggleHealth = { enabled ->
                                        lifecycleScope.launch {
                                            prefsStore.setHealthEnabled(enabled)
                                            refreshHealth()
                                        }
                                    },
                                    onRequestHealthPermissions = {
                                        if (healthRepo.availabilityStatus() == androidx.health.connect.client.HealthConnectClient.SDK_AVAILABLE) {
                                            requestHealthPermissionsLauncher.launch(healthRepo.requiredPermissions)
                                        }
                                    },
                                    mediaEnabled = prefs.mediaEnabled,
                                    nowPlaying = nowPlaying,
                                    onToggleMedia = { enabled ->
                                        lifecycleScope.launch {
                                            prefsStore.setMediaEnabled(enabled)
                                            refreshMedia()
                                        }
                                    },
                                    onPlayPause = {
                                        mediaController.togglePlayPause()
                                        refreshMedia()
                                    },
                                    onSkipPrev = {
                                        mediaController.skipPrevious()
                                        refreshMedia()
                                    },
                                    onSkipNext = {
                                        mediaController.skipNext()
                                        refreshMedia()
                                    },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                HomeBoxWidget(
                                    activeModules = prefs.activeHomeModules,
                                    todayKey = prefsStore.todayKey(),
                                    hasCalendarPermission = calendarReader.hasCalendarPermission(),
                                    calendarEvents = calendarEvents,
                                    habits = prefs.habits,
                                    checklist = prefs.checklist,
                                    quickNote = prefs.quickNote,
                                    onToggleModule = { mod ->
                                        lifecycleScope.launch {
                                            prefsStore.toggleHomeModule(mod)
                                            refreshCalendar()
                                        }
                                    },
                                    onRequestCalendarPermission = {
                                        requestCalendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                    },
                                    onAddHabit = { lifecycleScope.launch { prefsStore.addHabit(it) } },
                                    onToggleHabit = { lifecycleScope.launch { prefsStore.toggleHabitToday(it) } },
                                    onDeleteHabit = { lifecycleScope.launch { prefsStore.deleteHabit(it) } },
                                    onAddChecklist = { lifecycleScope.launch { prefsStore.addChecklistItem(it) } },
                                    onToggleChecklist = { lifecycleScope.launch { prefsStore.toggleChecklistItem(it) } },
                                    onDeleteChecklist = { lifecycleScope.launch { prefsStore.deleteChecklistItem(it) } },
                                    onSaveNote = { lifecycleScope.launch { prefsStore.setQuickNote(it) } },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                InsightsStrip(
                                    unlockEnabled = prefs.unlockCounterEnabled,
                                    unlockCount = prefs.unlockCountToday,
                                    usageEnabled = prefs.usageCounterEnabled,
                                    usageSnapshot = usageSnapshot,
                                    notifEnabled = prefs.notificationCounterEnabled,
                                    notifStats = notifStats,
                                    onOpenSettings = { activeScreenState.value = ActiveScreen.ACCESS_SETTINGS },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                Spacer(modifier = Modifier.height(14.dp))
                            }
                        }
                    }

                    pendingFocusApp?.let { target ->
                        FocusCodePromptDialog(
                            targetAppName = target.label,
                            storedHashRecord = prefs.focusHashRecord,
                            onUnlocked = {
                                pendingFocusAppState.value = null
                                val ok = appsRepo.launchApp(target)
                                statusMessageState.value = if (ok) null else "Unable to open ${target.label}"
                            },
                            onDismiss = { pendingFocusAppState.value = null }
                        )
                    }

                    if (isFocusSettingsOpen) {
                        FocusSettingsDialog(
                            focusEnabled = prefs.focusEnabled,
                            hasStoredCode = prefs.focusHashRecord != null,
                            onSaveNewCode = { hashRecord ->
                                lifecycleScope.launch { prefsStore.setFocusCodeHash(hashRecord) }
                            },
                            onToggleEnabled = { enabled ->
                                lifecycleScope.launch { prefsStore.setFocusEnabled(enabled) }
                            },
                            onResetCode = {
                                lifecycleScope.launch { prefsStore.resetFocusCode() }
                            },
                            onDismiss = { isFocusSettingsOpenState.value = false }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAll()
        PagerNotificationListener.requestRebindIfPossible(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        activeScreenState.value = ActiveScreen.HOME
        pendingFocusAppState.value = null
        refreshAll()
    }

    override fun onDestroy() {
        appsRepo.unregisterCallback(launcherAppsCallback)
        runCatching { unregisterReceiver(userPresentReceiver) }
        super.onDestroy()
    }

    private fun openUsageAccessSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
    }

    private fun openNotificationAccessSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
    }

    private fun refreshAll() {
        refreshApps()
        refreshUsage()
        refreshCalendar()
        refreshHealth()
        refreshMedia()
    }

    private fun refreshApps() {
        lifecycleScope.launch { installedAppsState.value = appsRepo.loadAppsAcrossProfiles() }
    }

    private fun refreshUsage() {
        lifecycleScope.launch { usageSnapshotState.value = usageRepo.loadTodayUsage() }
    }

    private fun refreshCalendar() {
        if (!calendarReader.hasCalendarPermission()) {
            calendarEventsState.value = emptyList()
            return
        }
        lifecycleScope.launch {
            calendarReader.loadUpcomingEvents().onSuccess { calendarEventsState.value = it }
        }
    }

    private fun refreshHealth() {
        lifecycleScope.launch { movementSnapshotState.value = healthRepo.readTodayMovement() }
    }

    private fun refreshMedia() {
        nowPlayingState.value = mediaController.readNowPlaying()
    }

    private suspend fun fetchWeatherFor(cityId: String) {
        val city = BundledCities.byId(cityId)
        weatherStatusNoteState.value = "Updating ${city.name}..."
        OpenMeteoClient.fetchCurrentWeather(city).fold(
            onSuccess = {
                prefsStore.saveCachedWeather(it)
                weatherStatusNoteState.value = null
            },
            onFailure = {
                weatherStatusNoteState.value = "Offline/error; showing cached weather if available."
            }
        )
    }
}
