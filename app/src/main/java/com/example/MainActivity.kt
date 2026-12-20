package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.waterfall
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.flock.data.FarmRegistryEntity
import com.example.flock.ui.AppScreen
import com.example.flock.ui.FlockViewModel
import com.example.flock.ui.MainFlockScreen
import com.example.flock.ui.components.AccountSheet
import com.example.flock.ui.components.FarmSettingsDialog
import com.example.flock.ui.components.RecycleBinDialog
import com.example.flock.ui.components.ShareFarmDialog
import com.example.flock.ui.screens.FarmsScreen
import com.example.flock.ui.screens.FlocksScreen
import com.example.flock.ui.screens.SignInScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException

class MainActivity : ComponentActivity() {
    /** v141: left for the home screen: the widget there shows what was just entered */
    override fun onStop() { super.onStop(); com.example.flock.widget.FarmWidget.refreshShown(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // always the app's own black look (v59): dark system bars with light marks whatever the phone's mode
        enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(android.graphics.Color.BLACK), androidx.activity.SystemBarStyle.dark(android.graphics.Color.BLACK))
        setContent {
            MyApplicationTheme {
                val viewModel: FlockViewModel = viewModel()
                FlockAppRoot(viewModel)
            }
        }
    }
}

@Composable
fun FlockAppRoot(viewModel: FlockViewModel) {
    val authState by viewModel.authState.collectAsState()
    val appScreen by viewModel.appScreen.collectAsState()
    val farms by viewModel.farms.collectAsState()
    val flocks by viewModel.flocks.collectAsState()
    val farm by viewModel.farm.collectAsState()
    val config by viewModel.config.collectAsState()
    val feedTypes by viewModel.feedTypes.collectAsState()
    val userMessage by viewModel.userMessage.collectAsState()
    val deletedFarms by viewModel.deletedFarms.collectAsState()
    val deletedFlocks by viewModel.deletedFlocks.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    // the function running now (saving, repairing …): shown over the page, and every other button waits for it
    val busy by viewModel.busy.collectAsState()
    // back in the app: load the open farm (or the farm list) again when the last load is a minute old or more
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { viewModel.refreshIfStale() }

    var showSettings by remember { mutableStateOf(false) }
    var sharingFarm by remember { mutableStateOf<FarmRegistryEntity?>(null) }
    var showAccount by remember { mutableStateOf(false) }
    var showRecycleBin by remember { mutableStateOf(false) }

    // System back: Dashboard → Flocks → Farms (instead of exiting the app)
    BackHandler(enabled = authState.isSignedIn && appScreen != AppScreen.FARMS) {
        when (appScreen) {
            AppScreen.DASHBOARD -> viewModel.goToFlocks()
            AppScreen.FLOCKS -> viewModel.goToFarms()
            AppScreen.FARMS -> {}
        }
    }

    // Non-blocking Toast (a Scaffold Snackbar sat over the bottom buttons and blocked taps).
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(userMessage) {
        userMessage?.let {
            // shown only while FlockIt is on screen: a toast from an app in the background floats over other apps
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearUserMessage()
        }
    }

    // Ask for notification permission (Android 13+) so task alerts can be shown.
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            if (account != null) viewModel.handleSignInResult(account)
            else viewModel.handleSignInError("Google sign-in returned no account.")
        } catch (e: ApiException) {
            viewModel.handleSignInError(
                "Google sign-in unavailable (code ${e.statusCode}). Configure an OAuth client in Google Cloud, or use offline mode."
            )
        }
    }

    // room kept clear at the screen's sides (a curved or rounded screen cuts outlines drawn at its very edge): the
    // phone's own curved-edge insets, and the margin chosen in the account menu
    androidx.compose.runtime.CompositionLocalProvider(com.example.flock.ui.components.LocalBusy provides busy) {
    Box(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)
        .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.waterfall)
        .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.displayCutout.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
) {   // v59: no margin of the app's own at the sides
        // Screens without their own Scaffold get the system-bar insets here; the dashboard
        // (which has its own Scaffold + bottom nav) handles insets itself to avoid a double gap.
        val content = Modifier.fillMaxSize().systemBarsPadding()
        if (!authState.isSignedIn) {
            SignInScreen(
                onSignInGoogle = { signInLauncher.launch(viewModel.googleSignInClient().signInIntent) },
                onOffline = { viewModel.enableDemoMode() },
                modifier = content
            )
        } else {
            when (appScreen) {
                AppScreen.FARMS -> FarmsScreen(
                    farms = farms,
                    userEmail = authState.email,
                    isDemoMode = authState.isDemoMode,
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refreshFarms() },
                    onOpenFarm = { viewModel.openFarm(it) },
                    onCreateFarm = { name -> viewModel.createFarm(name) {} },
                    onOpenSharedFarm = { viewModel.openSharedFarm(it) },
                    onShareFarm = { sharingFarm = it },
                    onOpenSettings = { viewModel.selectFarm(it.spreadsheetId); showSettings = true },
                    onRepairSheet = { viewModel.repairFarmSheet(it.spreadsheetId) },
                    onDeleteFarm = { viewModel.deleteFarm(it.spreadsheetId) },
                    onToggleLock = { viewModel.toggleFarmLock(it.spreadsheetId, !it.locked) },
                    onOpenAccount = { showAccount = true },
                    modifier = content
                )
                AppScreen.FLOCKS -> FlocksScreen(
                    farmName = farm.farmName,
                    timeZone = farm.timeZone,
                    flocks = flocks,
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refreshCurrentFarm() },
                    onBack = { viewModel.goToFarms() },
                    onOpenFlock = { viewModel.openFlock(it) },
                    onCreateFlock = { name, breed, startDate, startTime, placed, transitMort, harvestAge ->
                        viewModel.createFlock(name, breed, startDate, placed, transitMort, 0.0, harvestAge, "Monsoon", startTime)
                    },
                    onDeleteFlock = { viewModel.deleteFlock(it) },
                    onToggleLock = { flockId, locked -> viewModel.toggleFlockLock(flockId, locked) },
                    onCloseFlock = { viewModel.closeFlock(it) },
                    sensorSetup = farm.sensorSetup,
                    houseFt = farm.usableLengthFt,
                    onSaveSensors = { viewModel.updateFarm(farm.copy(sensorSetup = it)) },
                    onShareAlarms = { fid, a, b -> viewModel.shareAlarms(fid, a, b) },
                    modifier = content
                )
                AppScreen.DASHBOARD -> MainFlockScreen(
                    viewModel = viewModel,
                    onNavFarms = { viewModel.goToFarms() },
                    onNavFlocks = { viewModel.goToFlocks() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        com.example.flock.ui.components.BusyOverlay(busy)
        // The app opens on its mark alone, in the middle of a black screen: it is put together once, then the app shows.
        var opening by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(Unit) { if (opening) { kotlinx.coroutines.delay(1650); opening = false } }
        androidx.compose.animation.AnimatedVisibility(visible = opening, enter = androidx.compose.animation.EnterTransition.None,
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(380))) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
                contentAlignment = Alignment.Center) { com.example.flock.ui.components.FlockOpening() }
        }
    }
    }

    if (showSettings) {
        // Re-key on the farm id so the dialog reloads its fields when a different farm is
        // selected (e.g. opened from a farm's ⋮ menu on the Farms list).
        key(farm.spreadsheetId) {
            FarmSettingsDialog(
                farm = farm,
                config = config,
                feedTypes = feedTypes,
                onDismiss = { showSettings = false },
                onSaveFarmSettings = { f, c -> viewModel.updateFarmSettings(f, c) },
                onSaveFeedType = { ft -> viewModel.saveFeedType(ft) },
                onDeleteFeedType = { code -> viewModel.deleteFeedType(code) }
            )
        }
    }
    sharingFarm?.let { f ->
        ShareFarmDialog(
            farmName = f.farmName,
            spreadsheetId = f.spreadsheetId,
            onDismiss = { sharingFarm = null },
            onShare = { email, isEditor -> viewModel.shareFarm(f.spreadsheetId, email, isEditor) { _, _ -> } }
        )
    }
    if (showAccount) {
        AccountSheet(
            displayName = authState.displayName,
            email = authState.email,
            isDemo = authState.isDemoMode,
            appVersion = BuildConfig.VERSION_NAME,
            onOpenRecycleBin = { showRecycleBin = true },
            onSignOut = { viewModel.signOut() },
            onDismiss = { showAccount = false }
        )
    }
    if (showRecycleBin) {
        RecycleBinDialog(
            deletedFarms = deletedFarms,
            deletedFlocks = deletedFlocks,
            onRestoreFarm = { viewModel.restoreFarm(it) },
            onPurgeFarm = { viewModel.purgeFarm(it) },
            onRestoreFlock = { s, f -> viewModel.restoreFlock(s, f) },
            onPurgeFlock = { s, f -> viewModel.purgeFlock(s, f) },
            onDismiss = { showRecycleBin = false }
        )
    }
}
