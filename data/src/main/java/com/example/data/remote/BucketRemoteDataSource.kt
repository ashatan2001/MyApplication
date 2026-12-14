package com.example.data.remote

import com.example.data.dto.BucketDto
import com.example.data.util.safeApiCall
import javax.inject.Inject

/**
 * Сервис-обертка над Retrofit API для операций продуктами, разрешенными для отгрузки.
 *
 * Изолирует детали сетевых запросов (сериализация, обработка ошибок)
 * от репозитория. Все методы обёрнуты в [safeApiCall], который
 * автоматически маппит сетевые ошибки в исключения дата-слоя.
 */
class BucketRemoteDataSource @Inject constructor(
    private val api: BucketApi
) {
    /**
     * Загружает список бетоновозных телег
     *
     * @return [List<BucketDto>] при успехе.
     */
    suspend fun getBucketList(): List<BucketDto> = safeApiCall(emptyValue = emptyList()) { api.getBuckets() }

    /**
     * Отправляет команду начала разгрузки бетоновозной телеги.
     *
     * @param id код бетоновозной телеги.
     */
    suspend fun openBucket(id: Int) {
        safeApiCall(emptyValue = Unit) { api.putBucketOpen(id) }
    }

    /**
     * Отправляет команду завершения разгрузки бетоновозной телеги.
     *
     * @param id код бетоновозной телеги.
     */
    suspend fun closeBucket(id: Int) {
        safeApiCall(emptyValue = Unit) { api.putBucketClose(id) }
    }
}