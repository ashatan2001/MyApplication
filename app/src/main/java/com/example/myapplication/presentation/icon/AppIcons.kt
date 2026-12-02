package com.example.myapplication.presentation.icon

import androidx.compose.ui.graphics.vector.ImageVector
import com.example.myapplication.presentation.icon.*


/**
 * Единый каталог иконок приложения — фасад над  Icons и кастомными векторами.
 *
 * Правила:
 * - UI-код импортирует иконки ТОЛЬКО отсюда
 */
object AppIcons {

    /** Стиль filled (сплошные фигуры) */
    object Filled {
        /** Добавить (заказ продукта). */ val Add: ImageVector get() = add
        /** Архив (раздел навигации, легенда). */ val Archive: ImageVector get() = archive
        /** Ладонь (ручная загрузка, легенда телег). */ val BackHand: ImageVector get() = back_hand
        /** Календарь (форма архива). */ val Calendar: ImageVector get() = calendar_today
        /** Успех (статус сервера). */ val CheckCircle: ImageVector get() = check_circle
        /** Шеврон влево (пагинация архива). */ val ChevronLeft: ImageVector get() = chevron_left
        /** Шеврон вправо (пагинация архива). */ val ChevronRight: ImageVector get() = chevron_right
        /** Закрыть баннер. */ val Close: ImageVector get() = close
        /** Инструменты (легенда телег). */ val Construction: ImageVector get() = construction
        /** Удалить (очередь). */ val Delete: ImageVector get() = delete
        /** Редактировать (очередь). */ val Edit: ImageVector get() = edit
        /** Ошибка (диалоги, статус сервера). */ val Error: ImageVector get() = error
        /** Перемотка (легенда телег). */ val FastForward: ImageVector get() = fast_forward
        /** Фильтр-альтернатива (диалог фильтра телег). */ val FilterAlt: ImageVector get() =   filter_alt
        /** Шеврон раскрытия (списки телег, терминалов). */ val KeyboardArrowDown: ImageVector get() = keyboard_arrow_down
        /** Грузовик (легенда загрузок). */ val LocalShipping: ImageVector get() = local_shipping
        /** Точка на карте (раздел «Зоны»). */ val LocationOn: ImageVector get() = location_on
        /** Замок закрытый (завершение разгрузки). */ val Lock: ImageVector get() = lock
        /** Замок открытый (завершение разгрузки). */ val LockOpen: ImageVector get() = lock_open_right
        /** Меню «ещё» (TopBar, строки очереди). */ val MoreVert: ImageVector get() = more_vert
        /** Пауза (легенда телег). */ val Pause: ImageVector get() = pause
        /** Ожидающие действия (раздел «Очередь»). */ val PendingActions: ImageVector get() = pending_actions
        /** Пользователь (профиль, авторизация). */ val Person: ImageVector get() = person
        /** Обновить (проверка подключения). */ val Refresh: ImageVector get() = refresh
        /** Сохранить (настройки). */ val Save: ImageVector get() = save
        /** Весы (легенда загрузок). */ val Scale: ImageVector get() = scale
        /** Поиск (SearchField). */ val Search: ImageVector get() = search
        /** Настройки (TopBar, авторизация). */ val Settings: ImageVector get() = settings
        /** Сортировка/перемещение (очередь). */ val SwapVert: ImageVector get() = swap_vert
        /** Показать пароль. */ val Visibility: ImageVector get() = visibility
        /** Скрыть пароль. */ val VisibilityOff: ImageVector get() = visibility_off
        /** Предупреждение (ошибки во всех экранах). */ val Warning: ImageVector get() = warning
        /** Wi-Fi (настройки сервера). */ val Wifi: ImageVector get() = wifi
        /** Нет подключения Wi-Fi (настройки сервера). */ val WifiOff: ImageVector get() = wifi_off
        /** Нет сигнала. */ val SignalDisconnected: ImageVector get() = signal_disconnected
        /** Помощь (легенды). */ val Help: ImageVector get() = help
    }

    /** Стиль outlined (контур 2px). */
    object Outlined {
        /** Отмена (легенда загрузок). */ val Cancel: ImageVector get() = Icons.Outlined.Cancel
        /** Успех (легенда загрузок). */ val CheckCircle: ImageVector get() = Icons.Outlined.CheckCircle
        /** Контур ошибки (легенда загрузок). */ val ErrorOutline: ImageVector get() = Icons.Outlined.ErrorOutline
        /** Информация (диалог легенды статусов). */ val Info: ImageVector get() = Icons.Outlined.Info
        /** Часы (легенды телег и загрузок). */ val Schedule: ImageVector get() = Icons.Outlined.Schedule
    }

    /** Зеркалируемые иконки (RTL). Структура повторяет Icons.AutoMirrored. */
    object AutoMirrored {

        /** Зеркалируемые filled-иконки. */
        object Filled {
            /** Назад (TopBar, настройки). */ val ArrowBack: ImageVector get() = Icons.AutoMirrored.Filled.ArrowBack
            /** Выход из аккаунта. */ val ExitToApp: ImageVector get() = Icons.AutoMirrored.Filled.ExitToApp
            /** Стрелка влево (фильтры архива). */ val KeyboardArrowLeft: ImageVector get() = Icons.AutoMirrored.Filled.KeyboardArrowLeft
            /** Вход в аккаунт. */ val Login: ImageVector get() = Icons.AutoMirrored.Filled.Login
        }

        /** Зеркалируемые outlined-иконки. */
        object Outlined {
            /** Помощь (легенды). */ val Help: ImageVector get() = Icons.AutoMirrored.Outlined.Help
        }
    }

    /** Стиль rounded (если появится). */
    object Rounded
}