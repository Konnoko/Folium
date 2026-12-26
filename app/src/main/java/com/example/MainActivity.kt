package com.example

import android.app.Application
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.AppTheme
import com.example.ui.appearance.LaunchAnimationOverlay
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.library.LibraryScreen
import com.example.ui.library.LibraryViewModel
import com.example.ui.reader.ReaderScreen
import com.example.ui.reader.ReaderViewModel
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.FoliumMotion
import com.example.ui.theme.MatteObsidian
import com.example.ui.theme.MattePaper

class MainActivity : ComponentActivity() {

    private var pendingExternalUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        pendingExternalUri = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val application = LocalContext.current.applicationContext as Application
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.Factory(application)
            )
            val prefs by libraryViewModel.preferences.collectAsStateWithLifecycle()
            val loadedPrefs by libraryViewModel.loadedPreferences.collectAsStateWithLifecycle()

            val context = LocalContext.current
            val systemDark = isSystemInDarkTheme()
            val effectiveIsDark = prefs.resolvedIsDark(systemDark)

            // Fixed Botanical Bloom cold-launch animation
            val incomingUri = pendingExternalUri
            var hasPlayedColdLaunch by rememberSaveable { mutableStateOf(false) }
            var showLaunchOverlay by remember {
                mutableStateOf(incomingUri == null && !hasPlayedColdLaunch)
            }

            val launchIsDark = if (loadedPrefs != null) effectiveIsDark else systemDark
            val effectiveDarkBars = if (showLaunchOverlay) launchIsDark else effectiveIsDark
            LaunchedEffect(effectiveDarkBars) {
                if (effectiveDarkBars) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
            }

            LaunchedEffect(loadedPrefs) {
                if (loadedPrefs == null) return@LaunchedEffect
                if (!hasPlayedColdLaunch) {
                    hasPlayedColdLaunch = true
                    if (incomingUri != null) {
                        showLaunchOverlay = false
                    }
                    // When incomingUri == null, showLaunchOverlay stays true so Botanical Bloom plays once
                }
            }

            // Persist Folium's chosen Light/Dark/Auto mode to Android 12+ UiModeManager so the next
            // cold-launch system splash screen matches automatically, and drive GPU fade veil smoothly.
            var lastObservedIsDark by remember { mutableStateOf<Boolean?>(null) }
            var veilColor by remember { mutableStateOf(MattePaper) }
            val veilAlpha = remember { Animatable(0f) }

            LaunchedEffect(loadedPrefs?.appTheme) {
                val currentTheme = loadedPrefs?.appTheme ?: return@LaunchedEffect
                syncApplicationNightMode(context, currentTheme)
            }

            LaunchedEffect(loadedPrefs != null, effectiveIsDark) {
                if (loadedPrefs == null) return@LaunchedEffect
                val previous = lastObservedIsDark
                lastObservedIsDark = effectiveIsDark
                if (previous != null && previous != effectiveIsDark && !showLaunchOverlay) {
                    veilColor = if (previous) MatteObsidian else MattePaper
                    veilAlpha.snapTo(0.88f)
                    veilAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 220,
                            easing = FoliumMotion.EditorialDecelEasing
                        )
                    )
                }
            }

            val strings = stringsFor(prefs.appLanguage)

            CompositionLocalProvider(LocalFolioStrings provides strings) {
                FolioTheme(
                    appTheme = prefs.appTheme
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val navController = rememberNavController()

                        LaunchedEffect(incomingUri) {
                            if (incomingUri != null) {
                                showLaunchOverlay = false
                                libraryViewModel.onLaunchAnimationComplete()
                                libraryViewModel.prepareExternalPreview(incomingUri) { token ->
                                    pendingExternalUri = null
                                    navController.navigate("reader/-1?externalToken=${Uri.encode(token)}") {
                                        popUpTo("library") { inclusive = false }
                                    }
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = "library",
                            enterTransition = { FoliumMotion.screenEnter },
                            exitTransition = { FoliumMotion.screenExit },
                            popEnterTransition = { FoliumMotion.screenPopEnter },
                            popExitTransition = { FoliumMotion.screenPopExit }
                        ) {
                            composable(route = "library") {
                                LibraryScreen(
                                    viewModel = libraryViewModel,
                                    canShowFirstLaunchGuide = !showLaunchOverlay &&
                                        loadedPrefs != null &&
                                        !prefs.hasCompletedOnboarding,
                                    onOpenBook = { bookId ->
                                        navController.navigate("reader/$bookId")
                                    },
                                    onOpenBookAtUnit = { bookId, unit ->
                                        navController.navigate("reader/$bookId?unit=$unit")
                                    }
                                )
                            }
                            composable(
                                route = "reader/{bookId}?unit={unit}&externalToken={externalToken}",
                                arguments = listOf(
                                    navArgument("bookId") { type = NavType.LongType },
                                    navArgument("unit") {
                                        type = NavType.IntType
                                        defaultValue = -1
                                    },
                                    navArgument("externalToken") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    }
                                )
                            ) { backStackEntry ->
                                val bookId = backStackEntry.arguments?.getLong("bookId") ?: return@composable
                                val initialUnit = backStackEntry.arguments?.getInt("unit") ?: -1
                                val externalToken = backStackEntry.arguments?.getString("externalToken").orEmpty()
                                val readerViewModel: ReaderViewModel = viewModel(
                                    key = "reader_${bookId}_${initialUnit}_$externalToken",
                                    factory = ReaderViewModel.Factory(
                                        application = application,
                                        bookId = bookId,
                                        initialUnit = initialUnit,
                                        externalToken = externalToken.ifBlank { null }
                                    )
                                )
                                ReaderScreen(
                                    viewModel = readerViewModel,
                                    onBack = { navController.popBackStack() },
                                    onExternalSaved = { newBookId, unit ->
                                        navController.navigate("reader/$newBookId?unit=$unit") {
                                            popUpTo("library") { inclusive = false }
                                        }
                                    }
                                )
                            }
                        }

                        // Single GPU alpha veil for smooth White <-> Black theme swaps
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val a = veilAlpha.value
                                    if (a > 0.001f) {
                                        drawRect(color = veilColor, alpha = a)
                                    }
                                }
                        )

                        // Hold exact splash/adaptive icon color during DataStore load before Botanical Bloom runs
                        val splashBackdrop = if (launchIsDark) MatteObsidian else MattePaper
                        if (showLaunchOverlay && loadedPrefs == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(splashBackdrop)
                            )
                        } else if (showLaunchOverlay) {
                            LaunchAnimationOverlay(
                                visible = true,
                                isDarkMode = launchIsDark,
                                onFinished = {
                                    showLaunchOverlay = false
                                    libraryViewModel.onLaunchAnimationComplete()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_VIEW) {
            pendingExternalUri = intent.data
        }
    }
}

private fun syncApplicationNightMode(context: Context, theme: AppTheme) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val uiModeManager = context.getSystemService(UiModeManager::class.java) ?: return
        val targetMode = when (theme) {
            AppTheme.LIGHT -> UiModeManager.MODE_NIGHT_NO
            AppTheme.DARK -> UiModeManager.MODE_NIGHT_YES
            AppTheme.AUTO -> UiModeManager.MODE_NIGHT_AUTO
        }
        runCatching { uiModeManager.setApplicationNightMode(targetMode) }
    }
}
