package com.example.domain.usecase

import com.example.domain.exception.AppException
import com.example.domain.model.Person
import com.example.domain.repository.PersonRepository
import com.example.domain.util.CustomResult
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Use-case получения полной информации о текущем авторизованном пользователе.
 *
 * @param repository Репозиторий для работы с данными пользователя.
 */
class GetPersonInfoUseCase @Inject constructor(
    private val repository: PersonRepository
) {
    /**
     * Загружает профиль текущего пользователя.
     *
     * Доменные исключения пробрасываются как есть: обёртка в [AppException]
     * делала ветки `SessionExpiredDomainException` / `PersonNotFoundException`
     * в PersonViewModel недостижимыми.
     *
     * @return [CustomResult] с профилем либо с типизированной ошибкой.
     */
    suspend operator fun invoke(): CustomResult<Person> = try {
        CustomResult.Success(repository.getPersonInfo())
    } catch (e: CancellationException) {
        throw e
    } catch (e: AppException) {
        CustomResult.Error(e)
    } catch (e: Exception) {
        CustomResult.Error(
            AppException(message = "Ошибка при получении профиля пользователя", cause = e)
        )
    }
}