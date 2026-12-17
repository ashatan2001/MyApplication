package com.example.data.util

import com.example.data.exception.DataParsingException
import com.example.data.exception.NoDataException
import com.example.domain.exception.NetworkConnectionException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import retrofit2.Response

/**
 * Тесты [safeApiCall] — проверки обработки различных ответов сервера.
 */
@DisplayName("SafeApiCall — обработка ответов сервера")
class SafeApiCallTest {

    @Nested
    @DisplayName("Успешные ответы (2xx)")
    inner class SuccessResponses {

        @Test
        @DisplayName("200 с телом возвращает данные")
        fun `200 with body should return data`() = runTest {
            val expectedData = listOf("item1", "item2")
            val response = Response.success(expectedData)

            val result = safeApiCall { response }

            assertEquals(expectedData, result)
        }

        @Test
        @DisplayName("204 без тела и без emptyValue бросает NoDataException")
        fun `204 without body and emptyValue should throw NoDataException`() = runTest {
            val response = Response.success<Unit>(null)

            assertThrows<NoDataException> {
                kotlinx.coroutines.test.runTest {
                    safeApiCall<Unit> { response }
                }
            }
        }

        @Test
        @DisplayName("204 с emptyValue возвращает значение по умолчанию")
        fun `204 with emptyValue should return default value`() = runTest {
            val response = Response.success<List<String>>(null)
            val emptyList = emptyList<String>()

            val result = safeApiCall(emptyValue = emptyList) { response }

            assertEquals(emptyList, result)
        }
    }

    @Nested
    @DisplayName("Ошибки сервера (4xx, 5xx)")
    inner class ErrorResponses {

        @Test
        @DisplayName("404 бросает DataParsingException с кодом 404")
        fun `404 should throw DataParsingException`() = runTest {
            val errorBody = "Not Found".toResponseBody("text/plain".toMediaType())
            val response = Response.error<List<String>>(404, errorBody)

            val exception = assertThrows<DataParsingException> {
                kotlinx.coroutines.test.runTest {
                    safeApiCall<List<String>> { response }
                }
            }

            assertEquals(404, exception.errorCode)
        }

        @Test
        @DisplayName("500 бросает DataParsingException с кодом 500")
        fun `500 should throw DataParsingException`() = runTest {
            val errorBody = "Internal Server Error".toResponseBody("text/plain".toMediaType())
            val response = Response.error<List<String>>(500, errorBody)

            val exception = assertThrows<DataParsingException> {
                kotlinx.coroutines.test.runTest {
                    safeApiCall<List<String>> { response }
                }
            }

            assertEquals(500, exception.errorCode)
        }
    }

    @Nested
    @DisplayName("Сетевые ошибки")
    inner class NetworkErrors {

        @Test
        @DisplayName("IOException преобразуется в NetworkConnectionException")
        fun `IOException should be wrapped in NetworkConnectionException`() = runTest {
            assertThrows<NetworkConnectionException> {
                kotlinx.coroutines.test.runTest {
                    safeApiCall<List<String>> {
                        throw java.io.IOException("Connection timeout")
                    }
                }
            }
        }
    }
}