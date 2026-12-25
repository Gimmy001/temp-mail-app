package com.tempmail.app.ui

import android.net.Uri
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tempmail.app.data.repository.TempMailRepository
import com.tempmail.app.ui.screens.InboxScreen
import com.tempmail.app.ui.screens.MessageDetailScreen
import com.tempmail.app.ui.theme.TempMailTheme
import com.tempmail.app.ui.viewmodel.InboxViewModel
import com.tempmail.app.ui.viewmodel.MessageDetailViewModel

private object Routes {
    const val INBOX = "inbox"
    const val MESSAGE_DETAIL = "message/{messageId}"

    fun messageDetail(messageId: String) = "message/${Uri.encode(messageId)}"
}

@Composable
fun TempMailApp(
    repository: TempMailRepository,
) {
    val systemDark = isSystemInDarkTheme()
    var darkModeOverride by remember { mutableStateOf(repository.isDarkModeOverride()) }
    val isDarkTheme = darkModeOverride ?: systemDark

    TempMailTheme(darkTheme = isDarkTheme) {
        val navController = rememberNavController()
        val inboxViewModel: InboxViewModel = viewModel(
            factory = InboxViewModel.factory(repository),
        )

        NavHost(
            navController = navController,
            startDestination = Routes.INBOX,
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
        ) {
            composable(Routes.INBOX) {
                InboxScreen(
                    viewModel = inboxViewModel,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        val next = !isDarkTheme
                        darkModeOverride = next
                        repository.setDarkModeOverride(next)
                    },
                    onOpenMessage = { messageId ->
                        navController.navigate(Routes.messageDetail(messageId))
                    },
                )
            }

            composable(
                route = Routes.MESSAGE_DETAIL,
                arguments = listOf(
                    navArgument("messageId") { type = NavType.StringType },
                ),
            ) { backStackEntry ->
                val messageId = backStackEntry.arguments?.getString("messageId").orEmpty()
                val detailViewModel: MessageDetailViewModel = viewModel(
                    key = "detail_$messageId",
                    factory = MessageDetailViewModel.factory(messageId, repository),
                )
                MessageDetailScreen(
                    viewModel = detailViewModel,
                    isDarkTheme = isDarkTheme,
                    onBack = { navController.popBackStack() },
                    onDeleted = {
                        inboxViewModel.refreshInbox(silent = true)
                        navController.popBackStack()
                    },
                )
            }
        }
    }
}
