package com.example.data.network

import com.example.data.util.SessionCleaner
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
 * 1. Успешное обновление токена → повтор исходного запроса, сессия не очищается.
 * 2. Неудачное обновление → полная очистка через [SessionCleaner.expireAsync],
 *    возврат исходного кода ошибки без повторного бизнес-запроса.
 * 3. Успешный ответ (не 401/419) → интерсептор прозрачен, refresh не выполняется.
 */
class TokenInterceptorTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var mockCookieJar: CustomCookieJar
    private lateinit var mockDynamicInterceptor: DynamicBaseUrlInterceptor
    private lateinit var mockSessionCleaner: SessionCleaner

    /**
     * Поднимает MockWebServer и создаёт OkHttpClient с тестируемым интерсептором.
     *
     * [DynamicBaseUrlInterceptor] мокан как pass-through, [SessionCleaner] — relaxed,
     * чтобы проверять только факт вызова expireAsync без реальной очистки.
     */
    @BeforeEach
    fun setup() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        mockCookieJar = mockk(relaxed = true)
        mockSessionCleaner = mockk(relaxed = true)
        mockDynamicInterceptor = mockk()

        every { mockDynamicInterceptor.intercept(any()) } answers {
            val chain = firstArg<Interceptor.Chain>()
            chain.proceed(chain.request())
        }

        val interceptor = TokenInterceptor(
            cookieJar = mockCookieJar,
            dynamicBaseUrlInterceptor = mockDynamicInterceptor,
            sessionCleaner = mockSessionCleaner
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
        clearMocks(mockCookieJar, mockDynamicInterceptor, mockSessionCleaner)
    }

    /**
     * 419 → успешный refresh → повтор запроса; очистка сессии не вызывается.
     */
    @Test
    @DisplayName("419 → успешный refresh → повтор запроса, сессия не очищена")
    fun `при ошибке 419 должен обновить токен и повторить запрос`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(419))
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Set-Cookie", "lexACCToken=new_valid_token; Path=/")
        )
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("Success Data"))

        val request = Request.Builder().url(mockWebServer.url("/api/secure-data")).build()
        val response = client.newCall(request).execute()

        assertEquals(200, response.code)
        assertEquals("Success Data", response.body?.string())
        assertEquals(3, mockWebServer.requestCount)

        assertEquals("/api/secure-data", mockWebServer.takeRequest().path)
        assertEquals("/auth/get-token", mockWebServer.takeRequest().path)
        assertEquals("/api/secure-data", mockWebServer.takeRequest().path)

        verify(exactly = 0) { mockSessionCleaner.expireAsync() }
    }

    /**
     * 419 → неудачный refresh → expireAsync ровно один раз,
     * исходный код ошибки возвращён, повторного бизнес-запроса нет.
     */
    @Test
    @DisplayName("419 → неудачный refresh → очистка сессии, возврат исходной ошибки")
    fun `при неудачном обновлении токена должен очистить сессию и вернуть исходную ошибку`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(419))
        mockWebServer.enqueue(MockResponse().setResponseCode(401))

        val request = Request.Builder().url(mockWebServer.url("/api/secure-data")).build()
        val response = client.newCall(request).execute()

        assertEquals(419, response.code)
        assertEquals(2, mockWebServer.requestCount)
        verify(exactly = 1) { mockSessionCleaner.expireAsync() }
    }

    /**
     * 200 OK → интерсептор прозрачен: ни refresh, ни очистка сессии.
     */
    @Test
    @DisplayName("200 OK → интерсептор прозрачен, refresh не выполняется")
    fun `при успешном ответе не должен пытаться обновлять токен`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("OK"))

        val request = Request.Builder().url(mockWebServer.url("/api/data")).build()
        val response = client.newCall(request).execute()

        assertEquals(200, response.code)
        assertEquals("OK", response.body?.string())
        assertEquals(1, mockWebServer.requestCount)
        verify(exactly = 0) { mockSessionCleaner.expireAsync() }
    }
}