package com.example.domain.usecase

import com.example.domain.exception.AppException
import com.example.domain.model.Person
import com.example.domain.repository.PersonRepository
import com.example.domain.util.CustomResult
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Use-case для получения полной информации о текущем авторизованном пользователе.
 *
 * Инкапсулирует логику запроса профиля из [PersonRepository] и оборачивает результат
 * в [CustomResult] для безопасной обработки ошибок на уровне Presentation.
 *
 * @param repository Репозиторий для работы с данными пользователя.
 */
class GetPersonInfoUseCase @Inject constructor(
    private val repository: PersonRepository
) {
    suspend operator fun invoke(): CustomResult<Person> {
        return try {
            val person = repository.getPersonInfo()
            CustomResult.Success(person)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CustomResult.Error(AppException(
                message = "Ошибка при получении текущего авторизированного пользователя",
                cause = e)
            )
        }
    }
}