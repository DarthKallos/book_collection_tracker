package com.example.shelfie

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.shelfie.ui.BookDetailScreen
import com.example.shelfie.ui.LibraryScreen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.shelfie.ui.LibraryViewModel
import com.example.shelfie.ui.LocalTrimCovers
import com.example.shelfie.ui.SettingsScreen
import com.example.shelfie.ui.ScanScreen
import com.example.shelfie.ui.ScanViewModel
import com.example.shelfie.ui.theme.ShelfieTheme
import com.example.shelfie.update.UpdatePrompt
import com.example.shelfie.update.UpdateViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShelfieTheme {
                val nav = rememberNavController()
                // One library view model shared by every screen
                val libraryVm: LibraryViewModel = viewModel()
                // Checks GitHub for a newer release each time the app opens
                val updateVm: UpdateViewModel = viewModel()
                UpdatePrompt(updateVm)
                val trimCovers by libraryVm.trimCovers.collectAsState()

                CompositionLocalProvider(LocalTrimCovers provides trimCovers) {
                NavHost(navController = nav, startDestination = "library") {
                    composable("library") {
                        LibraryScreen(
                            vm = libraryVm,
                            onAddBook = { nav.navigate("scan") },
                            onOpenBook = { id -> nav.navigate("book/$id") },
                            onSettings = { nav.navigate("settings") },
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            vm = libraryVm,
                            updateVm = updateVm,
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable("scan") {
                        val scanVm: ScanViewModel = viewModel()
                        ScanScreen(
                            scanVm = scanVm,
                            libraryVm = libraryVm,
                            onBack = { nav.popBackStack() },
                            onSaved = { nav.popBackStack("library", inclusive = false) },
                        )
                    }
                    composable(
                        "book/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.LongType }),
                    ) { entry ->
                        BookDetailScreen(
                            vm = libraryVm,
                            bookId = entry.arguments?.getLong("id") ?: 0L,
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
                }
            }
        }
    }
}
