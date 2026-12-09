package com.example.domain.usecase

import com.example.domain.exception.AppException
import com.example.domain.repository.SettingsRepository
import com.example.domain.util.CustomResult
import javax.inject.Inject

/**
 * UseCase проверки доступности сервера.
 *
 * Сохраняет тип доменного исключения, чтобы UI мог показать осмысленное сообщение
 * (нет сети / хост не найден / сервер вернул ошибку).
 *
 * @param settingsRepository Репозиторий настроек, выполняющий сетевую проверку.
 */
class TestConnectionUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    /**
     * Выполняет проверку подключения к указанному URL.
     *
     * @param url Адрес сервера для проверки.
     * @return [CustomResult.Success] при доступности сервера, иначе [CustomResult.Error].
     */
    suspend operator fun invoke(url: String): CustomResult<Unit> = try {
        settingsRepository.testConnection(url)
        CustomResult.Success(Unit)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e                                   // отмену корутины не глотаем
    } catch (e: AppException) {
        CustomResult.Error(e)         // сохраняем NetworkConnectionException / ServerApiException
    } catch (e: Exception) {
        CustomResult.Error(AppException(message = e.message ?: "Ошибка подключения", cause = e))
    }
}