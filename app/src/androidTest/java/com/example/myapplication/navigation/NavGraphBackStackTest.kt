package com.example.myapplication.navigation

import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.testing.TestNavHostController
import com.example.myapplication.presentation.navigation.Routers
import com.example.myapplication.presentation.navigation.navigateClearingBackStack
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Регрессионные тесты очистки back stack во внешнем графе навигации.
 *
 * Инвариант: после [navigateClearingBackStack] в стеке ровно ОДНО назначение.
 * Считаются записи [ComposeNavigator.backStack] — публичное API, не содержащее
 * записей NavGraph, поэтому подсчёт не зависит от того, задан ли route у графа.
 *
 * Исходная реализация использовала popUpTo(Splash): после первого перехода
 * Splash удалялся, якорь не находился, popBackStackInternal возвращал false
 * без изменения стека — и MainShell оставался доступен по кнопке «Назад».
 */
class NavGraphBackStackTest {

    @get:Rule
    val rule = createComposeRule()

    private lateinit var navController: TestNavHostController

    /** Граф с боевыми маршрутами и заглушками вместо экранов (реальные тянут hiltViewModel). */
    @Before
    fun setUp() {
        rule.setContent {
            navController = TestNavHostController(LocalContext.current).apply {
                navigatorProvider.addNavigator(ComposeNavigator())
            }
            NavHost(navController = navController, startDestination = Routers.Splash.route) {
                composable(Routers.Splash.route) { Text("Splash") }
                composable(Routers.UserAuth.route) { Text("Auth") }
                composable(Routers.MainShell.route) { Text("Shell") }
            }
        }
        rule.waitForIdle()
    }

    /**
     * Маршруты composable-назначений в порядке от основания стека к вершине.
     *
     * @return Список имён маршрутов; записи графов отсутствуют by design.
     */
    private fun screenRoutes(): List<String> =
        navController.navigatorProvider
            .getNavigator(ComposeNavigator::class.java)
            .backStack.value
            .map { it.destination.route ?: "?" }

    /** Первый переход со Splash — базовый случай, работал и до фикса. */
    @Test
    fun firstTransition_fromSplash_leavesOnlyTarget() {
        rule.runOnIdle { navController.navigateClearingBackStack(Routers.MainShell.route) }
        assertEquals(listOf(Routers.MainShell.route), screenRoutes())
    }

    /** Ключевая регрессия: logout, когда Splash уже удалён. До фикса: [main_shell, user_auth]. */
    @Test
    fun logout_removesMainShellFromBackStack() {
        rule.runOnIdle {
            navController.navigateClearingBackStack(Routers.MainShell.route)
            navController.navigateClearingBackStack(Routers.UserAuth.route)
        }
        assertEquals(listOf(Routers.UserAuth.route), screenRoutes())
    }

    /** Повторный вход не оставляет экран авторизации под оболочкой. */
    @Test
    fun relogin_doesNotKeepAuthScreenUnderShell() {
        rule.runOnIdle {
            navController.navigateClearingBackStack(Routers.MainShell.route)
            navController.navigateClearingBackStack(Routers.UserAuth.route)
            navController.navigateClearingBackStack(Routers.MainShell.route)
        }
        assertEquals(listOf(Routers.MainShell.route), screenRoutes())
    }

    /** Цикл logout/login не накапливает записи (утечка ViewModelStore). */
    @Test
    fun repeatedLogoutLogin_doesNotGrowBackStack() {
        rule.runOnIdle {
            repeat(5) {
                navController.navigateClearingBackStack(Routers.UserAuth.route)
                navController.navigateClearingBackStack(Routers.MainShell.route)
            }
        }
        assertEquals(listOf(Routers.MainShell.route), screenRoutes())
    }
}