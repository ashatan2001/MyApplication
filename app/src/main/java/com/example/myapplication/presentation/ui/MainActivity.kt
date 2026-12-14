package com.example.myapplication.presentation.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.myapplication.presentation.navigation.NavGraph
import com.example.myapplication.presentation.navigation.Routers
import com.example.myapplication.presentation.navigation.lightStatusBarRoutes
import com.example.myapplication.presentation.navigation.navigateClearingBackStack
import com.example.myapplication.presentation.util.StatusBarIconAppearance
import com.example.myapplication.presentation.viewmodel.SessionViewModel
import com.example.myapplication.ui.theme.MyApplicationTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Точка входа в приложение.
 *
 * Работает в режиме edge-to-edge: системные insets обрабатываются только
 * внутренними оболочками (MainShell: TopAppBar, NavigationBar/Rail),
 * поэтому внешний [Scaffold] имеет нулевые [Scaffold.contentWindowInsets].
 *
 * ## Обработка событий сессии
 * События приходят из SharedFlow с `replay = 1` и подтверждаются сразу при
 * получении — иначе после поворота экрана новая подписка получила бы старое
 * событие и Snackbar «Сессия истекла» показывался бы повторно.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val viewModel: SessionViewModel = hiltViewModel()
                val snackbarHostState = remember { SnackbarHostState() }

                /*
                 * Принудительное завершение сессии (истечение токена, 401/419
                 * после неудачного refresh) — информируем пользователя.
                 */
                LaunchedEffect(Unit) {
                    viewModel.logoutEvents.collect {
                        viewModel.acknowledgeSessionExpired()
                        snackbarHostState.showSnackbar(
                            message = "Сессия истекла. Пожалуйста, войдите снова",
                            duration = SnackbarDuration.Short
                        )
                    }
                }

                /*
                 * Ручной выход: сообщение не нужно, навигацию выполняет редирект
                 * NavGraph по authState. Гасим возможное устаревшее уведомление
                 * об истечении сессии, чтобы оно не висело над экраном входа.
                 */
                LaunchedEffect(Unit) {
                    viewModel.manualLogoutEvents.collect {
                        viewModel.acknowledgeManualLogout()
                        snackbarHostState.currentSnackbarData?.dismiss()
                    }
                }

                Scaffold(
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.navigationBarsPadding()
                        )
                    },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { paddingValues ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        val navController = rememberNavController()
                        val backStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = backStackEntry?.destination?.route

                        StatusBarIconAppearance(lightIcons = currentRoute !in lightStatusBarRoutes)

                        NavGraph(
                            navController = navController,
                            onLogout = { viewModel.logout() },
                            onLogin = {
                                navController.navigateClearingBackStack(Routers.UserAuth.route)
                            }
                        )
                    }
                }
            }
        }
    }
}