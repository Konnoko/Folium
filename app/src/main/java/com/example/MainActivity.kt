package com.example

import android.app.Application
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.appearance.LaunchAnimationOverlay
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.library.LibraryScreen
import com.example.ui.library.LibraryViewModel
import com.example.ui.reader.ReaderScreen
import com.example.ui.reader.ReaderViewModel
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.FoliumMotion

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

            LaunchedEffect(prefs.isDarkMode) {
                if (prefs.isDarkMode) {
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

            // Fixed Botanical Bloom cold-launch animation
            val incomingUri = pendingExternalUri
            var hasPlayedColdLaunch by rememberSaveable { mutableStateOf(false) }
            var showLaunchOverlay by remember { mutableStateOf(incomingUri == null) }

            LaunchedEffect(loadedPrefs) {
                val ready = loadedPrefs ?: return@LaunchedEffect
                if (!hasPlayedColdLaunch) {
                    hasPlayedColdLaunch = true
                    if (incomingUri != null) {
                        showLaunchOverlay = false
                    }
                    // When incomingUri == null, showLaunchOverlay stays true so Botanical Bloom plays once
                }
                @Suppress("UNUSED_VARIABLE")
                val _unused = ready
            }

            val strings = stringsFor(prefs.appLanguage)

            CompositionLocalProvider(LocalFolioStrings provides strings) {
                FolioTheme(appTheme = prefs.appTheme) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val navController = rememberNavController()

                        LaunchedEffect(incomingUri) {
                            if (incomingUri != null) {
                                showLaunchOverlay = false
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

                        // Hold solid matte paper during initial DataStore read before Botanical Bloom runs
                        if (showLaunchOverlay && loadedPrefs == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            )
                        } else if (showLaunchOverlay) {
                            LaunchAnimationOverlay(
                                visible = true,
                                isDarkMode = prefs.isDarkMode,
                                onFinished = { showLaunchOverlay = false }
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
