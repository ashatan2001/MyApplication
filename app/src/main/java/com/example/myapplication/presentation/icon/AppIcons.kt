package com.example.myapplication.presentation.icon

import androidx.compose.ui.graphics.vector.ImageVector
import com.example.myapplication.presentation.icon.material.add
import com.example.myapplication.presentation.icon.material.archive
import com.example.myapplication.presentation.icon.material.arrow_back
import com.example.myapplication.presentation.icon.material.back_hand
import com.example.myapplication.presentation.icon.material.calendar_today
import com.example.myapplication.presentation.icon.material.cancel
import com.example.myapplication.presentation.icon.material.check_circle
import com.example.myapplication.presentation.icon.material.chevron_left
import com.example.myapplication.presentation.icon.material.chevron_right
import com.example.myapplication.presentation.icon.material.close
import com.example.myapplication.presentation.icon.material.construction
import com.example.myapplication.presentation.icon.material.delete
import com.example.myapplication.presentation.icon.material.edit
import com.example.myapplication.presentation.icon.material.error
import com.example.myapplication.presentation.icon.material.fast_forward
import com.example.myapplication.presentation.icon.material.filter_alt
import com.example.myapplication.presentation.icon.material.help
import com.example.myapplication.presentation.icon.material.info
import com.example.myapplication.presentation.icon.material.keyboard_arrow_down
import com.example.myapplication.presentation.icon.material.keyboard_arrow_left
import com.example.myapplication.presentation.icon.material.local_shipping
import com.example.myapplication.presentation.icon.material.location_on
import com.example.myapplication.presentation.icon.material.lock
import com.example.myapplication.presentation.icon.material.lock_open_right
import com.example.myapplication.presentation.icon.material.login
import com.example.myapplication.presentation.icon.material.logout
import com.example.myapplication.presentation.icon.material.more_vert
import com.example.myapplication.presentation.icon.material.pause
import com.example.myapplication.presentation.icon.material.pending_actions
import com.example.myapplication.presentation.icon.material.person
import com.example.myapplication.presentation.icon.material.refresh
import com.example.myapplication.presentation.icon.material.save
import com.example.myapplication.presentation.icon.material.scale
import com.example.myapplication.presentation.icon.material.schedule
import com.example.myapplication.presentation.icon.material.search
import com.example.myapplication.presentation.icon.material.settings
import com.example.myapplication.presentation.icon.material.signal_disconnected
import com.example.myapplication.presentation.icon.material.swap_vert
import com.example.myapplication.presentation.icon.material.visibility
import com.example.myapplication.presentation.icon.material.visibility_off
import com.example.myapplication.presentation.icon.material.warning
import com.example.myapplication.presentation.icon.material.wifi
import com.example.myapplication.presentation.icon.material.wifi_off


/**
 * Единый каталог иконок приложения — фасад над  Icons и кастомными векторами.
 *
 * Правила:
 * - UI-код импортирует иконки ТОЛЬКО отсюда
 */
object AppIcons {

    /** Стиль filled (сплошные фигуры) */
    object Default {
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
        /** Фильтр-альтернатива (диалог фильтра телег). */ val FilterAlt: ImageVector get() = filter_alt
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
        /** Назад (TopBar, настройки). */ val ArrowBack: ImageVector get() = arrow_back
        /** Выход из аккаунта. */ val Logout: ImageVector get() = logout
        /** Стрелка влево (фильтры архива). */ val KeyboardArrowLeft: ImageVector get() = keyboard_arrow_left
        /** Вход в аккаунт. */ val Login: ImageVector get() = login
        /** Отмена (легенда загрузок). */ val Cancel: ImageVector get() = cancel
        /** Информация (диалог легенды статусов). */ val Info: ImageVector get() = info
        /** Часы (легенды телег и загрузок). */ val Schedule: ImageVector get() = schedule
    }
    object Filled {}
    object Outlined {}

}