package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore сессии. Повреждённый файл пересоздаётся, а не роняет процесс.
 */
private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "auth_data",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * Локальный источник данных сессии: флаг авторизации, id и имя пользователя.
 *
 * Все чтения идут через [safeData], поэтому ошибка ввода-вывода не всплывает
 * в ViewModel-скоуп и не завершает коллекторы состояния авторизации.
 *
 * @param context Контекст приложения для доступа к DataStore.
 */
@Singleton
class AuthLocalDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private companion object {
        /** Ключ флага авторизации. */
        val AUTH_STATE_KEY = booleanPreferencesKey("is_authenticated")

        /** Ключ идентификатора пользователя. */
        val USER_ID_KEY = intPreferencesKey("user_id")

        /** Ключ отображаемого имени пользователя. */
        val USER_NAME_KEY = stringPreferencesKey("user_name")
    }

    /**
     * Поток настроек, устойчивый к сбоям чтения.
     *
     * `IOException` заменяется пустыми настройками (семантика «сессии нет»),
     * остальные исключения пробрасываются — они означают ошибку программиста.
     */
    private val safeData: Flow<Preferences> = context.authDataStore.data
        .catch { e ->
            if (e is IOException) {
                Timber.e(e, "Сбой чтения auth_data, считаем сессию отсутствующей")
                emit(emptyPreferences())
            } else {
                throw e
            }
        }

    /**
     * Сохраняет сессию одной транзакцией.
     *
     * Раньше имя и флаг писались двумя отдельными `edit`, а id не писался вовсе,
     * из-за чего профиль всегда отдавал «Пользователь не найден».
     *
     * @param userId Идентификатор пользователя из access-токена.
     * @param userName Отображаемое имя пользователя.
     */
    suspend fun saveSession(userId: Int, userName: String) {
        context.authDataStore.edit { prefs ->
            prefs[USER_ID_KEY] = userId
            prefs[USER_NAME_KEY] = userName
            prefs[AUTH_STATE_KEY] = true
        }
    }

    /**
     * Возвращает сохранённый идентификатор пользователя.
     *
     * @return Id либо null, если сессия не сохранена.
     */
    suspend fun getPersonId(): Int? = safeData.first()[USER_ID_KEY]

    /**
     * Возвращает сохранённое имя пользователя.
     *
     * @return Имя либо null, если сессия не сохранена.
     */
    suspend fun getPersonName(): String? = safeData.first()[USER_NAME_KEY]

    /**
     * Поток флага авторизации.
     *
     * @return Flow, эмитящий false при отсутствии или сбое чтения сессии.
     */
    fun getAuthState(): Flow<Boolean> = safeData.map { it[AUTH_STATE_KEY] ?: false }

    /**
     * Удаляет только сессионные ключи.
     *
     * `clear()` стирал бы весь файл, включая будущие пользовательские настройки.
     */
    suspend fun clearSession() {
        context.authDataStore.edit { prefs ->
            prefs.remove(AUTH_STATE_KEY)
            prefs.remove(USER_ID_KEY)
            prefs.remove(USER_NAME_KEY)
        }
    }
}