package com.example.myapplication.presentation.navigation

import androidx.navigation.NavController

/**
 * Переходит на [route] с полной очисткой текущего back stack.
 *
 * Якорем очистки выступает запись самого графа ([NavController.graph]), а не
 * конкретный экран: граф присутствует в стеке всегда, тогда как стартовый
 * экран (Splash) удаляется первым же переходом. Из-за этого вариант
 * `popUpTo(Routers.Splash.route)` начиная со второго вызова превращался
 * в no-op и оставлял предыдущие экраны в стеке — после выхода из аккаунта
 * кнопка «Назад» возвращала пользователя в рабочую зону.
 *
 * Область применения — только внешний граф (Splash / UserAuth / Settings /
 * MainShell). Для внутренней навигации MainShell использовать нельзя:
 * там свой NavHost и свой граф.
 *
 * @param route Целевой маршрут из [Routers].
 */
fun NavController.navigateClearingBackStack(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}