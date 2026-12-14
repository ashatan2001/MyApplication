package com.example.data.repository

import com.example.data.local.AuthLocalDataSource
import com.example.data.mapper.toDomain
import com.example.data.mapper.toDto
import com.example.data.remote.QueueRemoteDataSource
import com.example.data.util.SessionCleaner
import com.example.data.util.safeRepositoryCall
import com.example.domain.exception.LoadNotFoundException
import com.example.domain.model.Load
import com.example.domain.model.LoadUpdateRequest
import com.example.domain.repository.QueueRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QueueRepositoryImpl @Inject constructor(
    private val remoteDataSource: QueueRemoteDataSource,
    private val sessionCleaner: SessionCleaner
) : QueueRepository {

    override suspend fun getLoads(): List<Load> {
        val dto = safeRepositoryCall(
            contextMessage = "Ошибка при получении списка заявок отгрузки",
            onAuthError = { sessionCleaner.clear() },
        ) {
            remoteDataSource.getLoads()
        }
        return dto.map { it.toDomain() }
    }

    override suspend fun getLoadsByTerminalId(terminalId: String): List<Load> {
        val dto = safeRepositoryCall(
            contextMessage = "Ошибка при получении списка заявок отгрузки",
            onAuthError = { sessionCleaner.clear() }
        ) {
            remoteDataSource.getLoadsByTerminalId(terminalId)
        }
        return dto.map { it.toDomain() }
    }

    override suspend fun getLoadsByTerminalNum(terminalNum: Int): List<Load> {
        val dto = safeRepositoryCall(
            contextMessage = "Ошибка при получении списка заявок отгрузки",
            onAuthError = { sessionCleaner.clear() }
        ) {
            remoteDataSource.getLoadsByTerminalNum(terminalNum)
        }
        return dto.map { it.toDomain() }
    }

    override suspend fun updateLoadById(loadId: Long, request: LoadUpdateRequest): Long {
        val requestDto = request.toDto()
        val responseDto = safeRepositoryCall(
            contextMessage = "Ошибка при изменении заявки",
            onAuthError = { sessionCleaner.clear() }
        ) {
            remoteDataSource.updateLoadById(loadId, requestDto)
        }
        return responseDto.id
    }

    override suspend fun updateQueueNumLoadById(loadId: Long, number: String): Long {
        val responseDto = safeRepositoryCall(
            contextMessage = "Ошибка при перемещении заявки в очереди",
            onAuthError = { sessionCleaner.clear() }
        ) {
            remoteDataSource.updateQueueNumLoadById(loadId, number)
        }
        return responseDto.id
    }

    override suspend fun deleteLoadById(loadId: Long) {
        safeRepositoryCall(
            contextMessage = "Ошибка при удалении заявки",
            onAuthError = { sessionCleaner.clear() }
        ) {
            remoteDataSource.deleteLoadById(loadId)
        }
    }
}