package com.example.data.network

import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Unit-тесты [TokenInterceptor].
 *
 * Проверяют три сценария перехвата ответов 401/419:
 * 1. Успешное обновление токена → повтор исходного запроса, куки не очищаются.
 * 2. Неудачное обновление → очистка кук через [CustomCookieJar.clearAndNotifySessionExpired],
 *    возврат исходного кода ошибки вызывающему коду.
 * 3. Успешный ответ (не 401/419) → интерсептор прозрачен, refresh не выполняется.
 *
 * Тесты используют [MockWebServer] для эмуляции сервера и MockK для моков
 * [CustomCookieJar] и [DynamicBaseUrlInterceptor]. Реальный сетевой стек OkHttp
 * сохраняется, чтобы проверить поведение интерсептора в настоящей цепочке.
 */
class TokenInterceptorTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var mockCookieJar: CustomCookieJar
    private lateinit var mockDynamicInterceptor: DynamicBaseUrlInterceptor

    /**
     * Поднимает MockWebServer и создаёт OkHttpClient с тестируемым интерсептором.
     *
     * [DynamicBaseUrlInterceptor] мокан как pass-through, чтобы подмена URL
     * не влияла на проверку логики refresh-токена. [CustomCookieJar] мокан
     * как relaxed, чтобы не настраивать каждый метод отдельно.
     */
    @BeforeEach
    fun setup() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        mockCookieJar = mockk(relaxed = true)
        mockDynamicInterceptor = mockk()

        every { mockDynamicInterceptor.intercept(any()) } answers {
            val chain = firstArg<Interceptor.Chain>()
            chain.proceed(chain.request())
        }

        val interceptor = TokenInterceptor(
            cookieJar = mockCookieJar,
            dynamicBaseUrlInterceptor = mockDynamicInterceptor
        )

        client = OkHttpClient.Builder()
            .cookieJar(mockCookieJar)
            .addInterceptor(interceptor)
            .build()
    }

    /** Останавливает MockWebServer и сбрасывает состояние моков. */
    @AfterEach
    fun teardown() {
        mockWebServer.shutdown()
        clearMocks(mockCookieJar, mockDynamicInterceptor)
    }

    /**
     * При ошибке 419 интерсептор должен:
     * 1. Выполнить GET /auth/get-token для обновления токена.
     * 2. Повторить исходный запрос с новыми куками.
     * 3. Вернуть успешный ответ повторного запроса.
     * 4. НЕ вызывать очистку кук.
     */
    @Test
    @DisplayName("419 → успешный refresh → повтор запроса, куки не очищены")
    fun `при ошибке 419 должен обновить токен и повторить запрос`() {
        // Given: исходный 419 → успешный refresh → успешный повтор
        mockWebServer.enqueue(MockResponse().setResponseCode(419))
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Set-Cookie", "lexACCToken=new_valid_token; Path=/")
        )
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("Success Data"))

        // When
        val request = Request.Builder().url(mockWebServer.url("/api/secure-data")).build()
        val response = client.newCall(request).execute()

        // Then
        assertEquals(200, response.code)
        assertEquals("Success Data", response.body?.string())
        assertEquals(3, mockWebServer.requestCount)

        val request1 = mockWebServer.takeRequest()
        assertEquals("/api/secure-data", request1.path)

        val request2 = mockWebServer.takeRequest()
        assertEquals("/auth/get-token", request2.path)

        val request3 = mockWebServer.takeRequest()
        assertEquals("/api/secure-data", request3.path)

        verify(exactly = 0) { mockCookieJar.clearAndNotifySessionExpired() }
    }

    /**
     * При неудачном обновлении токена (refresh вернул 401) интерсептор должен:
     * 1. Вызвать [CustomCookieJar.clearAndNotifySessionExpired] ровно один раз.
     * 2. Вернуть исходный код ошибки (419) вызывающему коду.
     * 3. Не выполнять повторный бизнес-запрос.
     */
    @Test
    @DisplayName("419 → неудачный refresh → очистка кук, возврат исходной ошибки")
    fun `при неудачном обновлении токена должен очистить куки и вернуть исходную ошибку`() {
        // Given: исходный 419 → refresh тоже 401
        mockWebServer.enqueue(MockResponse().setResponseCode(419))
        mockWebServer.enqueue(MockResponse().setResponseCode(401))

        // When
        val request = Request.Builder().url(mockWebServer.url("/api/secure-data")).build()
        val response = client.newCall(request).execute()

        // Then
        assertEquals(419, response.code)
        assertEquals(2, mockWebServer.requestCount)
        verify(exactly = 1) { mockCookieJar.clearAndNotifySessionExpired() }
    }

    /**
     * При успешном ответе (не 401/419) интерсептор должен быть полностью прозрачен:
     * ни refresh, ни очистка кук не выполняются.
     */
    @Test
    @DisplayName("200 OK → интерсептор прозрачен, refresh не выполняется")
    fun `при успешном ответе не должен пытаться обновлять токен`() {
        // Given
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("OK"))

        // When
        val request = Request.Builder().url(mockWebServer.url("/api/data")).build()
        val response = client.newCall(request).execute()

        // Then
        assertEquals(200, response.code)
        assertEquals("OK", response.body?.string())
        assertEquals(1, mockWebServer.requestCount)
        verify(exactly = 0) { mockCookieJar.clearAndNotifySessionExpired() }
    }
}