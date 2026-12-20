package com.monosticker.app.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.monosticker.app.ui.editor.PhotoEditorScreen
import com.monosticker.app.ui.editor.VideoEditorScreen
import com.monosticker.app.ui.home.HomeScreen
import com.monosticker.app.ui.pack.PackScreen

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val editorArgs = listOf(
        navArgument("id") { type = NavType.StringType },
        navArgument("uri") { type = NavType.StringType },
    )
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(onOpenPack = { nav.navigate("pack/$it") { launchSingleTop = true } })
        }
        composable("pack/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            PackScreen(
                packId = id,
                // Idempotent: a second call (e.g. while the screen animates out) can't pop Home.
                onBack = { nav.popBackStack("home", inclusive = false) },
                onEditPhoto = { nav.navigate("photo/$id?uri=${Uri.encode(it.toString())}") },
                onEditVideo = { uris -> nav.navigate("video/$id?uris=${Uri.encode(uris.joinToString("\n"))}") },
            )
        }
        composable("photo/{id}?uri={uri}", arguments = editorArgs) { entry ->
            PhotoEditorScreen(
                packId = entry.arguments?.getString("id").orEmpty(),
                uri = Uri.parse(entry.arguments?.getString("uri").orEmpty()),
                onDone = { nav.popBackStack() },
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            "video/{id}?uris={uris}",
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("uris") { type = NavType.StringType },
            ),
        ) { entry ->
            VideoEditorScreen(
                packId = entry.arguments?.getString("id").orEmpty(),
                uris = entry.arguments?.getString("uris").orEmpty().split("\n").filter { it.isNotBlank() }.map(Uri::parse),
                onDone = { nav.popBackStack() },
                onBack = { nav.popBackStack() },
            )
        }
    }
}
