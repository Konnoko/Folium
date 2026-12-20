package com.example

import android.app.Application
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.library.LibraryScreen
import com.example.ui.library.LibraryViewModel
import com.example.ui.reader.ReaderScreen
import com.example.ui.reader.ReaderViewModel
import com.example.ui.theme.FolioTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val incomingUri = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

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

            val strings = stringsFor(prefs.appLanguage)

            CompositionLocalProvider(LocalFolioStrings provides strings) {
                FolioTheme(darkTheme = prefs.isDarkMode) {
                    val navController = rememberNavController()

                    LaunchedEffect(incomingUri) {
                        if (incomingUri != null) {
                            libraryViewModel.importDocument(incomingUri) { newBookId ->
                                navController.navigate("reader/$newBookId")
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = "library"
                    ) {
                        composable(route = "library") {
                            LibraryScreen(
                                viewModel = libraryViewModel,
                                onOpenBook = { bookId ->
                                    navController.navigate("reader/$bookId")
                                }
                            )
                        }
                        composable(
                            route = "reader/{bookId}",
                            arguments = listOf(navArgument("bookId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val bookId = backStackEntry.arguments?.getLong("bookId") ?: return@composable
                            val readerViewModel: ReaderViewModel = viewModel(
                                key = "reader_$bookId",
                                factory = ReaderViewModel.Factory(application, bookId)
                            )
                            ReaderScreen(
                                viewModel = readerViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
